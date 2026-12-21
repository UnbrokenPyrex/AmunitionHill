package com.dusklegion.shadow;

import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shadows speak to their caller now and then: what they sense, when they move to shield a hurt caller. Sent as a key and
 * its arguments (an argument starting with # is itself a translation key); the client shows one at a time, and a
 * client setting turns them off. Each kind of whisper waits a while before it is said again.
 */
public final class Whispers {
    private static final Map<String, Long> LAST = new HashMap<>();
    private static final Map<UUID, Long> ANY = new HashMap<>();

    private Whispers() {
    }

    public static void say(ServerPlayer player, String kind, String... args) {
        long now = player.server.overworld().getGameTime();
        String key = player.getUUID() + "/" + kind;
        long gap = switch (kind) {
            case "sense", "lookout" -> 600L;
            case "guard" -> 900L;
            case "night" -> 12000L;
            default -> 100L;
        };
        if (now - LAST.getOrDefault(key, -100000L) < gap || now - ANY.getOrDefault(player.getUUID(), -100000L) < 60L) {
            return;
        }
        LAST.put(key, now);
        ANY.put(player.getUUID(), now);
        StringBuilder b = new StringBuilder("whisper.dusklegion.").append(kind);
        for (String a : args) {
            b.append('\u0001').append(a);
        }
        DLNetwork.sendTo(player, new EventPacket(EventPacket.WHISPER, 0, 0, 0.0F, b.toString()));
    }

    /** "north-east" and so on, from the caller to a point. */
    public static String direction(ServerPlayer from, double x, double z) {
        double a = Math.toDegrees(Math.atan2(x - from.getX(), -(z - from.getZ())));
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        int i = (int) Math.floorMod(Math.round(a / 45.0D), 8);
        return "#dir.dusklegion." + names[i];
    }
}
