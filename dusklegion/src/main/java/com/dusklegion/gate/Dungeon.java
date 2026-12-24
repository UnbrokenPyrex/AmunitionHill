package com.dusklegion.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One gate and the dungeon behind it: where it stands, how long it stays open, its rooms and how far they are cleared. */
public class Dungeon {
    public int id;
    public GateTier tier = GateTier.PALE;
    /** Which of its rank's five kinds of gate this is: how it is built, what lives there, who rules it. */
    public GateType type = GateType.PALE_CRYPT;
    public long seed;
    /** Where the gate stands in the world, and in which dimension. */
    public BlockPos gatePos = BlockPos.ZERO;
    public String gateDim = "minecraft:overworld";
    public float gateYaw;
    @Nullable
    public UUID gateEntity;
    /** Game time it closes (quietly: nothing ever comes out of a gate). */
    public long openUntil;
    public boolean built;
    public boolean cleared;
    public boolean closed;
    /** In the dungeon dimension. */
    public BlockPos origin = BlockPos.ZERO;
    public BlockPos entry = BlockPos.ZERO;
    public float entryYaw;
    public final List<Room> rooms = new ArrayList<>();

    /** The halls on the way through (not the start, the master's hall or a side room). */
    public int halls() {
        int n = 0;
        for (Room r : rooms) {
            n += !r.start && !r.master && !r.side ? 1 : 0;
        }
        return n;
    }

    /** The index of the master's hall. */
    public int masterIndex() {
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).master) {
                return i;
            }
        }
        return rooms.size() - 1;
    }
    @Nullable
    public UUID boss;
    /** Game time the last player left (rooms half-fought reset after a while). */
    public long emptySince = -1L;
    public boolean announcedEntry;
    /** {@link Omen} bits. */
    public int omens;

    public static class Room {
        public static final int NORMAL = 0, SHRINE = 1, VAULT = 2, LIEUTENANT = 3, WATCHERS = 4, RUNES = 5,
                SANCTUARY = 6, TREASURE = 7, GAUNTLET = 8, HOLD = 9, BALCONY = 10, SEALS = 11, PYRE = 12, MIRROR = 13, LIGHTLESS = 14;
        /** A room off the main way (a treasure room, a sanctuary): not one of the halls you must go through. */
        public boolean side;
        /** The gate's dead still to come up in later waves, and how many come up at a time. */
        public int pending, waveSize;
        /** A timed hall's end (the gauntlet, holding the line), or when the seals' order was last shown. */
        public long timer;
        /** The seals' order, and how far along it the players are. */
        public int[] order = new int[0];
        public int step;
        /** Its spoils have been left (a hall gives them once). */
        public boolean spoiled;
        public int minX, minZ, maxX, maxZ, floorY, height;
        public boolean start, master;
        /** A hall's kind: an ordinary fight, a quiet shrine, a fight with a vault behind it, a lieutenant's hall. */
        public int kind;
        /** A shrine's altar, and who has knelt at it. */
        @Nullable
        public BlockPos altar;
        public final List<UUID> blessed = new ArrayList<>();
        @Nullable
        public UUID lieutenant;
        /** Door openings: filled with bars while the room's fight is on. */
        public final List<BlockPos> seals = new ArrayList<>();
        /** 0 untouched, 1 fighting (sealed), 2 cleared. */
        public int state;
        public final List<UUID> mobs = new ArrayList<>();

        /** The room's floor space (where a player counts as inside). */
        public AABB inside() {
            return new AABB(minX + 0.3D, floorY - 0.5D, minZ + 0.3D, maxX + 0.7D, floorY + height, maxZ + 0.7D);
        }

        public BlockPos centre() {
            return new BlockPos((minX + maxX) / 2, floorY + 1, (minZ + maxZ) / 2);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("Box", new int[]{minX, minZ, maxX, maxZ, floorY, height});
            t.putBoolean("Start", start);
            t.putBoolean("Master", master);
            t.putInt("State", state);
            t.putInt("Kind", kind);
            t.putBoolean("Side", side);
            t.putInt("Pending", pending);
            t.putInt("WaveSize", waveSize);
            t.putLong("Timer", timer);
            t.putIntArray("Order", order);
            t.putInt("Step", step);
            t.putBoolean("Spoiled", spoiled);
            if (altar != null) {
                t.putLong("Altar", altar.asLong());
            }
            if (lieutenant != null) {
                t.putUUID("Lieutenant", lieutenant);
            }
            ListTag bl = new ListTag();
            for (UUID u : blessed) {
                CompoundTag c = new CompoundTag();
                c.putUUID("U", u);
                bl.add(c);
            }
            t.put("Blessed", bl);
            long[] s = new long[seals.size()];
            for (int i = 0; i < s.length; i++) {
                s[i] = seals.get(i).asLong();
            }
            t.put("Seals", new LongArrayTag(s));
            ListTag m = new ListTag();
            for (UUID u : mobs) {
                CompoundTag c = new CompoundTag();
                c.putUUID("U", u);
                m.add(c);
            }
            t.put("Mobs", m);
            return t;
        }

        static Room load(CompoundTag t) {
            Room r = new Room();
            int[] b = t.getIntArray("Box");
            if (b.length == 6) {
                r.minX = b[0];
                r.minZ = b[1];
                r.maxX = b[2];
                r.maxZ = b[3];
                r.floorY = b[4];
                r.height = b[5];
            }
            r.start = t.getBoolean("Start");
            r.master = t.getBoolean("Master");
            r.state = t.getInt("State");
            r.kind = t.getInt("Kind");
            r.side = t.getBoolean("Side");
            r.pending = t.getInt("Pending");
            r.waveSize = t.getInt("WaveSize");
            r.timer = t.getLong("Timer");
            r.order = t.getIntArray("Order");
            r.step = t.getInt("Step");
            r.spoiled = t.getBoolean("Spoiled");
            r.altar = t.contains("Altar") ? BlockPos.of(t.getLong("Altar")) : null;
            r.lieutenant = t.hasUUID("Lieutenant") ? t.getUUID("Lieutenant") : null;
            for (Tag e : t.getList("Blessed", Tag.TAG_COMPOUND)) {
                r.blessed.add(((CompoundTag) e).getUUID("U"));
            }
            for (long l : t.getLongArray("Seals")) {
                r.seals.add(BlockPos.of(l));
            }
            for (Tag e : t.getList("Mobs", Tag.TAG_COMPOUND)) {
                r.mobs.add(((CompoundTag) e).getUUID("U"));
            }
            return r;
        }
    }

    /** The whole dungeon's footprint (with some room round it). */
    public AABB bounds() {
        if (rooms.isEmpty()) {
            return new AABB(origin).inflate(64.0D);
        }
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (Room r : rooms) {
            x0 = Math.min(x0, r.minX);
            z0 = Math.min(z0, r.minZ);
            x1 = Math.max(x1, r.maxX);
            z1 = Math.max(z1, r.maxZ);
        }
        return new AABB(x0 - 16, origin.getY() - 16, z0 - 16, x1 + 16, origin.getY() + 48, z1 + 16);
    }

    @Nullable
    public Room master() {
        for (Room r : rooms) {
            if (r.master) {
                return r;
            }
        }
        return null;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Id", id);
        t.putInt("Tier", tier.ordinal());
        t.putString("Type", type.id);
        t.putInt("Omens", omens);
        t.putLong("Seed", seed);
        t.putLong("GatePos", gatePos.asLong());
        t.putString("GateDim", gateDim);
        t.putFloat("GateYaw", gateYaw);
        if (gateEntity != null) {
            t.putUUID("GateEntity", gateEntity);
        }
        t.putLong("OpenUntil", openUntil);
        t.putBoolean("Built", built);
        t.putBoolean("Cleared", cleared);
        t.putBoolean("Closed", closed);
        t.putLong("Origin", origin.asLong());
        t.putLong("Entry", entry.asLong());
        t.putFloat("EntryYaw", entryYaw);
        ListTag rl = new ListTag();
        for (Room r : rooms) {
            rl.add(r.save());
        }
        t.put("Rooms", rl);
        if (boss != null) {
            t.putUUID("Boss", boss);
        }
        t.putBoolean("Announced", announcedEntry);
        return t;
    }

    public static Dungeon load(CompoundTag t) {
        Dungeon d = new Dungeon();
        d.id = t.getInt("Id");
        d.tier = GateTier.byIndex(t.getInt("Tier"));
        GateType gt = GateType.byId(t.getString("Type"));
        d.type = gt != null && gt.tier == d.tier ? gt : GateType.original(d.tier);
        d.omens = t.getInt("Omens");
        d.seed = t.getLong("Seed");
        d.gatePos = BlockPos.of(t.getLong("GatePos"));
        d.gateDim = t.getString("GateDim");
        d.gateYaw = t.getFloat("GateYaw");
        d.gateEntity = t.hasUUID("GateEntity") ? t.getUUID("GateEntity") : null;
        d.openUntil = t.getLong("OpenUntil");
        d.built = t.getBoolean("Built");
        d.cleared = t.getBoolean("Cleared");
        d.closed = t.getBoolean("Closed");
        d.origin = BlockPos.of(t.getLong("Origin"));
        d.entry = BlockPos.of(t.getLong("Entry"));
        d.entryYaw = t.getFloat("EntryYaw");
        for (Tag e : t.getList("Rooms", Tag.TAG_COMPOUND)) {
            d.rooms.add(Room.load((CompoundTag) e));
        }
        d.boss = t.hasUUID("Boss") ? t.getUUID("Boss") : null;
        d.announcedEntry = t.getBoolean("Announced");
        return d;
    }
}
