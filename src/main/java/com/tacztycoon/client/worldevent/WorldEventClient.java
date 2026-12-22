package com.tacztycoon.client.worldevent;

import com.tacztycoon.network.WorldEventsPacket;
import com.tacztycoon.worldevent.WorldEventType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The world events the server told us about, and which one the HUD points to. */
public final class WorldEventClient {
    private static List<WorldEventsPacket.Entry> events = List.of();
    private static final Set<UUID> seen = new HashSet<>();
    private static UUID tracked;
    /** Client game time when the newest event arrived (the HUD marker flashes for a while). */
    private static long arrived = -1000L;

    private WorldEventClient() {
    }

    public static void set(List<WorldEventsPacket.Entry> list) {
        events = List.copyOf(list);
        boolean fresh = false;
        for (WorldEventsPacket.Entry e : list) {
            if (seen.add(e.id())) {
                fresh = true;
            }
        }
        if (fresh && Minecraft.getInstance().level != null) {
            arrived = Minecraft.getInstance().level.getGameTime();
        }
        if (tracked != null && list.stream().noneMatch(e -> e.id().equals(tracked))) {
            tracked = null;
        }
    }

    public static List<WorldEventsPacket.Entry> events() {
        return events;
    }

    public static long arrived() {
        return arrived;
    }

    @Nullable
    public static UUID tracked() {
        return tracked;
    }

    public static void track(@Nullable UUID id) {
        tracked = id;
    }

    /** The tracked event, else the nearest one. */
    @Nullable
    public static WorldEventsPacket.Entry focus(Player p) {
        WorldEventsPacket.Entry best = null;
        double bestD = Double.MAX_VALUE;
        for (WorldEventsPacket.Entry e : events) {
            if (e.id().equals(tracked)) {
                return e;
            }
            double d = p.distanceToSqr(e.x() + 0.5D, e.y(), e.z() + 0.5D);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    public static WorldEventType type(WorldEventsPacket.Entry e) {
        WorldEventType[] all = WorldEventType.values();
        return all[Math.max(0, Math.min(all.length - 1, e.type()))];
    }

    public static Component name(WorldEventsPacket.Entry e) {
        return Component.translatable("event.tacztycoon." + type(e).id);
    }

    public static int color(WorldEventsPacket.Entry e) {
        return 0xFF000000 | type(e).color;
    }

    public static net.minecraft.world.item.ItemStack icon(WorldEventsPacket.Entry e) {
        return switch (type(e)) {
            case SUPPLY_DROP, CONVOY -> new net.minecraft.world.item.ItemStack(com.tacztycoon.registry.ModItems.SUPPLY_CRATE.get());
            case CRASH_SITE -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CAMPFIRE);
            case OUTBREAK -> new net.minecraft.world.item.ItemStack(com.tacztycoon.registry.ModItems.ZOMBIE_NEST.get());
            case BOUNTY -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL);
            case RELAY -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LIGHTNING_ROD);
        };
    }

    /** Seconds until the event is called off. */
    public static int secondsLeft(WorldEventsPacket.Entry e) {
        if (Minecraft.getInstance().level == null) {
            return 0;
        }
        return (int) Math.max(0L, (e.expires() - Minecraft.getInstance().level.getGameTime()) / 20L);
    }

    public static String compass(double dx, double dz) {
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        double ang = Math.toDegrees(Math.atan2(dx, -dz));
        return dirs[(int) Math.floorMod(Math.round(ang / 45.0D), 8)];
    }
}
