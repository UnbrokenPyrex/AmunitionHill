package com.dusklegion.progress;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashSet;
import java.util.Set;

/** One of a hunter's quests for the day: which, how far it has come, and what it pays. */
public final class ActiveQuest {
    public String id;
    public int need, have, stars;
    public boolean done;
    public long xp;
    /** The reward item (an id, or empty), how many, a Gate Sigil's tier (-1 if not one), and cash (dollars). */
    public String item = "";
    public int count, tier = -1, cash;
    /** What has been seen toward it (biomes, foods, chunks), for the quests that count different things. */
    public final Set<String> seen = new LinkedHashSet<>();

    public QuestDef def() {
        return QuestBook.byId(id);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Id", id);
        t.putInt("Need", need);
        t.putInt("Have", have);
        t.putInt("Stars", stars);
        t.putBoolean("Done", done);
        t.putLong("Xp", xp);
        t.putString("Item", item);
        t.putInt("Count", count);
        t.putInt("Tier", tier);
        t.putInt("Cash", cash);
        ListTag s = new ListTag();
        for (String v : seen) {
            s.add(StringTag.valueOf(v));
        }
        t.put("Seen", s);
        return t;
    }

    public static ActiveQuest load(CompoundTag t) {
        ActiveQuest q = new ActiveQuest();
        q.id = t.getString("Id");
        q.need = t.getInt("Need");
        q.have = t.getInt("Have");
        q.stars = t.getInt("Stars");
        q.done = t.getBoolean("Done");
        q.xp = t.getLong("Xp");
        q.item = t.getString("Item");
        q.count = t.getInt("Count");
        q.tier = t.contains("Tier") ? t.getInt("Tier") : -1;
        q.cash = t.getInt("Cash");
        ListTag s = t.getList("Seen", Tag.TAG_STRING);
        for (int i = 0; i < s.size(); i++) {
            q.seen.add(s.getString(i));
        }
        return q;
    }
}
