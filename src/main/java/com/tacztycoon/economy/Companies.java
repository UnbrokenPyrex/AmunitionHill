package com.tacztycoon.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Companies: players who pool money. A company has an owner, members, a shared account and a payroll share: that many
 * percent of every member's sales goes straight into the company account (it still counts towards their own rank).
 */
public class Companies extends SavedData {
    private static final String NAME = "tacztycoon_companies";
    public static final int MAX_NAME = 24;

    private final Map<String, Company> companies = new HashMap<>();
    private final Map<UUID, String> memberOf = new HashMap<>();
    /** Companies whose account changed since members' screens were last updated. */
    private final Set<String> dirty = new HashSet<>();

    public static Companies get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Companies::load, Companies::new, NAME);
    }

    public static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        String n = name.trim();
        return !n.isEmpty() && n.length() <= MAX_NAME && n.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_' || c == '&' || c == '.');
    }

    @Nullable
    public Company of(UUID player) {
        String id = memberOf.get(player);
        return id == null ? null : companies.get(id);
    }

    @Nullable
    public Company byName(String name) {
        return companies.get(key(name));
    }

    public Collection<Company> all() {
        return Collections.unmodifiableCollection(companies.values());
    }

    public Company create(String name, UUID owner) {
        Company c = new Company();
        c.name = name.trim();
        c.owner = owner;
        c.members.add(owner);
        companies.put(key(name), c);
        memberOf.put(owner, key(name));
        setDirty();
        return c;
    }

    public void join(Company c, UUID player) {
        c.invites.remove(player);
        c.members.add(player);
        memberOf.put(player, key(c.name));
        setDirty();
    }

    /** Removes a member. Returns the company if it still exists afterwards. An owner leaving hands it to the next member. */
    @Nullable
    public Company leave(UUID player) {
        Company c = of(player);
        if (c == null) {
            return null;
        }
        c.members.remove(player);
        memberOf.remove(player);
        setDirty();
        if (c.members.isEmpty()) {
            companies.remove(key(c.name));
            return null;
        }
        if (c.owner.equals(player)) {
            c.owner = c.members.iterator().next();
        }
        return c;
    }

    public void disband(Company c) {
        for (UUID m : c.members) {
            memberOf.remove(m);
        }
        companies.remove(key(c.name));
        setDirty();
    }

    public void changed(Company c) {
        dirty.add(key(c.name));
        setDirty();
    }

    /** Companies changed since the last call (their members' HUDs need an update). */
    public Set<Company> takeDirty() {
        if (dirty.isEmpty()) {
            return Set.of();
        }
        Set<Company> out = new HashSet<>();
        for (String id : dirty) {
            Company c = companies.get(id);
            if (c != null) {
                out.add(c);
            }
        }
        dirty.clear();
        return out;
    }

    public static Companies load(CompoundTag tag) {
        Companies data = new Companies();
        ListTag list = tag.getList("Companies", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Company c = new Company();
            c.name = t.getString("Name");
            if (c.name.isEmpty() || !t.hasUUID("Owner")) {
                continue;
            }
            c.owner = t.getUUID("Owner");
            c.balance = t.getLong("Balance");
            c.share = t.getInt("Share");
            c.earned = t.getLong("Earned");
            for (Tag m : t.getList("Members", Tag.TAG_INT_ARRAY)) {
                c.members.add(NbtUtils.loadUUID(m));
            }
            for (Tag m : t.getList("Invites", Tag.TAG_INT_ARRAY)) {
                c.invites.add(NbtUtils.loadUUID(m));
            }
            c.members.add(c.owner);
            data.companies.put(key(c.name), c);
            for (UUID m : c.members) {
                data.memberOf.put(m, key(c.name));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Company c : companies.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("Name", c.name);
            t.putUUID("Owner", c.owner);
            t.putLong("Balance", c.balance);
            t.putInt("Share", c.share);
            t.putLong("Earned", c.earned);
            ListTag members = new ListTag();
            c.members.forEach(m -> members.add(NbtUtils.createUUID(m)));
            t.put("Members", members);
            ListTag invites = new ListTag();
            c.invites.forEach(m -> invites.add(NbtUtils.createUUID(m)));
            t.put("Invites", invites);
            list.add(t);
        }
        tag.put("Companies", list);
        return tag;
    }

    public static final class Company {
        public String name = "";
        public UUID owner;
        public final Set<UUID> members = new LinkedHashSet<>();
        public final Set<UUID> invites = new HashSet<>();
        public long balance;
        /** Percent of each member's sales paid into the company. */
        public int share;
        /** Everything the payroll share has brought in. */
        public long earned;
    }
}
