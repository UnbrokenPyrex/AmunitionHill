package com.dusklegion.data;

import com.dusklegion.DuskLegion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Every player's profile and legion, kept with the world (so a legion's owner can be offline). */
public class DuskData extends SavedData {
    private static final String NAME = DuskLegion.MODID;
    private final Map<UUID, Profile> profiles = new HashMap<>();

    public static DuskData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DuskData::load, DuskData::new, NAME);
    }

    public static Profile profile(MinecraftServer server, UUID player) {
        DuskData d = get(server);
        return d.profiles.computeIfAbsent(player, k -> {
            d.setDirty();
            return new Profile();
        });
    }

    public static void dirty(MinecraftServer server) {
        get(server).setDirty();
    }

    public Map<UUID, Profile> all() {
        return profiles;
    }

    public static DuskData load(CompoundTag tag) {
        DuskData d = new DuskData();
        CompoundTag p = tag.getCompound("Profiles");
        for (String key : p.getAllKeys()) {
            try {
                d.profiles.put(UUID.fromString(key), Profile.load(p.getCompound(key)));
            } catch (IllegalArgumentException e) {
                DuskLegion.LOGGER.warn("Dusk Legion: skipped a bad profile entry {}", key);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag p = new CompoundTag();
        for (Map.Entry<UUID, Profile> e : profiles.entrySet()) {
            p.put(e.getKey().toString(), e.getValue().save());
        }
        tag.put("Profiles", p);
        return tag;
    }

    @Override
    public boolean isDirty() {
        return true; // profiles change every second (Umbra); saving with the world is cheap
    }
}
