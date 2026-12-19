package com.tacztycoon.worldevent;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/**
 * A world event that is over, waiting for the world to be put back the way it was: the blocks it changed go back once the
 * spot is loaded and nobody is standing in it (or, at the latest, at {@link #hardDue}).
 */
public final class EventCleanup {
    public final String type;
    public final BlockPos target;
    /** Same format as {@link WorldEvent#changes}. */
    public final List<CompoundTag> changes = new ArrayList<>();
    /** When the clean-up may start. */
    public final long due;
    /** After this it goes ahead even with someone close (and takes a secured crate's leftovers with it). */
    public final long hardDue;
    /** Someone secured the event: their crate stays until they empty it (or until {@link #hardDue}). */
    public final boolean secured;

    public EventCleanup(String type, BlockPos target, long due, long hardDue, boolean secured) {
        this.type = type;
        this.target = target;
        this.due = due;
        this.hardDue = hardDue;
        this.secured = secured;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Type", type);
        t.put("Target", NbtUtils.writeBlockPos(target));
        t.putLong("Due", due);
        t.putLong("HardDue", hardDue);
        t.putBoolean("Secured", secured);
        ListTag ch = new ListTag();
        ch.addAll(changes);
        t.put("Changes", ch);
        return t;
    }

    public static EventCleanup load(CompoundTag t) {
        EventCleanup c = new EventCleanup(t.getString("Type"), NbtUtils.readBlockPos(t.getCompound("Target")), t.getLong("Due"),
                t.getLong("HardDue"), t.getBoolean("Secured"));
        for (Tag x : t.getList("Changes", Tag.TAG_COMPOUND)) {
            c.changes.add((CompoundTag) x);
        }
        return c;
    }
}
