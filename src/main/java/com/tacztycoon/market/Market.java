package com.tacztycoon.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** The player market: items players put up for sale at their own price. Sellers are paid even when offline. */
public class Market extends SavedData {
    private static final String NAME = "tacztycoon_market";

    private final List<Listing> listings = new ArrayList<>();
    private long nextId = 1;

    public static Market get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Market::load, Market::new, NAME);
    }

    /** Newest first. */
    public List<Listing> listings() {
        return Collections.unmodifiableList(listings);
    }

    public int countBy(UUID seller) {
        int n = 0;
        for (Listing l : listings) {
            if (l.seller.equals(seller)) {
                n++;
            }
        }
        return n;
    }

    public Listing add(UUID seller, String sellerName, ItemStack stack, long price) {
        Listing l = new Listing(nextId++, seller, sellerName, stack.copy(), price, System.currentTimeMillis());
        listings.add(0, l);
        setDirty();
        return l;
    }

    @Nullable
    public Listing byId(long id) {
        for (Listing l : listings) {
            if (l.id == id) {
                return l;
            }
        }
        return null;
    }

    public boolean remove(Listing l) {
        boolean removed = listings.remove(l);
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public static Market load(CompoundTag tag) {
        Market m = new Market();
        m.nextId = Math.max(1L, tag.getLong("NextId"));
        for (Tag t : tag.getList("Listings", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ItemStack stack = ItemStack.of(c.getCompound("Item"));
            if (stack.isEmpty() || !c.hasUUID("Seller")) {
                continue;
            }
            m.listings.add(new Listing(c.getLong("Id"), c.getUUID("Seller"), c.getString("SellerName"), stack, c.getLong("Price"), c.getLong("Time")));
        }
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("NextId", nextId);
        ListTag list = new ListTag();
        for (Listing l : listings) {
            CompoundTag c = new CompoundTag();
            c.putLong("Id", l.id);
            c.putUUID("Seller", l.seller);
            c.putString("SellerName", l.sellerName);
            c.put("Item", l.stack.save(new CompoundTag()));
            c.putLong("Price", l.price);
            c.putLong("Time", l.time);
            list.add(c);
        }
        tag.put("Listings", list);
        return tag;
    }

    public record Listing(long id, UUID seller, String sellerName, ItemStack stack, long price, long time) {
    }
}
