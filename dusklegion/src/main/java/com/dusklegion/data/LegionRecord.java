package com.dusklegion.data;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * One shadow in a player's legion. While deployed it is a living entity in the world ({@link #entity}); otherwise its
 * whole state rests here as NBT, to be summoned again.
 */
public class LegionRecord {
    public UUID id;
    /** Entity type id, e.g. minecraft:zombie. */
    public String type;
    /** The entity's saved state (without position or UUID). */
    public CompoundTag nbt;
    public String name;
    public int kills;
    public int rank;
    public float maxHealth;
    public float power;
    /** Game time before which a destroyed shadow cannot be summoned. */
    public long restUntil;
    /** In the world right now (or meant to be: it comes back with its caller after a log-out or a portal). */
    public boolean deployed;
    @Nullable
    public UUID entity;

    public LegionRecord() {
    }

    public LegionRecord(String type, CompoundTag nbt, String name, float maxHealth, float power) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.nbt = nbt;
        this.name = name;
        this.maxHealth = maxHealth;
        this.power = power;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Type", type);
        t.put("Nbt", nbt);
        t.putString("Name", name);
        t.putInt("Kills", kills);
        t.putInt("Rank", rank);
        t.putFloat("MaxHealth", maxHealth);
        t.putFloat("Power", power);
        t.putLong("RestUntil", restUntil);
        t.putBoolean("Deployed", deployed);
        if (entity != null) {
            t.putUUID("Entity", entity);
        }
        return t;
    }

    public static LegionRecord load(CompoundTag t) {
        LegionRecord r = new LegionRecord();
        r.id = t.getUUID("Id");
        r.type = t.getString("Type");
        r.nbt = t.getCompound("Nbt");
        r.name = t.getString("Name");
        r.kills = t.getInt("Kills");
        r.rank = t.getInt("Rank");
        r.maxHealth = t.getFloat("MaxHealth");
        r.power = t.getFloat("Power");
        r.restUntil = t.getLong("RestUntil");
        r.deployed = t.getBoolean("Deployed");
        r.entity = t.hasUUID("Entity") ? t.getUUID("Entity") : null;
        return r;
    }
}
