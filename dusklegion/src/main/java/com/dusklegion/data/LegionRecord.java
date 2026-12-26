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
    /** In the field but sunk into its caller's shadow (the Lurk stance): no entity in the world until a fight calls it up. */
    public boolean submerged;
    /** Its own name, given when it rose (the creature it was is {@link #name}). */
    public String given = "";
    /** What it carries for its caller (the pack gift): 27 slots. */
    public net.minecraft.nbt.ListTag pack = new net.minecraft.nbt.ListTag();
    /** Game time its active gift is ready again, and when its passive gift next brings something. */
    public long giftReady;
    public long trickleAt;
    /** Called out by hand (to ride, to trade): stays up in the Lurk stance until this game time. */
    public long heldUntil;
    /** Raised by Arise beyond the field limit: goes back to the legion after this game time (0 = a regular member of the field). */
    public long tempUntil;
    /** Ticks spent in the field (a tadpole grows up). */
    public long fieldTicks;
    /** Its calling (Calling ordinal), or -1 to keep the one its kind takes to. */
    public int calling = -1;
    /**
     * Gear its caller lent it, by equipment slot name: what it held or wore of its own before (an empty tag for nothing), put
     * back when the caller takes the gear back.
     */
    public CompoundTag own = new CompoundTag();

    /** The name to show: its own, else what it was. */
    public String label() {
        return given == null || given.isEmpty() ? name : given;
    }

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
        t.putBoolean("Submerged", submerged);
        t.putString("Given", given == null ? "" : given);
        if (!pack.isEmpty()) {
            t.put("Pack", pack);
        }
        t.putLong("GiftReady", giftReady);
        t.putLong("TrickleAt", trickleAt);
        t.putLong("TempUntil", tempUntil);
        t.putLong("FieldTicks", fieldTicks);
        t.putInt("Calling", calling);
        if (!own.isEmpty()) {
            t.put("Lent", own);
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
        r.submerged = t.getBoolean("Submerged");
        r.given = t.getString("Given");
        r.pack = t.getList("Pack", net.minecraft.nbt.Tag.TAG_COMPOUND);
        r.giftReady = t.getLong("GiftReady");
        r.trickleAt = t.getLong("TrickleAt");
        r.tempUntil = t.getLong("TempUntil");
        r.fieldTicks = t.getLong("FieldTicks");
        r.calling = t.contains("Calling") ? t.getInt("Calling") : -1;
        r.own = t.getCompound("Lent").copy();
        return r;
    }
}
