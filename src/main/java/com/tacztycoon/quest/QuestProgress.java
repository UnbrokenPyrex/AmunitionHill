package com.tacztycoon.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Every player's quest book progress: finished quests, claimed rewards, and counters (kills, ticks, places visited). */
public class QuestProgress extends SavedData {
    public static final String NAME = "tacztycoon_quests";
    private final Map<UUID, Player> players = new HashMap<>();

    public static final class Player {
        public final Set<String> done = new HashSet<>();
        public final Set<String> claimed = new HashSet<>();
        /** "quest#task" -> progress for kill, check and dimension tasks. */
        public final Map<String, Integer> counts = new HashMap<>();

        public int count(String quest, int task) {
            return counts.getOrDefault(quest + "#" + task, 0);
        }
    }

    public static QuestProgress get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(QuestProgress::load, QuestProgress::new, NAME);
    }

    public Player of(UUID id) {
        return players.computeIfAbsent(id, k -> new Player());
    }

    public void reset(UUID id) {
        players.remove(id);
        setDirty();
    }

    public static QuestProgress load(CompoundTag tag) {
        QuestProgress q = new QuestProgress();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            CompoundTag p = all.getCompound(key);
            Player pl = new Player();
            for (Tag t : p.getList("Done", Tag.TAG_STRING)) {
                pl.done.add(t.getAsString());
            }
            for (Tag t : p.getList("Claimed", Tag.TAG_STRING)) {
                pl.claimed.add(t.getAsString());
            }
            CompoundTag c = p.getCompound("Counts");
            for (String k : c.getAllKeys()) {
                pl.counts.put(k, c.getInt(k));
            }
            try {
                q.players.put(UUID.fromString(key), pl);
            } catch (IllegalArgumentException ignored) {
                // not a player id
            }
        }
        return q;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        players.forEach((id, pl) -> {
            CompoundTag p = new CompoundTag();
            ListTag done = new ListTag();
            pl.done.forEach(s -> done.add(StringTag.valueOf(s)));
            p.put("Done", done);
            ListTag claimed = new ListTag();
            pl.claimed.forEach(s -> claimed.add(StringTag.valueOf(s)));
            p.put("Claimed", claimed);
            CompoundTag c = new CompoundTag();
            pl.counts.forEach(c::putInt);
            p.put("Counts", c);
            all.put(id.toString(), p);
        });
        tag.put("Players", all);
        return tag;
    }
}
