package com.tacztycoon.economy;

import com.tacztycoon.client.ClientData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable lookup of sell prices. The server keeps one (from datapacks); clients get a synced copy. */
public final class PriceTable {
    public static final PriceTable EMPTY = new PriceTable(List.of());

    private final List<PriceEntry> entries;
    private final Map<Item, List<PriceEntry>> byItem;

    public PriceTable(List<PriceEntry> entries) {
        this.entries = List.copyOf(entries);
        Map<Item, List<PriceEntry>> map = new HashMap<>();
        for (PriceEntry e : this.entries) {
            map.computeIfAbsent(e.item(), k -> new ArrayList<>()).add(e);
        }
        // most specific NBT pattern wins
        map.values().forEach(list -> list.sort(Comparator.comparingInt(PriceEntry::specificity).reversed()));
        this.byItem = map;
    }

    public List<PriceEntry> entries() {
        return entries;
    }

    public long unitCents(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        List<PriceEntry> list = byItem.get(stack.getItem());
        if (list == null) {
            return 0L;
        }
        for (PriceEntry e : list) {
            if (e.matches(stack)) {
                return e.cents();
            }
        }
        return 0L;
    }

    public long stackCents(ItemStack stack) {
        return unitCents(stack) * stack.getCount();
    }

    public boolean isSellable(ItemStack stack) {
        return unitCents(stack) > 0L;
    }

    public static PriceTable server() {
        return PriceRegistry.INSTANCE.table();
    }

    public static PriceTable client() {
        return ClientData.prices();
    }

    public static PriceTable forSide(boolean clientSide) {
        return clientSide ? client() : server();
    }
}
