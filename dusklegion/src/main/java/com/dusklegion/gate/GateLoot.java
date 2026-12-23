package com.dusklegion.gate;

import com.dusklegion.registry.DLItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * What a gate leaves lying about: mana cores, draughts, Return Shards, and (when TaCZ Tycoon is there) its cash,
 * grenades, armour plates and parts, with a crate of ammunition from its own loot. Corridor caches are small; a hall's
 * spoils a little more; a treasure room's chests the most.
 */
public final class GateLoot {
    private GateLoot() {
    }

    /** Size 0: a corridor cache; 1: a cleared hall's spoils; 2: a treasure room chest; 3: a sanctuary barrel. */
    public static void fill(ServerLevel level, Container box, GateTier t, RandomSource r, int size) {
        List<ItemStack> out = new ArrayList<>();
        int tier = t.ordinal();
        Item core = DLItems.CORES[tier].get();
        switch (size) {
            case 3 -> {
                out.add(new ItemStack(DLItems.HUNTER_DRAUGHT.get(), 1 + r.nextInt(2)));
                out.add(new ItemStack(Items.COOKED_BEEF, 3 + r.nextInt(4)));
                if (r.nextFloat() < 0.5F) {
                    out.add(new ItemStack(DLItems.UMBRA_DRAUGHT.get()));
                }
                if (r.nextFloat() < 0.35F) {
                    out.add(new ItemStack(DLItems.RETURN_SHARD.get()));
                }
                ammo(level, r, out, 1);
            }
            case 2 -> {
                out.add(new ItemStack(core, 2 + r.nextInt(3)));
                out.add(new ItemStack(DLItems.HUNTER_DRAUGHT.get(), 1 + r.nextInt(2)));
                if (r.nextFloat() < 0.3F) {
                    out.add(new ItemStack(DLItems.RETURN_SHARD.get()));
                }
                if (tier >= 2 && r.nextFloat() < 0.15F) {
                    out.add(new ItemStack(DLItems.TOME_OF_UNMAKING.get()));
                }
                tycoon(r, out, "cash_bundle", 0.8F, 2 + tier * 2, 4 + tier * 3);
                tycoon(r, out, "cash_brick", tier >= 3 ? 0.4F : 0.1F, 1, 1 + tier / 2);
                tycoon(r, out, "frag_grenade", 0.35F, 1, 3);
                tycoon(r, out, "armour_plate", 0.3F + tier * 0.05F, 1, 2);
                tycoon(r, out, tier >= 3 ? "elite_receiver" : "military_receiver", 0.15F, 1, 1);
                tycoon(r, out, "legendary_core", tier == 4 ? 0.12F : 0.0F, 1, 1);
                out.add(new ItemStack(tier >= 3 ? Items.DIAMOND : Items.GOLD_INGOT, 2 + r.nextInt(4)));
                ammo(level, r, out, 2);
            }
            case 1 -> {
                out.add(new ItemStack(core, 1 + r.nextInt(2)));
                if (r.nextFloat() < 0.45F) {
                    out.add(new ItemStack(DLItems.HUNTER_DRAUGHT.get()));
                }
                tycoon(r, out, "cash_bundle", 0.55F, 1 + tier, 2 + tier * 2);
                tycoon(r, out, r.nextBoolean() ? "frag_grenade" : "flashbang", 0.25F, 1, 2);
                if (r.nextFloat() < 0.6F) {
                    ammo(level, r, out, 1);
                }
            }
            default -> {
                if (r.nextFloat() < 0.5F) {
                    out.add(new ItemStack(core));
                }
                if (r.nextFloat() < 0.35F) {
                    out.add(new ItemStack(DLItems.HUNTER_DRAUGHT.get()));
                }
                if (r.nextFloat() < 0.08F) {
                    out.add(new ItemStack(DLItems.RETURN_SHARD.get()));
                }
                tycoon(r, out, "cash_bundle", 0.35F, 1, 1 + tier);
                tycoon(r, out, "smoke_grenade", 0.15F, 1, 1);
                out.add(new ItemStack(r.nextBoolean() ? Items.BREAD : Items.COOKED_PORKCHOP, 1 + r.nextInt(3)));
                if (r.nextFloat() < 0.5F) {
                    ammo(level, r, out, 1);
                }
            }
        }
        // scattered about the slots
        int slots = box.getContainerSize();
        for (ItemStack st : out) {
            if (st.isEmpty()) {
                continue;
            }
            for (int tries = 0; tries < 12; tries++) {
                int i = r.nextInt(slots);
                if (box.getItem(i).isEmpty()) {
                    box.setItem(i, st);
                    break;
                }
            }
        }
    }

    /** A TaCZ Tycoon item, if Tycoon is there. */
    private static void tycoon(RandomSource r, List<ItemStack> out, String id, float chance, int min, int max) {
        if (chance <= 0.0F || r.nextFloat() >= chance) {
            return;
        }
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacztycoon", id));
        if (it != null && it != Items.AIR) {
            out.add(new ItemStack(it, min + r.nextInt(Math.max(1, max - min + 1))));
        }
    }

    /** A few stacks of ammunition from TaCZ Tycoon's own ammo crate (nothing, without it). */
    private static void ammo(ServerLevel level, RandomSource r, List<ItemStack> out, int rolls) {
        LootTable table = level.getServer().getLootData().getLootTable(new ResourceLocation("tacztycoon", "chests/ammo_crate"));
        if (table == LootTable.EMPTY) {
            return;
        }
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        List<ItemStack> got = new ArrayList<>();
        for (int i = 0; i < rolls; i++) {
            got.addAll(table.getRandomItems(params, r.nextLong()));
        }
        // a cache is not an ammo dump: two stacks at most
        for (int i = 0; i < Math.min(2, got.size()); i++) {
            out.add(got.get(i));
        }
    }
}
