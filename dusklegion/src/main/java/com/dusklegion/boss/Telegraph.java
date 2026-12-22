package com.dusklegion.boss;

import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.TelegraphPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ground warnings for boss attacks, MMO style: a shape fills in over the wind-up and flashes when the blow lands. Whoever
 * reads them can step out in time; whoever does not, takes the hit.
 */
public final class Telegraph {
    public static final int CIRCLE = 0, CONE = 1, LINE = 2, RING = 3, DONUT = 4;
    /** Colours: the usual danger red, a boss's own colour where it has one. */
    public static final int RED = 0xFF3A2A, ORANGE = 0xFF8A2A, VIOLET = 0xB45AFF, SOUL = 0x5AD8FF, WHITE = 0xE8E8F0;

    private Telegraph() {
    }

    private static void send(ServerLevel level, Vec3 at, TelegraphPacket p) {
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(at) < 72.0D * 72.0D) {
                DLNetwork.sendTo(sp, p);
            }
        }
    }

    public static void circle(ServerLevel level, Vec3 c, float r, int ticks, int color) {
        send(level, c, new TelegraphPacket(CIRCLE, c.x, c.y, c.z, r, 0.0F, 0.0F, ticks, color));
    }

    /** A cone from {@code c} facing {@code yaw} (degrees, Minecraft's), {@code halfDeg} either side. */
    public static void cone(ServerLevel level, Vec3 c, float yaw, float r, float halfDeg, int ticks, int color) {
        send(level, c, new TelegraphPacket(CONE, c.x, c.y, c.z, r, halfDeg, yaw, ticks, color));
    }

    /** A strip from {@code c} out along {@code yaw}. */
    public static void line(ServerLevel level, Vec3 c, float yaw, float length, float width, int ticks, int color) {
        send(level, c, new TelegraphPacket(LINE, c.x, c.y, c.z, length, width, yaw, ticks, color));
    }

    /** A shockwave: a band racing out from {@code from} to {@code to} blocks over {@code ticks}. Jump it. */
    public static void ring(ServerLevel level, Vec3 c, float from, float to, int ticks, int color) {
        send(level, c, new TelegraphPacket(RING, c.x, c.y, c.z, from, to, 0.0F, ticks, color));
    }

    /** Everywhere between {@code inner} and {@code outer}: safe only close in (or far out). */
    public static void donut(ServerLevel level, Vec3 c, float inner, float outer, int ticks, int color) {
        send(level, c, new TelegraphPacket(DONUT, c.x, c.y, c.z, inner, outer, 0.0F, ticks, color));
    }
}
