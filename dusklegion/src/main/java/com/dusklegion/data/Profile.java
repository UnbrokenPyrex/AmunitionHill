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
        return p;
    }
}
