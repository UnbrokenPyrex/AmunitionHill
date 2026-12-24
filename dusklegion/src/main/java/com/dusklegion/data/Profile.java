package com.dusklegion.data;

import com.dusklegion.config.DLConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One player's climb: level, experience, stats, Umbra and legion. */
public class Profile {
    public int level = 1;
    public long xp;
    public int points;
    public final int[] stats = new int[Stat.values().length];
    public float umbra = 50.0F;
    public final List<LegionRecord> legion = new ArrayList<>();
    /** Seen the "your echoes answer" message. */
    public boolean awakened;
    /** The ability bar: ability ids (null = empty). */
    public final String[] slots = new String[com.dusklegion.ability.Ability.SLOTS];
    /** Ability id -> game time it is ready again. */
    public final java.util.Map<String, Long> ready = new java.util.HashMap<>();
    /** Abilities the bar has already been offered (so one taken off the bar is not put back on). */
    public final java.util.Set<String> offered = new java.util.HashSet<>();
    /** How the legion carries itself (Stance ordinal): in the caller's shadow by default. */
    public int stance;
    /** The daily quest: when it runs out (game ticks), how far each task has come, done or not, days in a row. */
    public long questUntil = -1L;
    public final int[] quest = new int[4];
    public boolean questDone;
    public int questStreak;
    /** The hunter rank last announced (0 E ... 5 S). */
    public int hunterRank;
    /** Where the Guard stance holds, and in which dimension. */
    @Nullable
    public net.minecraft.core.BlockPos post;
    public String postDim = "";
    /** Game time of the last totem (the evoker's gift) and other once-in-a-while gifts, by gift id. */
    public final java.util.Map<String, Long> giftTimes = new java.util.HashMap<>();
    /** The Bond Arts this legion has found (by id). */
    public final java.util.Set<String> bonds = new java.util.LinkedHashSet<>();
    /** The gate record: one bit for each kind of gate (GateType ordinal) whose master this hunter has seen fall. */
    public int gateKinds;

    public com.dusklegion.shadow.Stance stance() {
        return com.dusklegion.shadow.Stance.byIndex(stance);
    }

    public int stat(Stat s) {
        return stats[s.ordinal()];
    }

    public boolean canBind() {
        return level >= DLConfig.COMMON.bindUnlockLevel.get();
    }

    public float maxUmbra() {
        return Progression.maxUmbra(this);
    }

    public int capacity() {
        return Progression.capacity(this);
    }

    public int deployedCount() {
        int n = 0;
        for (LegionRecord r : legion) {
            if (r.deployed) {
                n++;
            }
        }
        return n;
    }

    /** Shadows counted against the field limit: those called out by Arise do not count. */
    public int fieldCount() {
        int n = 0;
        for (LegionRecord r : legion) {
            if (r.deployed && r.tempUntil == 0L) {
                n++;
            }
        }
        return n;
    }

    @Nullable
    public LegionRecord record(UUID id) {
        for (LegionRecord r : legion) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        return null;
    }

    @Nullable
    public LegionRecord recordForEntity(UUID entity) {
        for (LegionRecord r : legion) {
            if (entity.equals(r.entity)) {
                return r;
            }
        }
        return null;
    }

    /** Newly unlocked abilities go into the first empty slot of the bar, once. True if the bar changed. */
    public boolean fillSlots() {
        boolean changed = false;
        for (com.dusklegion.ability.Ability a : com.dusklegion.ability.Ability.values()) {
            if (!a.unlocked(level) || offered.contains(a.id)) {
                continue;
            }
            offered.add(a.id);
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] == null) {
                    slots[i] = a.id;
                    changed = true;
                    break;
                }
            }
        }
        return changed;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Level", level);
        t.putLong("Xp", xp);
        t.putInt("Points", points);
        t.putIntArray("Stats", stats);
        t.putFloat("Umbra", umbra);
        t.putBoolean("Awakened", awakened);
        ListTag list = new ListTag();
        for (LegionRecord r : legion) {
            list.add(r.save());
        }
        t.put("Legion", list);
        CompoundTag bar = new CompoundTag();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) {
                bar.putString(String.valueOf(i), slots[i]);
            }
        }
        t.put("Slots", bar);
        CompoundTag rd = new CompoundTag();
        ready.forEach(rd::putLong);
        t.put("Ready", rd);
        ListTag of = new ListTag();
        for (String o : offered) {
            of.add(net.minecraft.nbt.StringTag.valueOf(o));
        }
        t.put("Offered", of);
        t.putInt("Stance", stance);
        t.putLong("QuestUntil", questUntil);
        t.putIntArray("Quest", quest);
        t.putBoolean("QuestDone", questDone);
        t.putInt("QuestStreak", questStreak);
        t.putInt("HunterRank", hunterRank);
        if (post != null) {
            t.putLong("Post", post.asLong());
            t.putString("PostDim", postDim);
        }
        CompoundTag gt = new CompoundTag();
        giftTimes.forEach(gt::putLong);
        t.put("GiftTimes", gt);
        ListTag bl = new ListTag();
        for (String b : bonds) {
            bl.add(net.minecraft.nbt.StringTag.valueOf(b));
        }
        t.put("Bonds", bl);
        t.putInt("GateKinds", gateKinds);
        return t;
    }

    public static Profile load(CompoundTag t) {
        Profile p = new Profile();
        p.level = Math.max(1, t.getInt("Level"));
        p.xp = t.getLong("Xp");
        p.points = t.getInt("Points");
        int[] s = t.getIntArray("Stats");
        System.arraycopy(s, 0, p.stats, 0, Math.min(s.length, p.stats.length));
        p.umbra = t.getFloat("Umbra");
        p.awakened = t.getBoolean("Awakened");
        for (Tag e : t.getList("Legion", Tag.TAG_COMPOUND)) {
            p.legion.add(LegionRecord.load((CompoundTag) e));
        }
        CompoundTag bar = t.getCompound("Slots");
        for (int i = 0; i < p.slots.length; i++) {
            String id = bar.getString(String.valueOf(i));
            p.slots[i] = com.dusklegion.ability.Ability.byId(id) != null ? id : null;
        }
        CompoundTag rd = t.getCompound("Ready");
        for (String k : rd.getAllKeys()) {
            p.ready.put(k, rd.getLong(k));
        }
        for (Tag o : t.getList("Offered", Tag.TAG_STRING)) {
            p.offered.add(o.getAsString());
        }
        p.stance = t.contains("Stance") ? t.getInt("Stance") : 0;
        p.questUntil = t.contains("QuestUntil") ? t.getLong("QuestUntil") : -1L;
        int[] q = t.getIntArray("Quest");
        System.arraycopy(q, 0, p.quest, 0, Math.min(q.length, p.quest.length));
        p.questDone = t.getBoolean("QuestDone");
        p.questStreak = t.getInt("QuestStreak");
        p.hunterRank = t.contains("HunterRank") ? t.getInt("HunterRank") : HunterRank.of(p.level);
        if (t.contains("Post")) {
            p.post = net.minecraft.core.BlockPos.of(t.getLong("Post"));
            p.postDim = t.getString("PostDim");
        }
        CompoundTag gt = t.getCompound("GiftTimes");
        for (String k : gt.getAllKeys()) {
            p.giftTimes.put(k, gt.getLong(k));
        }
        ListTag bl = t.getList("Bonds", Tag.TAG_STRING);
        for (int i = 0; i < bl.size(); i++) {
            p.bonds.add(bl.getString(i));
        }
        p.gateKinds = t.getInt("GateKinds");
        return p;
    }
}
