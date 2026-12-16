package com.tacztycoon.entity.enemy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Squad tactics for the armed undead: finding cover (a spot the target cannot see, next to one it can be shot from),
 * picking flankers and their flanking spots, and keeping grenades to one at a time per target.
 */
public final class Tactics {
    private static final Map<String, Integer> LOGGED = new HashMap<>();
    /** When each target last had a grenade thrown at its hiding place (game time). */
    private static final Map<UUID, Long> LAST_FLUSH = new HashMap<>();

    private Tactics() {
    }

    /** A cover spot, and next to it a spot with a clear shot at the target (null: step back out the way it came). */
    public record Cover(BlockPos pos, @Nullable Vec3 peek) {
    }

    /** A mob's place in its squad (the armed undead within 24 blocks going for the same target). */
    public record Role(boolean flanker, boolean left, int size, Vec3 centre) {
    }

    static void log(String key, String message, Object... args) {
        int n = LOGGED.merge(key, 1, Integer::sum);
        if (n <= 10) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon AI: " + message, args);
        }
    }

    static String at(Vec3 v) {
        return String.format(Locale.ROOT, "%.0f, %.0f, %.0f", v.x, v.y, v.z);
    }

    static String at(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    /** The bark that tells you a squad is moving (a flanker going round, a grenade coming). */
    static void callout(LivingEntity mob) {
        if (mob.level() instanceof ServerLevel sl) {
            sl.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), ModSounds.ENEMY_CALLOUT.get(), SoundSource.HOSTILE, 2.2F,
                    0.9F + mob.getRandom().nextFloat() * 0.2F);
        }
    }

    // ---------------------------------------------------------------------------------------------------- cover

    /** A mob can stand here: a sturdy floor, two blocks of room, no liquid, nothing that burns. */
    static boolean standable(Level level, BlockPos pos) {
        BlockPos floor = pos.below();
        BlockState below = level.getBlockState(floor);
        if (!below.isFaceSturdy(level, floor, Direction.UP) || below.is(Blocks.MAGMA_BLOCK) || below.is(BlockTags.CAMPFIRES)) {
            return false;
        }
        for (int i = 0; i < 2; i++) {
            BlockPos p = pos.above(i);
            BlockState s = level.getBlockState(p);
            if (!s.getCollisionShape(level, p).isEmpty() || !s.getFluidState().isEmpty() || s.is(BlockTags.FIRE)) {
                return false;
            }
        }
        return true;
    }

    /** True when a solid block (one a bullet stops at) stands between the two points. */
    static boolean blocked(Level level, Vec3 from, Vec3 to, Entity viewer) {
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        if (hit.getType() == HitResult.Type.MISS) {
            return false;
        }
        BlockState s = level.getBlockState(hit.getBlockPos());
        return s.isCollisionShapeFullBlock(level, hit.getBlockPos()) || s.isSolidRender(level, hit.getBlockPos());
    }

    /** Standing at `pos`, a mob's body and head are hidden from the target's eyes. */
    public static boolean coverAt(Level level, BlockPos pos, LivingEntity target, Entity mob) {
        Vec3 eye = target.getEyePosition();
        Vec3 base = Vec3.atBottomCenterOf(pos);
        return blocked(level, eye, base.add(0.0D, 1.0D, 0.0D), mob) && blocked(level, eye, base.add(0.0D, 1.7D, 0.0D), mob);
    }

    /** A clear shot (bars, fences and leaves count as cover, as for the gun goal) from `eye` to the target's chest. */
    static boolean clearShot(Level level, Vec3 eye, LivingEntity target, Entity mob) {
        Vec3 chest = target.position().add(0.0D, target.getBbHeight() * 0.6D, 0.0D);
        return level.clip(new ClipContext(eye, chest, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mob)).getType()
                == HitResult.Type.MISS;
    }

    @Nullable
    private static BlockPos ground(Level level, BlockPos column) {
        for (int dy : new int[]{0, 1, -1, 2, -2}) {
            BlockPos p = column.above(dy);
            if (standable(level, p)) {
                return p;
            }
        }
        return null;
    }

    /** A spot within two blocks of the cover from which the mob can shoot the target. */
    @Nullable
    static Vec3 peekNear(TycoonEnemy mob, BlockPos cover, LivingEntity target) {
        Level level = mob.level();
        for (int r = 1; r <= 2; r++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int side = -1; side <= 1; side++) {
                    Direction across = d.getClockWise();
                    BlockPos p = ground(level, cover.relative(d, r).relative(across, side));
                    if (p == null) {
                        continue;
                    }
                    Vec3 base = Vec3.atBottomCenterOf(p);
                    if (clearShot(level, base.add(0.0D, mob.getEyeHeight(), 0.0D), target, mob)) {
                        return base;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The nearest reachable spot within `range` blocks that the target cannot see, keeping the mob's fighting distance,
     * preferably with a spot next to it to shoot from. Null when there is none.
     */
    @Nullable
    public static Cover findCover(TycoonEnemy mob, LivingEntity target, int range) {
        Level level = mob.level();
        EnemyKind k = mob.kind();
        BlockPos origin = mob.blockPosition();
        Vec3 t = target.position();
        boolean low = mob.getHealth() < mob.getMaxHealth() * 0.35F;
        double minD = Math.max(3.0D, k.minRange * (low ? 1.4D : 1.0D) - 1.0D);
        double maxD = k.maxRange + 8.0D;
        Cover best = null;
        double bestScore = Double.MAX_VALUE;
        int tried = 0;
        for (int r = 1; r <= range; r++) {
            int steps = r <= 2 ? 8 : 16;
            for (int a = 0; a < steps; a++) {
                double ang = a * Math.PI * 2.0D / steps + (r % 2) * Math.PI / steps;
                BlockPos pos = ground(level, origin.offset((int) Math.round(Math.cos(ang) * r), 0, (int) Math.round(Math.sin(ang) * r)));
                if (pos == null) {
                    continue;
                }
                double td = Vec3.atBottomCenterOf(pos).distanceTo(t);
                if (td < minD || td > maxD) {
                    continue;
                }
                // nearer is better; so is staying near the fighting distance
                double score = r + Math.max(0.0D, k.minRange - td) * 0.5D;
                if (score >= bestScore || !coverAt(level, pos, target, mob)) {
                    continue;
                }
                Vec3 peek = peekNear(mob, pos, target);
                if (peek == null) {
                    score += 3.0D;
                }
                if (score >= bestScore || ++tried > 12) {
                    continue;
                }
                Path path = mob.getNavigation().createPath(pos, 0);
                if (path == null || !path.canReach() || path.getNodeCount() > r * 2 + 6) {
                    continue;
                }
                best = new Cover(pos.immutable(), peek);
                bestScore = score;
            }
            if (best != null && bestScore <= r + 0.5D) {
                break; // nothing further out can beat it
            }
        }
        return best;
    }

    // ---------------------------------------------------------------------------------------------------- squads

    /**
     * The mob's role in its squad. About one in three of the kinds that can flank, counted in a fixed order, go round
     * the side (alternately left and right) once the squad is three strong; the rest hold and keep the target busy.
     */
    public static Role role(TycoonEnemy mob, LivingEntity target) {
        List<TycoonEnemy> squad = mob.level().getEntitiesOfClass(TycoonEnemy.class, mob.getBoundingBox().inflate(24.0D),
                e -> e.isAlive() && e.getTarget() == target && e.hasGun());
        if (!squad.contains(mob)) {
            squad = new java.util.ArrayList<>(squad);
            squad.add(mob);
        }
        double x = 0.0D, y = 0.0D, z = 0.0D;
        for (TycoonEnemy e : squad) {
            x += e.getX();
            y += e.getY();
            z += e.getZ();
        }
        Vec3 centre = new Vec3(x / squad.size(), y / squad.size(), z / squad.size());
        List<TycoonEnemy> mobile = squad.stream().filter(e -> e.kind().canFlank()).sorted(Comparator.comparingInt(Entity::getId)).toList();
        int i = mobile.indexOf(mob);
        boolean flanker = squad.size() >= 3 && i >= 0 && i % 3 == 2;
        return new Role(flanker, (i / 3) % 2 == 0, squad.size(), centre);
    }

    /**
     * A spot round the side of the target, about 80 degrees from where the squad is, at the mob's fighting distance;
     * tries narrower angles when that ground is blocked. Null when it cannot get anywhere useful.
     */
    @Nullable
    public static BlockPos flankSpot(TycoonEnemy mob, LivingEntity target, Vec3 squadCentre, boolean left) {
        Level level = mob.level();
        EnemyKind k = mob.kind();
        Vec3 t = target.position();
        Vec3 base = new Vec3(squadCentre.x - t.x, 0.0D, squadCentre.z - t.z);
        if (base.lengthSqr() < 1.0D) {
            base = new Vec3(mob.getX() - t.x, 0.0D, mob.getZ() - t.z);
        }
        if (base.lengthSqr() < 1.0E-4D) {
            return null;
        }
        base = base.normalize();
        double dist = Mth.clamp(mob.distanceTo(target), k.minRange + 4.0D, Math.max(k.minRange + 5.0D, k.maxRange * 0.7D));
        for (double deg : new double[]{80.0D, 65.0D, 95.0D, 50.0D}) {
            double a = Math.toRadians(left ? deg : -deg);
            double cos = Math.cos(a), sin = Math.sin(a);
            double dx = base.x * cos - base.z * sin, dz = base.x * sin + base.z * cos;
            BlockPos col = BlockPos.containing(t.x + dx * dist, t.y, t.z + dz * dist);
            for (int dy = 0; dy <= 6; dy++) {
                for (int sign : new int[]{1, -1}) {
                    BlockPos p = col.above(dy * sign);
                    if (standable(level, p)) {
                        Path path = mob.getNavigation().createPath(p, 1);
                        if (path != null && path.canReach()) {
                            return p.immutable();
                        }
                        dy = 7; // this column is no good: try the next angle
                        break;
                    }
                }
            }
        }
        return null;
    }

    /**
     * A waypoint half way round from the mob to its flank spot, at least as far out as either, so the way round arcs
     * past the target instead of cutting in close to it. Null when there is no ground for it (go straight).
     */
    @Nullable
    public static BlockPos flankWaypoint(TycoonEnemy mob, LivingEntity target, BlockPos spot) {
        Vec3 t = target.position();
        double a1 = Math.atan2(mob.getZ() - t.z, mob.getX() - t.x);
        double a2 = Math.atan2(spot.getZ() + 0.5D - t.z, spot.getX() + 0.5D - t.x);
        double diff = Mth.wrapDegrees(Math.toDegrees(a2 - a1));
        if (Math.abs(diff) < 35.0D) {
            return null;
        }
        double mid = a1 + Math.toRadians(diff / 2.0D);
        double r = Math.max(mob.distanceTo(target), Vec3.atBottomCenterOf(spot).distanceTo(t)) + 2.0D;
        BlockPos p = ground(mob.level(), BlockPos.containing(t.x + Math.cos(mid) * r, mob.getY(), t.z + Math.sin(mid) * r));
        return p == null ? null : p.immutable();
    }

    /** Angle (degrees) between where the squad is and where `spot` is, seen from the target. */
    static double flankAngle(Vec3 target, Vec3 squadCentre, Vec3 spot) {
        double a1 = Math.atan2(squadCentre.z - target.z, squadCentre.x - target.x);
        double a2 = Math.atan2(spot.z - target.z, spot.x - target.x);
        return Math.abs(Mth.wrapDegrees(Math.toDegrees(a2 - a1)));
    }

    /** At most one grenade every ten seconds at any one target's hiding place, however many soldiers want to throw. */
    static boolean mayFlush(LivingEntity target, long now) {
        Long last = LAST_FLUSH.get(target.getUUID());
        if (last != null && now - last < 200L && now >= last) {
            return false;
        }
        LAST_FLUSH.put(target.getUUID(), now);
        if (LAST_FLUSH.size() > 256) {
            LAST_FLUSH.entrySet().removeIf(e -> now - e.getValue() > 1200L || now < e.getValue());
        }
        return true;
    }
}
