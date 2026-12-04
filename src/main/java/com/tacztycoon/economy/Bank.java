package com.tacztycoon.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** World-wide bank: one account per player UUID, stored with the overworld. Works for offline players too. */
public class Bank extends SavedData {
    private static final String NAME = "tacztycoon_bank";

    private final Map<UUID, Account> accounts = new HashMap<>();

    public static Bank get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Bank::load, Bank::new, NAME);
    }

    public boolean has(UUID id) {
        return accounts.containsKey(id);
    }

    public Account account(UUID id) {
        Account existing = accounts.get(id);
        if (existing != null) {
            return existing;
        }
        Account created = new Account();
        accounts.put(id, created);
        setDirty();
        return created;
    }

    /** @param earned true when the money was made by selling (counts toward ranks). */
    public void deposit(UUID id, long cents, boolean earned) {
        if (cents <= 0) {
            return;
        }
        Account a = account(id);
        a.balance = Money.safeAdd(a.balance, cents);
        if (earned) {
            a.lifetime = Money.safeAdd(a.lifetime, cents);
        }
        setDirty();
    }

    public boolean withdraw(UUID id, long cents) {
        Account a = account(id);
        if (cents < 0 || a.balance < cents) {
            return false;
        }
        a.balance -= cents;
        a.spent = Money.safeAdd(a.spent, cents);
        setDirty();
        return true;
    }

    public void set(UUID id, long balance, long lifetime) {
        Account a = account(id);
        a.balance = Math.max(0L, balance);
        a.lifetime = Math.max(0L, lifetime);
        setDirty();
    }

    /** Counts money towards the owner's rank without paying it to them (their company's share of a sale). */
    public void addLifetime(UUID id, long cents) {
        if (cents > 0) {
            Account a = account(id);
            a.lifetime = Money.safeAdd(a.lifetime, cents);
            setDirty();
        }
    }

    public int perk(UUID id, String perk) {
        Account a = accounts.get(id);
        return a == null ? 0 : a.perks.getOrDefault(perk, 0);
    }

    public void setPerk(UUID id, String perk, int level) {
        account(id).perks.put(perk, level);
        setDirty();
    }

    public void reset(UUID id) {
        accounts.remove(id);
        setDirty();
    }

    public Map<UUID, Account> all() {
        return Collections.unmodifiableMap(accounts);
    }

    public static Bank load(CompoundTag tag) {
        Bank bank = new Bank();
        ListTag list = tag.getList("Accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (!c.hasUUID("Id")) {
                continue;
            }
            Account a = new Account();
            a.balance = c.getLong("Balance");
            a.lifetime = c.getLong("Lifetime");
            a.spent = c.getLong("Spent");
            a.prestige = c.getInt("Prestige");
            a.ordersDone = c.getInt("OrdersDone");
            CompoundTag perks = c.getCompound("Perks");
            for (String k : perks.getAllKeys()) {
                a.perks.put(k, perks.getInt(k));
            }
            bank.accounts.put(c.getUUID("Id"), a);
        }
        return bank;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        accounts.forEach((id, a) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", id);
            c.putLong("Balance", a.balance);
            c.putLong("Lifetime", a.lifetime);
            c.putLong("Spent", a.spent);
            c.putInt("Prestige", a.prestige);
            c.putInt("OrdersDone", a.ordersDone);
            CompoundTag perks = new CompoundTag();
            a.perks.forEach(perks::putInt);
            c.put("Perks", perks);
            list.add(c);
        });
        tag.put("Accounts", list);
        return tag;
    }

    public static final class Account {
        public long balance;
        public long lifetime;
        public long spent;
        /** Times this player traded a top rank for a permanent sales bonus. */
        public int prestige;
        public int ordersDone;
        /** Business licenses: perk id -> level. */
        public final Map<String, Integer> perks = new HashMap<>();

        public int perk(String id) {
            return perks.getOrDefault(id, 0);
        }
    }
}
