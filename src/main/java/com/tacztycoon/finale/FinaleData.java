package com.tacztycoon.finale;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Operation Last Stand, per world: the running siege (if any) and who has been evacuated (endless mode after that). */
public class FinaleData extends SavedData {
    public static final String NAME = "tacztycoon_finale";
    public static final int NONE = 0;
    public static final int SIEGE = 1;
    public static final int EVAC = 2;

    public int phase = NONE;
    @Nullable
    public BlockPos lz;
    @Nullable
    public UUID payer;
    public long paid;
    public boolean evacuated;
    public final Set<UUID> evacuees = new HashSet<>();

    public static FinaleData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FinaleData::load, FinaleData::new, NAME);
    }

    public static FinaleData load(CompoundTag tag) {
        FinaleData d = new FinaleData();
        d.phase = tag.getInt("Phase");
        d.lz = tag.contains("Lz") ? NbtUtils.readBlockPos(tag.getCompound("Lz")) : null;
        d.payer = tag.hasUUID("Payer") ? tag.getUUID("Payer") : null;
        d.paid = tag.getLong("Paid");
        d.evacuated = tag.getBoolean("Evacuated");
        for (Tag t : tag.getList("Evacuees", Tag.TAG_INT_ARRAY)) {
            d.evacuees.add(NbtUtils.loadUUID(t));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Phase", phase);
        if (lz != null) {
            tag.put("Lz", NbtUtils.writeBlockPos(lz));
        }
        if (payer != null) {
            tag.putUUID("Payer", payer);
        }
        tag.putLong("Paid", paid);
        tag.putBoolean("Evacuated", evacuated);
        ListTag list = new ListTag();
        for (UUID u : evacuees) {
            list.add(NbtUtils.createUUID(u));
        }
        tag.put("Evacuees", list);
        return tag;
    }
}
