package com.tacztycoon.entity.enemy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.defence.DefenceTags;
import com.tacztycoon.wave.WaveManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Horde nights: an armed undead that cannot reach its target looks for a door near where it got stuck and beats it down
 * (cracks show as it goes). Only doors (#minecraft:doors) up to config breachMaxHardness - wooden doors, never iron doors,
 * the Steel Gate or anything in #tacztycoon:horde_proof - and never any other block. Doors in #tacztycoon:horde_tough take
 * four times as long; the heavy kinds work twice as fast.
 */
public class BreachGoal extends Goal {
    private static int logged;
    private static int debug;
    private final TycoonEnemy mob;
    private BlockPos block;
    private BlockPos stand;
    private int progress;
    private int needed;
    private int stage = -1;
    private int approach; // ticks without getting closer to the door
    private double best;
    private static final int STALL = 200;
    private int ticks;
    private final java.util.Map<BlockPos, Integer> bad = new java.util.HashMap<>();
    /** canUse runs every other tick (Mob.serverAiStep); look about once a second, from a different call for each mob. */
    private int check;

    public BreachGoal(TycoonEnemy mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.wave() == null || !TycoonConfig.COMMON.hordeBreaching.get()) {
            return false;
        }
        if (check == 0) {
            check = 1 + Math.floorMod(mob.getId(), 10);
        }
        if (--check > 0) {
            return false;
        }
        check = 10;
        LivingEntity t = mob.getTarget();
        if (t == null || !t.isAlive() || mob.distanceToSqr(t) > 56 * 56) {
            return why("no target in reach", t);
        }
        WaveManager.Wave w = WaveManager.byId(mob.wave());
        if (w == null || (!w.isFinale() && w.tier() < TycoonConfig.COMMON.breachFromHorde.get())) {
            return why(w == null ? "its wave is over" : "too early a horde", t);
        }
        if (!ForgeEventFactory.getMobGriefingEvent(mob.level(), mob)) {
            return why("mob griefing is off", t);
        }
        Path path = mob.getNavigation().createPath(t, 1);
        if (path != null && path.canReach()) {
            return why("it can walk there", t);
        }
        BlockPos from = path != null && path.getEndNode() != null ? path.getEndNode().asBlockPos() : mob.blockPosition();
        BlockPos hit = door(from, t.blockPosition());
        if (hit == null && !from.equals(mob.blockPosition())) {
            hit = door(mob.blockPosition(), t.blockPosition());
        }
        if (hit == null) {
            return why("no door near " + from.toShortString() + (path == null ? " (no path)" : ""), t);
        }
        block = hit;
        stand = front(hit, t.blockPosition());
        progress = 0;
        approach = 0;
        best = Double.MAX_VALUE;
        stage = -1;
        needed = ticksFor(mob.level().getBlockState(hit), hit);
        if (logged < 5) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: a {} at {} goes for {} at {} ({} ticks)", mob.kind().id, mob.blockPosition().toShortString(),
                    BuiltInRegistries.BLOCK.getKey(mob.level().getBlockState(hit).getBlock()), hit.toShortString(), needed);
        }
        return true;
    }

    /** A few lines in the log about why a horde zombie is not breaking a door down (for testing). */
    private boolean why(String reason, LivingEntity t) {
        if (debug < 8 && mob.wave() != null && mob.kind() == EnemyKind.JUGGERNAUT) {
            debug++;
            TaczTycoon.LOGGER.info("TaCZ Tycoon: a {} at {} breaks no door: {} (target {})", mob.kind().id, mob.blockPosition().toShortString(),
                    reason, t == null ? "none" : t.getType().getDescriptionId());
        }
        return false;
    }

    /** Where to stand to hit a door: its outer side, away from the target shut in behind it. */
    private BlockPos front(BlockPos door, BlockPos target) {
        BlockState s = mob.level().getBlockState(door);
        if (!s.hasProperty(DoorBlock.FACING)) {
            return door;
        }
        net.minecraft.core.Direction f = s.getValue(DoorBlock.FACING);
        BlockPos a = door.relative(f);
        BlockPos b = door.relative(f.getOpposite());
        return a.distSqr(target) >= b.distSqr(target) ? a : b;
    }

    /** The closed door (its lower half) nearest the target, skipping doors it recently failed to reach. */
    private BlockPos door(BlockPos from, BlockPos target) {
        Level level = mob.level();
        List<BlockPos> doors = new ArrayList<>();
        // the doors into wherever the target is: within 10 blocks of it
        for (BlockPos p : BlockPos.betweenClosed(target.offset(-10, -3, -10), target.offset(10, 3, 10))) {
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.DOORS) && s.hasProperty(DoorBlock.HALF) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && s.hasProperty(DoorBlock.OPEN) && !s.getValue(DoorBlock.OPEN) && canBreak(level, p, s)) {
                doors.add(p.immutable());
            }
        }
        doors.sort(Comparator.comparingDouble(p -> p.distSqr(target)));
        bad.values().removeIf(until -> until < mob.tickCount);
        for (BlockPos d : doors) {
            if (!bad.containsKey(d)) {
                return d; // a door it could not get to is skipped for half a minute
            }
        }
        return null;
    }

    private boolean canBreak(Level level, BlockPos p, BlockState s) {
        if (!s.is(BlockTags.DOORS) || s.hasBlockEntity() || s.is(DefenceTags.HORDE_PROOF)) {
            return false; // doors only
        }
        float hard = s.getDestroySpeed(level, p);
        return hard >= 0.0F && hard <= TycoonConfig.COMMON.breachMaxHardness.get() && ForgeHooks.canEntityDestroy(level, p, mob);
    }

    private int ticksFor(BlockState s, BlockPos p) {
        double t = Math.max(0.2F, s.getDestroySpeed(mob.level(), p)) * TycoonConfig.COMMON.breachTicksPerHardness.get();
        if (s.is(DefenceTags.HORDE_TOUGH)) {
            t *= 4.0D;
        }
        if (mob.kind() == EnemyKind.JUGGERNAUT || mob.kind() == EnemyKind.DEMOLISHER || mob.kind().isBoss()) {
            t *= 0.5D;
        }
        return Math.max(10, (int) t);
    }

    @Override
    public boolean canContinueToUse() {
        if (block == null || mob.getTarget() == null || !mob.getTarget().isAlive() || approach > STALL) {
            return false;
        }
        BlockState s = mob.level().getBlockState(block);
        return s.hasProperty(DoorBlock.OPEN) && !s.getValue(DoorBlock.OPEN) && canBreak(mob.level(), block, s);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (block == null) {
            return; // broke through this tick; the goal stops at the next check (running goals tick between checks)
        }
        ticks++;
        Vec3 c = Vec3.atCenterOf(block);
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        // close enough to hit it: within arm's reach of the eyes (tall kinds reach blocks above their heads)
        double d = mob.getEyePosition().distanceTo(c);
        if (d > 3.3D) {
            // a long walk round to the door is fine; give up only after ten seconds of not getting any closer
            if (d < best - 0.5D) {
                best = d;
                approach = 0;
            } else {
                approach++;
            }
            if (mob.getNavigation().isDone() || ticks % 20 == 0) {
                mob.getNavigation().moveTo(stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D, 1.0D);
            }
            return;
        }
        mob.getNavigation().stop();
        if (ticks % 8 == 0) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
        Level level = mob.level();
        if (ticks % 20 == 0) {
            BlockState s = level.getBlockState(block);
            level.levelEvent(s.getSoundType(level, block, mob).getStepSound() == net.minecraft.sounds.SoundEvents.METAL_STEP ? 1020 : 1019,
                    block, 0);
        }
        progress++;
        int st = Math.min(9, progress * 10 / needed);
        if (st != stage) {
            stage = st;
            level.destroyBlockProgress(mob.getId(), block, st);
        }
        if (progress >= needed) {
            BlockState s = level.getBlockState(block);
            level.destroyBlockProgress(mob.getId(), block, -1);
            level.destroyBlock(block, true, mob);
            level.levelEvent(1021, block, 0);
            if (logged < 5) {
                logged++;
                TaczTycoon.LOGGER.info("TaCZ Tycoon: a {} broke through {} at {}", mob.kind().id, BuiltInRegistries.BLOCK.getKey(s.getBlock()),
                        block.toShortString());
            }
            block = null;
        }
    }

    @Override
    public void stop() {
        if (block != null && approach > STALL) {
            bad.put(block, mob.tickCount + 600);
        }
        if (block != null) {
            mob.level().destroyBlockProgress(mob.getId(), block, -1);
        }
        block = null;
        ticks = 0;
    }
}
