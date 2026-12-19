package com.tacztycoon.worldevent;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** World events in progress and when the next one is due, saved with the Overworld. */
public final class WorldEventData extends SavedData {
    private static final String NAME = "tacztycoon_world_events";
    public final List<WorldEvent> events = new ArrayList<>();
    /** Events that are over, waiting to put the world back. */
    public final List<EventCleanup> cleanups = new ArrayList<>();
    /** Game time of the next event (0 = not planned yet). */
    public long next;
    public int started;

    public static WorldEventData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(WorldEventData::load, WorldEventData::new, NAME);
    }

    static WorldEventData load(CompoundTag tag) {
        WorldEventData d = new WorldEventData();
        d.next = tag.getLong("Next");
        d.started = tag.getInt("Started");
        for (Tag t : tag.getList("Events", Tag.TAG_COMPOUND)) {
            WorldEvent e = WorldEvent.load((CompoundTag) t);
            if (e != null) {
                d.events.add(e);
            }
        }
        for (Tag t : tag.getList("Cleanups", Tag.TAG_COMPOUND)) {
            d.cleanups.add(EventCleanup.load((CompoundTag) t));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("Next", next);
        tag.putInt("Started", started);
        ListTag list = new ListTag();
        for (WorldEvent e : events) {
            list.add(e.save());
        }
        tag.put("Events", list);
        ListTag cl = new ListTag();
        for (EventCleanup c : cleanups) {
            cl.add(c.save());
        }
        tag.put("Cleanups", cl);
        return tag;
    }
}
