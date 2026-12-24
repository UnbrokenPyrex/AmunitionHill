package com.dusklegion.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What a gate's halls do to those fighting in them, by its kind: the roof comes down, spores and gas drift, vents burst
 * into flame, the cold creeps in (stand by a fire), the lights gutter, the floor falls away into nothing, shells come
 * down, the floor runs live. Every one of them is shown before it lands, on the spot it will land: move.
 */
public final class GateHazards {
    /** Something on its way: when it lands, and what it does. */
    private record Pending(long at, Runnable run) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    /** When each fighting room may next be struck (dungeon id * 64 + room index). */
    private static final Map<Long, Long> NEXT = new HashMap<>();

    private GateHazards() {
    }

    private static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F), size);
    }

    /** Every tick for each dungeon with someone in it: what is on its way lands, and nobody falls for ever. */
    static void dungeonTick(ServerLevel level, Dungeon d, List<ServerPlayer> inside, long now) {
        if (!PENDING.isEmpty()) {
            List<Pending> due = new ArrayList<>();
            for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (p.at <= now) {
                    due.add(p);
                    it.remove();
                }
            }
            for (Pending p : due) {
                try {
                    p.run.run();
                } catch (RuntimeException e) {
                    com.dusklegion.DuskLegion.LOGGER.warn("Dusk Legion: a gate hazard failed", e);
                }
            }
        }
        if (now % 5 == 0) {
            falls(level, d, inside);
        }
    }

    /**
     * Over the edge: below its hall's floor a player is pulled back up onto the floor where they went in, a little hurt;
     * so is any of the gate's creatures that falls.
     */
    private static void falls(ServerLevel level, Dungeon d, List<ServerPlayer> inside) {
        for (ServerPlayer sp : inside) {
            Dungeon.Room r = roomUnder(d, sp.getX(), sp.getZ());
            if (r != null && sp.getY() < r.floorY - 2.5D) {
                BlockPos back = safe(level, r, sp.blockPosition());
                sp.teleportTo(back.getX() + 0.5D, back.getY(), back.getZ() + 0.5D);
                sp.fallDistance = 0.0F;
                sp.hurt(level.damageSources().fellOutOfWorld(), 3.0F + d.tier.ordinal());
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 30, 0.4D, 0.8D, 0.4D, 0.05D);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.6F);
                sp.displayClientMessage(Component.translatable("message.dusklegion.void_fall").withStyle(st -> st.withColor(0xB070FF)), true);
            }
        }
        for (Dungeon.Room r : d.rooms) {
            if (r.state != 1) {
                continue;
            }
            for (java.util.UUID u : r.mobs) {
                Entity e = level.getEntity(u);
                if (e instanceof Mob m && m.isAlive() && m.getY() < r.floorY - 2.5D && !m.isNoGravity()) {
                    BlockPos back = safe(level, r, r.centre());
                    m.teleportTo(back.getX() + 0.5D, back.getY(), back.getZ() + 0.5D);
                    m.fallDistance = 0.0F;
                }
            }
        }
    }

    private static Dungeon.Room roomUnder(Dungeon d, double x, double z) {
        for (Dungeon.Room r : d.rooms) {
            if (x >= r.minX && x <= r.maxX + 1 && z >= r.minZ && z <= r.maxZ + 1) {
                return r;
            }
        }
        return null;
    }

    /** The nearest spot to stand on in a room (searching out from a point). */
    public static BlockPos safe(ServerLevel level, Dungeon.Room r, BlockPos near) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (int x = r.minX; x <= r.maxX; x++) {
            for (int z = r.minZ; z <= r.maxZ; z++) {
                for (int y = r.floorY - 1; y <= r.floorY + 3; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (standable(level, p)) {
                        double dd = p.distSqr(near);
                        if (dd < bd) {
                            bd = dd;
                            best = p;
                        }
                        break;
                    }
                }
            }
        }
        return best == null ? r.centre() : best;
    }

    /** Feet here: air to stand in, solid (not liquid, not fire) beneath. */
    public static boolean standable(Level level, BlockPos p) {
        BlockState below = level.getBlockState(p.below());
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && !below.getCollisionShape(level, p.below()).isEmpty() && level.getFluidState(p.below()).isEmpty()
                && !below.is(Blocks.MAGMA_BLOCK) && !below.is(Blocks.CAMPFIRE) && !below.is(Blocks.SOUL_CAMPFIRE);
    }

    /** For each hall where a fight is on (the master's too): now and then, its gate's hazard. */
    static void roomTick(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        GateType.Hazard hz = d.type.hazard;
        if (hz == GateType.Hazard.NONE) {
            return;
        }
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer sp : inside) {
            if (room.inside().inflate(0.5D, 3.0D, 0.5D).contains(sp.position())) {
                here.add(sp);
            }
        }
        if (here.isEmpty()) {
            return;
        }
        if (hz == GateType.Hazard.FROST) {
            if (now % 5 == 0) {
                frost(level, here, now);
            }
            return;
        }
        long key = (long) d.id * 64L + index;
        Long next = NEXT.get(key);
        if (next == null) {
            NEXT.put(key, now + 60L + level.random.nextInt(60));
            return;
        }
        if (now < next) {
            return;
        }
        int tier = d.tier.ordinal();
        int every = switch (hz) {
            case DARKNESS -> 260;
            case ARTILLERY, CAVE_IN -> 130;
            case SPORES, GAS -> 150;
            default -> 110;
        };
        NEXT.put(key, now + every - tier * 10L + level.random.nextInt(60) - (room.master ? 20L : 0L));
        ServerPlayer target = here.get(level.random.nextInt(here.size()));
        switch (hz) {
            case CAVE_IN -> caveIn(level, d, room, target, now);
            case SPORES, GAS -> cloud(level, d, room, target, hz == GateType.Hazard.GAS);
            case VENTS -> vent(level, d, room, target, now);
            case DARKNESS -> dark(level, here, now);
            case ARTILLERY -> {
                int shells = 2 + tier / 2;
                for (int i = 0; i < shells; i++) {
                    shell(level, d, room, here.get(level.random.nextInt(here.size())), now + i * 8L);
                }
            }
            case SHOCK -> shock(level, d, room, target, now);
            case VOID -> rift(level, d, room, target, now);
            default -> {
            }
        }
    }

    /** A spot on the floor near someone (where it will land), never in a doorway. */
    private static Vec3 near(ServerLevel level, Dungeon.Room room, LivingEntity t, double spread) {
        for (int i = 0; i < 10; i++) {
            double x = t.getX() + (level.random.nextDouble() - 0.5D) * 2.0D * spread, z = t.getZ() + (level.random.nextDouble() - 0.5D) * 2.0D * spread;
            if (x < room.minX + 0.5D || x > room.maxX + 0.5D || z < room.minZ + 0.5D || z > room.maxZ + 0.5D) {
                continue;
            }
            BlockPos s = safe(level, room, BlockPos.containing(x, t.getY(), z));
            if (s.distSqr(BlockPos.containing(x, s.getY(), z)) <= 2) {
                return new Vec3(x, s.getY(), z);
            }
        }
        return t.position();
    }

    private static List<LivingEntity> within(ServerLevel level, Vec3 at, double r, double h) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(r, h, r))) {
            double dx = le.getX() - at.x, dz = le.getZ() - at.z;
            if (dx * dx + dz * dz <= r * r && le instanceof net.minecraft.world.entity.player.Player p && !p.isCreative() && !p.isSpectator()) {
                out.add(le);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------------------------------------------- the hazards

    private static void caveIn(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, long now) {
        Vec3 at = near(level, room, t, 1.5D);
        double top = room.floorY + room.height;
        BlockState rock = d.type.palette().wall()[0];
        level.playSound(null, at.x, top, at.z, SoundEvents.GRAVEL_BREAK, SoundSource.HOSTILE, 1.4F, 0.5F);
        for (int k = 0; k < 6; k++) {
            long when = now + k * 5L;
            PENDING.add(new Pending(when, () -> {
                level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, rock), at.x, top - 0.2D, at.z, 10, 0.9D, 0.1D, 0.9D, 0.0D);
                for (int a = 0; a < 12; a++) {
                    double ang = a * Math.PI / 6.0D;
                    level.sendParticles(dust(0x8A7A6A, 0.9F), at.x + Math.cos(ang) * 1.8D, at.y + 0.1D, at.z + Math.sin(ang) * 1.8D, 1, 0, 0, 0, 0);
                }
            }));
        }
        PENDING.add(new Pending(now + 34L, () -> {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock), at.x, at.y + 0.5D, at.z, 60, 1.0D, 0.6D, 1.0D, 0.2D);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.DRIPSTONE_BLOCK_BREAK, SoundSource.HOSTILE, 1.6F, 0.6F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.5F, 1.6F);
            for (LivingEntity le : within(level, at, 1.8D, 2.5D)) {
                le.hurt(level.damageSources().fallingBlock(null), 4.0F + d.tier.ordinal() * 1.5F);
                le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
            }
        }));
    }

    private static void cloud(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, boolean gas) {
        Vec3 at = near(level, room, t, 3.0D);
        AreaEffectCloud c = new AreaEffectCloud(level, at.x, at.y, at.z);
        c.setRadius(2.2F + d.tier.ordinal() * 0.15F);
        c.setWaitTime(30);
        c.setDuration(160);
        c.setRadiusPerTick(0.0F);
        c.setFixedColor(gas ? 0xA0B060 : 0x80C040);
        c.addEffect(new MobEffectInstance(MobEffects.POISON, 60, d.tier.ordinal() >= 3 ? 1 : 0));
        if (gas) {
            c.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        } else {
            c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        }
        level.addFreshEntity(c);
        level.playSound(null, at.x, at.y, at.z, gas ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.HOSTILE, 1.0F, 0.6F);
        level.sendParticles(gas ? ParticleTypes.SMOKE : ParticleTypes.SPORE_BLOSSOM_AIR, at.x, at.y + 1.0D, at.z, 30, 1.2D, 0.5D, 1.2D, 0.01D);
    }

    private static void vent(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, long now) {
        Vec3 at = near(level, room, t, 2.0D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.4F, 0.6F);
        for (int k = 0; k < 7; k++) {
            PENDING.add(new Pending(now + k * 4L, () -> {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.1D, at.z, 3, 0.4D, 0.05D, 0.4D, 0.02D);
                level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.1D, at.z, 1, 0.3D, 0.0D, 0.3D, 0.0D);
                for (int a = 0; a < 10; a++) {
                    double ang = a * Math.PI / 5.0D;
                    level.sendParticles(dust(0xFF6020, 0.8F), at.x + Math.cos(ang) * 1.3D, at.y + 0.1D, at.z + Math.sin(ang) * 1.3D, 1, 0, 0, 0, 0);
                }
            }));
        }
        PENDING.add(new Pending(now + 30L, () -> {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.4F, 0.5F);
            for (int y = 0; y < 8; y++) {
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + y * 0.5D, at.z, 6, 0.3D, 0.2D, 0.3D, 0.02D);
            }
            for (LivingEntity le : within(level, at, 1.3D, 3.0D)) {
                le.hurt(level.damageSources().inFire(), 4.0F + d.tier.ordinal() * 1.2F);
                le.setSecondsOnFire(3);
            }
        }));
    }

    private static void frost(ServerLevel level, List<ServerPlayer> here, long now) {
        for (ServerPlayer sp : here) {
            if (!sp.canFreeze() || sp.isCreative() || sp.isSpectator()) {
                continue;
            }
            if (warm(level, sp.blockPosition())) {
                if (now % 40 == 0 && sp.getTicksFrozen() > 0) {
                    level.sendParticles(sp, ParticleTypes.FLAME, false, sp.getX(), sp.getY() + 0.3D, sp.getZ(), 2, 0.3D, 0.1D, 0.3D, 0.0D);
                }
                continue;
            }
            sp.setTicksFrozen(Math.min(sp.getTicksRequiredToFreeze() + 20, sp.getTicksFrozen() + 16));
            if (now % 20 == 0) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, sp.getX(), sp.getY() + 1.2D, sp.getZ(), 6, 0.6D, 0.6D, 0.6D, 0.01D);
            }
            if (sp.getTicksFrozen() >= sp.getTicksRequiredToFreeze() && now % 100 == 0) {
                sp.displayClientMessage(Component.translatable("message.dusklegion.frost").withStyle(st -> st.withColor(0x9ACBEF)), true);
            }
        }
    }

    /** A fire within four blocks keeps the cold off. */
    private static boolean warm(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4))) {
            BlockState s = level.getBlockState(p);
            if ((s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE)
                    || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK)) {
                return true;
            }
        }
        return false;
    }

    private static void dark(ServerLevel level, List<ServerPlayer> here, long now) {
        List<ServerPlayer> who = here.stream().filter(sp -> !sp.isCreative() && !sp.isSpectator()).toList();
        if (who.isEmpty()) {
            return;
        }
        for (ServerPlayer sp : who) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.6F, 0.5F);
        }
        PENDING.add(new Pending(now + 20L, () -> {
            for (ServerPlayer sp : who) {
                if (sp.isAlive()) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
                    sp.displayClientMessage(Component.translatable("message.dusklegion.lights_gutter").withStyle(st -> st.withColor(0x8A8A9A)), true);
                }
            }
        }));
    }

    private static void shell(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, long when) {
        Vec3 at = near(level, room, t, 3.0D);
        for (int k = 0; k < 10; k++) {
            int kk = k;
            PENDING.add(new Pending(when + k * 4L, () -> {
                double r = 2.4D - kk * 0.1D;
                for (int a = 0; a < 16; a++) {
                    double ang = a * Math.PI / 8.0D;
                    level.sendParticles(dust(0xE03020, 1.0F), at.x + Math.cos(ang) * r, at.y + 0.1D, at.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                }
                if (kk == 4) {
                    level.playSound(null, at.x, at.y + 6.0D, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.4F, 0.5F);
                }
            }));
        }
        PENDING.add(new Pending(when + 42L, () -> level.explode(null, at.x, at.y + 0.2D, at.z, 1.6F + d.tier.ordinal() * 0.15F, Level.ExplosionInteraction.NONE)));
    }

    private static void shock(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, long now) {
        BlockPos c = BlockPos.containing(near(level, room, t, 1.0D));
        level.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.0F, 1.8F);
        for (int k = 0; k < 6; k++) {
            PENDING.add(new Pending(now + k * 4L, () -> {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.getX() + dx + 0.5D, c.getY() + 0.05D, c.getZ() + dz + 0.5D, 2, 0.3D, 0.0D, 0.3D, 0.0D);
                    }
                }
            }));
        }
        PENDING.add(new Pending(now + 26L, () -> {
            level.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.6F, 1.6F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.getX() + 0.5D, c.getY() + 0.5D, c.getZ() + 0.5D, 60, 1.3D, 0.6D, 1.3D, 0.3D);
            for (LivingEntity le : within(level, Vec3.atBottomCenterOf(c), 1.9D, 1.5D)) {
                if (le.onGround()) {
                    le.hurt(level.damageSources().lightningBolt(), 4.0F + d.tier.ordinal() * 1.5F);
                    le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                }
            }
        }));
    }

    /** A rift tears open under someone: a ring of the void's light, then it pulls. */
    private static void rift(ServerLevel level, Dungeon d, Dungeon.Room room, ServerPlayer t, long now) {
        Vec3 at = near(level, room, t, 1.5D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 0.4F, 1.8F);
        for (int k = 0; k < 8; k++) {
            int kk = k;
            PENDING.add(new Pending(now + k * 4L, () -> {
                double r = 2.2D - kk * 0.12D;
                for (int a = 0; a < 14; a++) {
                    double ang = a * Math.PI / 7.0D + kk * 0.3D;
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x + Math.cos(ang) * r, at.y + 0.1D, at.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                }
            }));
        }
        PENDING.add(new Pending(now + 34L, () -> {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 0.6F, 0.5F);
            level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 0.5D, at.z, 80, 1.2D, 0.5D, 1.2D, 0.6D);
            for (LivingEntity le : within(level, at, 2.0D, 2.0D)) {
                le.hurt(level.damageSources().magic(), 3.0F + d.tier.ordinal() * 1.5F);
                le.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 0));
            }
        }));
    }

    /** A gate closes or empties: nothing of it is left to land. */
    static void forget(int dungeonId) {
        NEXT.keySet().removeIf(k -> k / 64L == dungeonId);
    }

    /** The server stops: nothing carries over. */
    public static void clear() {
        PENDING.clear();
        NEXT.clear();
    }
}
