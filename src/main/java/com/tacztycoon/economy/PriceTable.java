package com.tacztycoon.economy;

import com.tacztycoon.client.ClientData;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.gunmod.GunParts;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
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
        long base = baseCents(stack);
        double demand = base > 0 ? MarketDemand.multiplier(stack) : 1.0D;
        return demand == 1.0D ? base : Math.round(base * demand);
    }

    /** The price before the day's market demand. */
    public long baseCents(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        long listed = listedCents(stack);
        if (GunParts.hasParts(stack)) {
            long parts = partsCents(stack);
            if (parts > 0) {
                // a factory gun is worth its parts plus assembly, with a little extra for the model
                return Math.round(parts * ASSEMBLY_MARKUP) + 3000L + Math.round(listed * MODEL_SHARE);
            }
        }
        return listed;
    }

    private static final double ASSEMBLY_MARKUP = 1.5;
    private static final double MODEL_SHARE = 0.08;
    /** Value of a Tinkers / Chlorophyte part for gun pricing: the tier part of the same grade, plus a premium. */
    private static final double METAL_PART_PREMIUM = 1.3;

    private long listedCents(ItemStack stack) {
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

    /** Sum of the sell values of the parts a gun was built from. */
    public long partsCents(ItemStack gun) {
        long total = 0;
        for (String slot : GunParts.SLOTS) {
            ItemStack part = GunParts.partStack(gun, slot);
            if (part.isEmpty()) {
                continue;
            }
            long each = listedCents(part);
            if (each <= 0) {
                String name = GunParts.QUALITY[Math.max(0, Math.min(3, GunParts.grade(part) - 1))];
                String suffix = "trigger".equals(slot) ? "trigger_group" : slot;
                Item tierPart = ForgeRegistries.ITEMS.getValue(new ResourceLocation(TaczTycoon.MODID, name + "_" + suffix));
                if (tierPart != null) {
                    each = Math.round(listedCents(new ItemStack(tierPart)) * METAL_PART_PREMIUM);
                }
            }
            total += each * part.getCount();
        }
        return total;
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
