package com.tacztycoon.entity.enemy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The warnings the armed undead give before they hurt you, so a player who watches and listens can always get out of
 * the way: a red laser while they aim, a flash at the muzzle when the aim locks, a ring on the ground where an arc
 * will strike. Sent to every player within 96 blocks (further than normal particles), so a marksman's laser shows too.
 */
public final class Telegraph {
    /** Dim red while tracking, bright red once locked. */
    private static final DustParticleOptions TRACKING = new DustParticleOptions(new Vector3f(0.85F, 0.08F, 0.05F), 0.55F);
    private static final DustParticleOptions LOCKED = new DustParticleOptions(new Vector3f(1.0F, 0.25F, 0.15F), 0.95F);
    private static final double RANGE = 96.0D;

    private Telegraph() {
    }

    /** The point a little in front of the mob's eyes that its laser starts from. */
    public static Vec3 muzzle(TycoonEnemy mob) {
        return mob.getEyePosition().add(mob.getLookAngle().scale(0.45D)).add(0, -0.12D, 0);
    }

    public static void laser(ServerLevel level, Vec3 from, Vec3 to, boolean locked) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 0.5D) {
            return;
        }
        double step = locked ? 0.6D : 0.9D;
        int n = (int) Math.min(80, len / step);
        DustParticleOptions dust = locked ? LOCKED : TRACKING;
        for (int i = 1; i <= n; i++) {
            Vec3 p = from.add(d.scale(i / (double) n));
            send(level, dust, p, 1, 0.0D, 0.0D);
        }
    }

    /** The bright flash at the muzzle when the aim locks: the shot follows 0.4 s later. */
    public static void glint(ServerLevel level, Vec3 at) {
        send(level, ParticleTypes.FLASH, at, 1, 0.0D, 0.0D);
        send(level, ParticleTypes.END_ROD, at, 6, 0.12D, 0.02D);
    }

    /** A ring of particles on the ground: get out before it goes off. */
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
