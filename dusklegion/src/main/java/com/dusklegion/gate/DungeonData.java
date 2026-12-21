package com.dusklegion.gate;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Every gate the world has seen, kept with the world. Closed ones are kept a little while, then forgotten. */
public class DungeonData extends SavedData {
    private static final String NAME = "dusklegion_gates";
    public final Map<Integer, Dungeon> dungeons = new LinkedHashMap<>();
    public int nextId = 1;

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DungeonData::load, DungeonData::new, NAME);
    }

    @Nullable
    public Dungeon byId(int id) {
        return dungeons.get(id);
    }

    public static DungeonData load(CompoundTag tag) {
        DungeonData d = new DungeonData();
        d.nextId = Math.max(1, tag.getInt("NextId"));
        for (Tag e : tag.getList("Dungeons", Tag.TAG_COMPOUND)) {
            Dungeon g = Dungeon.load((CompoundTag) e);
            d.dungeons.put(g.id, g);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("NextId", nextId);
        ListTag l = new ListTag();
        for (Dungeon g : dungeons.values()) {
            l.add(g.save());
        }
        tag.put("Dungeons", l);
        return tag;
    }

    @Override
    public boolean isDirty() {
        return true;
    }
}
