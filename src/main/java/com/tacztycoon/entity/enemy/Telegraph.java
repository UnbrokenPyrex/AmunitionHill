package com.tacztycoon.entity.enemy;

import com.tacztycoon.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The warnings the armed undead give before they hurt you, so a player who watches and listens can always get out of
 * the way: a small red alert icon over them while they aim (with the click of a safety going to fire), flashing with a
 * glint at the muzzle when the aim locks, and a ring on the ground where an arc will strike. Sent to every player within
 * 96 blocks (further than normal particles), so a marksman's warning shows too.
 */
public final class Telegraph {
    private static final double RANGE = 96.0D;

    private Telegraph() {
    }

    /** The point a little in front of the mob's eyes: where the glint shows when its aim locks. */
    public static Vec3 muzzle(TycoonEnemy mob) {
        return mob.getEyePosition().add(mob.getLookAngle().scale(0.45D)).add(0, -0.12D, 0);
    }

    /** The red alert icon over something taking aim (sent every other tick while it aims; each one lasts 4 ticks). */
    public static void alert(ServerLevel level, Entity shooter, boolean locked) {
        alert(level, new Vec3(shooter.getX(), shooter.getY() + shooter.getBbHeight() + 0.55D, shooter.getZ()), locked);
    }

    public static void alert(ServerLevel level, Vec3 at, boolean locked) {
        send(level, locked ? ModParticles.AIM_LOCK.get() : ModParticles.AIM_ALERT.get(), at, 1, 0.0D, 0.0D);
    }

    /** The bright flash at the muzzle when the aim locks: the shot follows 0.4 s later. */
    public static void glint(ServerLevel level, Vec3 at) {
        send(level, ParticleTypes.FLASH, at, 1, 0.0D, 0.0D);
        send(level, ParticleTypes.END_ROD, at, 6, 0.12D, 0.02D);
    }

    /** An orange ring on the ground: get out before it goes off. */
    public static void ring(ServerLevel level, Vec3 center, double radius) {
        ring(level, center, radius, ModParticles.DANGER_RING.get());
    }

    /** A ring of particles on the ground. */
    public static void ring(ServerLevel level, Vec3 center, double radius, ParticleOptions particle) {
        int n = (int) Math.max(16, radius * 10);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            send(level, particle, center.add(Math.cos(a) * radius, 0.15D, Math.sin(a) * radius), 1, 0.0D, 0.0D);
        }
    }

    private static void send(ServerLevel level, ParticleOptions p, Vec3 at, int count, double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < RANGE * RANGE) {
                level.sendParticles(player, p, true, at.x, at.y, at.z, count, spread, spread, spread, speed);
            }
        }
    }
}
