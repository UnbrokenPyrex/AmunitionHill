package com.tacztycoon.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where each player's money came from, for the Tycoon Tablet's graphs: totals per in-game hour (last 24) and per
 * in-game day and source (last 14).
 */
public class IncomeLog extends SavedData {
    private static final String NAME = "tacztycoon_income";
    public static final int HOURS = 24;
    public static final int DAYS = 14;

    public enum Source { SALES, CRATES, ORDERS, BOUNTIES, MARKET, OTHER }

    private final Map<UUID, Ledger> ledgers = new HashMap<>();

    public static IncomeLog get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(IncomeLog::load, IncomeLog::new, NAME);
    }

    public static long hourNow(MinecraftServer server) {
        return server.overworld().getDayTime() / 1000L;
    }

    public static long dayNow(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public static void record(MinecraftServer server, UUID player, Source source, long cents) {
        if (cents <= 0) {
            return;
        }
        get(server).add(player, source, cents, hourNow(server), dayNow(server));
    }

    private void add(UUID player, Source source, long cents, long hour, long day) {
        Ledger l = ledgers.computeIfAbsent(player, k -> new Ledger());
        int h = (int) Math.floorMod(hour, (long) HOURS);
        if (l.hourIndex[h] != hour) {
            l.hourIndex[h] = hour;
            l.hours[h] = 0L;
        }
        l.hours[h] += cents;
        int d = (int) Math.floorMod(day, (long) DAYS);
        if (l.dayIndex[d] != day) {
            l.dayIndex[d] = day;
            java.util.Arrays.fill(l.days[d], 0L);
        }
        l.days[d][source.ordinal()] += cents;
        setDirty();
    }

    /** Income per hour, oldest first, ending with the current hour. */
    public long[] lastHours(UUID player, long hourNow) {
        long[] out = new long[HOURS];
        Ledger l = ledgers.get(player);
        if (l == null) {
            return out;
        }
        for (int i = 0; i < HOURS; i++) {
            long hour = hourNow - (HOURS - 1 - i);
            int h = (int) Math.floorMod(hour, (long) HOURS);
            out[i] = l.hourIndex[h] == hour ? l.hours[h] : 0L;
        }
        return out;
    }

    /** Income per source for a day ({@code dayNow - ago}). */
    public long[] day(UUID player, long day) {
        long[] out = new long[Source.values().length];
        Ledger l = ledgers.get(player);
        if (l == null) {
            return out;
        }
        int d = (int) Math.floorMod(day, (long) DAYS);
        if (l.dayIndex[d] == day) {
            System.arraycopy(l.days[d], 0, out, 0, out.length);
        }
        return out;
    }

    public static IncomeLog load(CompoundTag tag) {
        IncomeLog log = new IncomeLog();
        for (Tag t : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("Id")) {
                continue;
            }
            Ledger l = new Ledger();
            copy(c.getLongArray("Hours"), l.hours);
            copy(c.getLongArray("HourIndex"), l.hourIndex);
            copy(c.getLongArray("DayIndex"), l.dayIndex);
            long[] flat = c.getLongArray("Days");
            int n = Source.values().length;
            for (int d = 0; d < DAYS; d++) {
                for (int s = 0; s < n; s++) {
                    int i = d * n + s;
                    l.days[d][s] = i < flat.length ? flat[i] : 0L;
                }
            }
            log.ledgers.put(c.getUUID("Id"), l);
        }
        return log;
    }

    private static void copy(long[] from, long[] to) {
        System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        int n = Source.values().length;
        ledgers.forEach((id, l) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            c.put("Hours", new LongArrayTag(l.hours));
            c.put("HourIndex", new LongArrayTag(l.hourIndex));
            c.put("DayIndex", new LongArrayTag(l.dayIndex));
            long[] flat = new long[DAYS * n];
            for (int d = 0; d < DAYS; d++) {
                System.arraycopy(l.days[d], 0, flat, d * n, n);
            }
            c.put("Days", new LongArrayTag(flat));
            list.add(c);
        });
        tag.put("Players", list);
        return tag;
    }

    private static final class Ledger {
        final long[] hours = new long[HOURS];
        final long[] hourIndex = new long[HOURS];
        final long[][] days = new long[DAYS][Source.values().length];
        final long[] dayIndex = new long[DAYS];

        Ledger() {
            java.util.Arrays.fill(hourIndex, -1L);
            java.util.Arrays.fill(dayIndex, -1L);
        }
    }
}
