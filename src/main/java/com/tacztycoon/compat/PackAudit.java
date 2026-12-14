package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.economy.PriceEntry;
import com.tacztycoon.economy.PriceRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.crafting.IShapedRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * /tycoon admin audit: logs how well the installed mods fit together, for modpack makers. Shared material tags (several
 * mods' copies of one material), crafting recipes that take the same ingredients but make different things, and how
 * many items of each mod can be sold.
 */
public final class PackAudit {
    private static final String[] MATERIAL_KINDS = {"ingots/", "nuggets/", "dusts/", "plates/", "gears/", "rods/",
            "raw_materials/", "ores/", "storage_blocks/", "gems/", "wires/", "sheets/"};
    private static final int MAX_LINES = 400;

    private PackAudit() {
    }

    public static int run(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        int shared = 0;
        List<String> sharedLines = new ArrayList<>();
        for (var pair : BuiltInRegistries.ITEM.getTags().toList()) {
            TagKey<Item> key = pair.getFirst();
            ResourceLocation loc = key.location();
            if (!loc.getNamespace().equals("forge") || Arrays.stream(MATERIAL_KINDS).noneMatch(loc.getPath()::startsWith)) {
                continue;
            }
            Set<String> mods = new TreeSet<>();
            List<String> ids = new ArrayList<>();
            for (Holder<Item> h : pair.getSecond()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(h.value());
                mods.add(id.getNamespace());
                ids.add(id.toString());
            }
            if (mods.size() > 1) {
                shared++;
                sharedLines.add(loc + " " + ids);
            }
        }
        sharedLines.sort(String::compareTo);
        sharedLines.stream().limit(MAX_LINES).forEach(l -> TaczTycoon.LOGGER.info("TaCZ Tycoon audit: shared {}", l));

        Map<String, List<CraftingRecipe>> byInputs = new HashMap<>();
        for (CraftingRecipe r : server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            String k = inputs(r);
            if (k != null) {
                byInputs.computeIfAbsent(k, x -> new ArrayList<>()).add(r);
            }
        }
        int conflicts = 0;
        List<String> conflictLines = new ArrayList<>();
        for (List<CraftingRecipe> list : byInputs.values()) {
            Map<String, String> outs = new TreeMap<>();
            for (CraftingRecipe r : list) {
                ItemStack out = r.getResultItem(server.registryAccess());
                outs.put(r.getId().toString(), BuiltInRegistries.ITEM.getKey(out.getItem()) + " x" + out.getCount());
            }
            if (new HashSet<>(outs.values()).size() > 1) {
                conflicts++;
                conflictLines.add(outs.toString());
            }
        }
        conflictLines.sort(String::compareTo);
        conflictLines.stream().limit(MAX_LINES).forEach(l -> TaczTycoon.LOGGER.info("TaCZ Tycoon audit: conflict {}", l));

        Map<String, int[]> perMod = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            perMod.computeIfAbsent(BuiltInRegistries.ITEM.getKey(item).getNamespace(), x -> new int[2])[0]++;
        }
        Set<Item> priced = new HashSet<>();
        for (PriceEntry e : PriceRegistry.INSTANCE.table().entries()) {
            priced.add(e.item());
        }
        for (Item item : priced) {
            perMod.computeIfAbsent(BuiltInRegistries.ITEM.getKey(item).getNamespace(), x -> new int[2])[1]++;
        }
        Map<String, String> sellable = new LinkedHashMap<>();
        perMod.forEach((mod, n) -> sellable.put(mod, n[1] + "/" + n[0]));
        TaczTycoon.LOGGER.info("TaCZ Tycoon audit: sellable items per mod {}", sellable);
        TaczTycoon.LOGGER.info("TaCZ Tycoon audit: {} shared material tags, {} crafting conflicts", shared, conflicts);
        int s = shared;
        int c = conflicts;
        source.sendSuccess(() -> Component.literal("Audit: " + s + " shared material tags, " + c
                + " crafting conflicts (details in the server log)"), false);
        return conflicts;
    }

    /** A key for what a crafting recipe takes (shape included for shaped recipes), or null if it cannot be read. */
    private static String inputs(CraftingRecipe r) {
        try {
            List<String> parts = new ArrayList<>();
            for (Ingredient ing : r.getIngredients()) {
                parts.add(key(ing));
            }
            if (parts.isEmpty() || parts.stream().allMatch("_"::equals)) {
                return null;
            }
            if (r instanceof IShapedRecipe<?> shaped) {
                return "S" + shaped.getRecipeWidth() + "x" + shaped.getRecipeHeight() + ":" + String.join(",", parts);
            }
            parts.removeIf("_"::equals);
            parts.sort(String::compareTo);
            return "L:" + String.join(",", parts);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String key(Ingredient ing) {
        if (ing.isEmpty()) {
            return "_";
        }
        TreeSet<String> ids = new TreeSet<>();
        for (ItemStack s : ing.getItems()) {
            ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }
        return String.join("|", ids);
    }
}
