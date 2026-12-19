package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.ShopRegistry;
import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tycoon mode: guns, ammo and attachments come from the factory, not the TaCZ Gun Smith Table.
 * <p>
 * After every data load (server start and /reload) this:
 * <ol>
 *     <li>removes the Gun Smith Table recipes for everything Tycoon can already make,</li>
 *     <li>turns any other table recipe (from extra gun packs) into an Arms Fabricator recipe, so nothing
 *     becomes unobtainable, and keeps the few that cannot be converted,</li>
 *     <li>drops Tycoon recipes whose gun / ammo / attachment is not in the installed TaCZ version,</li>
 *     <li>logs a coverage report: every gun, ammo and attachment TaCZ knows about, and whether it can be made,</li>
 *     <li>leaves out any recipe (from any mod) that joining players could not read ({@link RecipeSyncGuard}).</li>
 * </ol>
 * It runs on {@link TagsUpdatedEvent} at the lowest priority, after TaCZ has built its indexes and
 * before the recipe list is sent to players.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class RecipePruner {
    private static final ResourceLocation TABLE_TYPE = new ResourceLocation("tacz", "gun_smith_table_crafting");
    private static final int CONVERTED_TIME = 200;
    private static final int CONVERTED_ENERGY = 60;

    @Nullable
    private static RecipeManager pending;
    private static volatile int leftoverTableRecipes;
    private static volatile String lastReport = "not run yet";
    private static volatile boolean everythingCraftable;

    private RecipePruner() {
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        pending = event.getServerResources().getRecipeManager();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD || pending == null) {
            return;
        }
        RecipeManager manager = pending;
        pending = null;
        try {
            prune(manager, event.getRegistryAccess());
        } catch (RuntimeException e) {
            TaczTycoon.LOGGER.error("TaCZ Tycoon recipe pruning failed", e);
        }
        // last: every recipe left must be readable by joining players, or they get "Connection Lost"
        try {
            RecipeSyncGuard.check(manager);
        } catch (RuntimeException e) {
            TaczTycoon.LOGGER.error("TaCZ Tycoon recipe sync check failed", e);
        }
    }

    /** True if some Gun Smith Table recipes could not be converted, so the table must stay usable. */
    public static boolean hasLeftoverTableRecipes() {
        return leftoverTableRecipes > 0;
    }

    public static String lastReport() {
        return lastReport;
    }

    public static boolean everythingCraftable() {
        return everythingCraftable;
    }

    private static boolean isTable(Recipe<?> recipe) {
        ResourceLocation type = ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
        return TABLE_TYPE.equals(type);
    }

    private static ItemStack result(Recipe<?> recipe, RegistryAccess access) {
        try {
            ItemStack out = recipe.getResultItem(access);
            if ((out == null || out.isEmpty()) && isTable(recipe)) {
                // TaCZ fills table results lazily; make sure it is done
                recipe.getClass().getMethod("init").invoke(recipe);
                out = recipe.getResultItem(access);
            }
            return out == null ? ItemStack.EMPTY : out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static List<Ingredient> ingredients(Recipe<?> recipe) {
        if (recipe instanceof MachineRecipe mr) {
            List<Ingredient> list = new ArrayList<>();
            for (MachineRecipe.Input in : mr.inputs()) {
                list.add(in.ingredient());
            }
            return list;
        }
        try {
            return new ArrayList<>(recipe.getIngredients());
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    /** An ingredient whose every option is a missing TaCZ gun / blueprint makes the recipe impossible. */
    private static boolean impossible(Recipe<?> recipe) {
        for (Ingredient ing : ingredients(recipe)) {
            ItemStack[] items;
            try {
                items = ing.getItems();
            } catch (RuntimeException e) {
                continue;
            }
            if (items.length == 0) {
                continue;
            }
            boolean allMissing = true;
            for (ItemStack s : items) {
                if (TaczCompat.missing(s) == null) {
                    allMissing = false;
                    break;
                }
            }
            if (allMissing) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static MachineRecipe convert(Recipe<?> table, ItemStack out) {
        try {
            Method getInputs = table.getClass().getMethod("getInputs");
            List<?> inputs = (List<?>) getInputs.invoke(table);
            if (inputs == null || inputs.isEmpty() || inputs.size() > MachineType.ARMS_FABRICATOR.inputs()) {
                return null;
            }
            List<MachineRecipe.Input> converted = new ArrayList<>();
            for (Object in : inputs) {
                Ingredient ing = (Ingredient) in.getClass().getMethod("getIngredient").invoke(in);
                int count = (Integer) in.getClass().getMethod("getCount").invoke(in);
                if (ing == null || ing.isEmpty() || count < 1 || count > 64) {
                    return null;
                }
                converted.add(new MachineRecipe.Input(ing, count, true));
            }
            ResourceLocation src = table.getId();
            ResourceLocation id = new ResourceLocation(TaczTycoon.MODID, "converted/" + src.getNamespace() + "/" + src.getPath());
            return new MachineRecipe(id, MachineType.ARMS_FABRICATOR, converted, out.copy(), CONVERTED_TIME, CONVERTED_ENERGY);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static void prune(RecipeManager manager, RegistryAccess access) {
        boolean removeTable = TycoonConfig.COMMON.removeGunSmithTableRecipes.get();
        boolean convertTable = TycoonConfig.COMMON.convertOtherTableRecipes.get();
        boolean indexReady = TaczCompat.available() && !TaczCompat.gunIds().isEmpty();

        List<Recipe<?>> kept = new ArrayList<>();
        List<Recipe<?>> tables = new ArrayList<>();
        Set<String> covered = new HashSet<>();
        TreeSet<String> prunedIds = new TreeSet<>();
        int pruned = 0;

        for (Recipe<?> recipe : manager.getRecipes()) {
            if (isTable(recipe)) {
                tables.add(recipe);
                continue;
            }
            boolean ours = TaczTycoon.MODID.equals(recipe.getId().getNamespace());
            ItemStack out = result(recipe, access);
            if (ours && indexReady) {
                String miss = TaczCompat.missing(out);
                if (miss != null || impossible(recipe)) {
                    pruned++;
                    if (miss != null) {
                        prunedIds.add(miss);
                    }
                    continue;
                }
            }
            kept.add(recipe);
            if (!out.isEmpty()) {
                covered.add(TaczCompat.contentKey(out));
            }
        }

        int removed = 0;
        int converted = 0;
        int leftovers = 0;
        for (Recipe<?> table : tables) {
            ItemStack out = result(table, access);
            if (!removeTable) {
                kept.add(table);
                if (!out.isEmpty()) {
                    covered.add(TaczCompat.contentKey(out));
                }
                continue;
            }
            String key = out.isEmpty() ? null : TaczCompat.contentKey(out);
            if (key == null || covered.contains(key) || (indexReady && TaczCompat.missing(out) != null)) {
                removed++;
                continue;
            }
            MachineRecipe mr = convertTable ? convert(table, out) : null;
            if (mr != null) {
                kept.add(mr);
                converted++;
            } else {
                kept.add(table);
                leftovers++;
            }
            covered.add(key);
        }

        manager.replaceRecipes(kept);
        leftoverTableRecipes = leftovers;
        MachineBlockEntity.clearCaches();
        ShopRegistry.INSTANCE.invalidateAvailability();

        long drafts = kept.stream().filter(r -> r instanceof com.tacztycoon.recipe.DraftingRecipe).count();
        TaczTycoon.LOGGER.info("TaCZ Tycoon drafting: {} blueprints can be drawn at the Drafting Table", drafts);
        TaczTycoon.LOGGER.info("TaCZ Tycoon recipes: removed {} Gun Smith Table recipes, converted {} to the Arms Fabricator, "
                + "kept {} that could not be converted; skipped {} Tycoon recipes for content this TaCZ version does not have {}",
                removed, converted, leftovers, pruned, prunedIds.isEmpty() ? "" : prunedIds);
        if (indexReady) {
            report(covered);
        }
    }

    private static void report(Set<String> covered) {
        TreeSet<String> missing = new TreeSet<>();
        int[] totals = new int[3];
        int[] ok = new int[3];
        String[] kinds = {TaczCompat.GUN, TaczCompat.AMMO, TaczCompat.ATTACHMENT};
        List<Set<ResourceLocation>> all = List.of(TaczCompat.gunIds(), TaczCompat.ammoIds(), TaczCompat.attachmentIds());
        for (int k = 0; k < 3; k++) {
            for (ResourceLocation id : all.get(k)) {
                totals[k]++;
                if (covered.contains(kinds[k] + ":" + id)) {
                    ok[k]++;
                } else {
                    missing.add(kinds[k] + ":" + id);
                }
            }
        }
        everythingCraftable = missing.isEmpty();
        String summary = String.format("guns %d/%d, ammo %d/%d, attachments %d/%d craftable",
                ok[0], totals[0], ok[1], totals[1], ok[2], totals[2]);
        if (missing.isEmpty()) {
            lastReport = summary;
            TaczTycoon.LOGGER.info("TaCZ Tycoon coverage: {} - everything is craftable", summary);
        } else {
            lastReport = summary + "; missing " + missing;
            TaczTycoon.LOGGER.warn("TaCZ Tycoon coverage: {}; no recipe for {}", summary, missing);
        }
    }
}
