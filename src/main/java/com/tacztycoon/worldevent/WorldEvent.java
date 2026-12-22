package com.tacztycoon.worldevent;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One world event in progress (Overworld only). */
public final class WorldEvent {
    /** Announced; nothing placed yet (the crate or nest goes down once the spot is loaded). */
    public static final int ANNOUNCED = 0;
    /** The crate, wreck or nest is in the world; guards come when a player gets close. */
    public static final int PLACED = 1;
    /** Guards are out. */
    public static final int GUARDED = 2;
    /** Over (a relay's uplink done): taken off the list on the next pass. */
    public static final int FINISHED = 9;

    public final UUID id;
    public final WorldEventType type;
    public final BlockPos pos;
    public final long created;
    public final long expires;
    public int stage;
    /** Where the cargo crate (or nest) ended up. */
    public BlockPos target;
    public final List<UUID> mobs = new ArrayList<>();
    /** A relay's uplink, in seconds held. */
    public int progress;
    /** A bounty target's name. */
    public String name = "";
    /** Every block the event changed: {Pos, Was (the block state before), Placed (block id)}, oldest first. */
    public final List<CompoundTag> changes = new ArrayList<>();

    public WorldEvent(UUID id, WorldEventType type, BlockPos pos, long created, long expires) {
        this.id = id;
        this.type = type;
        this.pos = pos;
        this.created = created;
        this.expires = expires;
        this.target = pos;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Type", type.id);
        t.put("Pos", NbtUtils.writeBlockPos(pos));
        t.put("Target", NbtUtils.writeBlockPos(target));
        t.putLong("Created", created);
        t.putLong("Expires", expires);
        t.putInt("Stage", stage);
        t.putInt("Progress", progress);
        t.putString("Name", name);
        ListTag list = new ListTag();
        for (UUID u : mobs) {
            list.add(NbtUtils.createUUID(u));
        }
        t.put("Mobs", list);
        ListTag ch = new ListTag();
        ch.addAll(changes);
        t.put("Changes", ch);
        return t;
    }

    public static WorldEvent load(CompoundTag t) {
        WorldEventType type = WorldEventType.byId(t.getString("Type"));
        if (type == null || !t.hasUUID("Id")) {
            return null;
        }
        WorldEvent e = new WorldEvent(t.getUUID("Id"), type, NbtUtils.readBlockPos(t.getCompound("Pos")), t.getLong("Created"),
                t.getLong("Expires"));
        e.target = t.contains("Target") ? NbtUtils.readBlockPos(t.getCompound("Target")) : e.pos;
        e.stage = t.getInt("Stage");
        e.progress = t.getInt("Progress");
        e.name = t.getString("Name");
        for (Tag m : t.getList("Mobs", Tag.TAG_INT_ARRAY)) {
            e.mobs.add(NbtUtils.loadUUID(m));
        }
        for (Tag c : t.getList("Changes", Tag.TAG_COMPOUND)) {
            e.changes.add((CompoundTag) c);
        }
        return e;
    }
}
