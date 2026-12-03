package com.tacztycoon.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.CraftingHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Drafting Table recipe: materials from the player's inventory -> a blueprint. Picked from a list, like a stonecutter.
 * <pre>{"type": "tacztycoon:drafting", "category": "military", "sort": 120,
 *  "inputs": [{"ingredient": {"item": "minecraft:paper"}, "count": 8}, ...],
 *  "result": {"item": "tacztycoon:blueprint", "nbt": "{Gun:\"tacz:m4a1\"}"}}</pre>
 */
public class DraftingRecipe implements Recipe<Container> {
    public static final int MAX_INPUTS = 5;
    private final ResourceLocation id;
    private final String category;
    private final int sort;
    private final List<MachineRecipe.Input> inputs;
    private final ItemStack result;

    public DraftingRecipe(ResourceLocation id, String category, int sort, List<MachineRecipe.Input> inputs, ItemStack result) {
        this.id = id;
        this.category = category;
        this.sort = sort;
        this.inputs = List.copyOf(inputs);
        this.result = result;
    }

    public String category() {
        return category;
    }

    public int sort() {
        return sort;
    }

    public List<MachineRecipe.Input> inputs() {
        return inputs;
    }

    public ItemStack result() {
        return result;
    }

    /** How many of an input the inventory holds. */
    public static int count(Inventory inv, Ingredient ing) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ing.test(s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** True if the inventory has every input (each inventory stack counts towards one input only). */
    public boolean canAfford(Inventory inv) {
        int[] left = new int[inv.getContainerSize()];
        for (int i = 0; i < left.length; i++) {
            left[i] = inv.getItem(i).getCount();
        }
        for (MachineRecipe.Input in : inputs) {
            int need = in.count();
            for (int i = 0; i < left.length && need > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (left[i] > 0 && !s.isEmpty() && in.ingredient().test(s)) {
                    int take = Math.min(need, left[i]);
                    left[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) {
                return false;
            }
        }
        return true;
    }

    /** Takes the inputs out of the inventory. Call {@link #canAfford} first. */
    public void consume(Inventory inv) {
        for (MachineRecipe.Input in : inputs) {
            if (!in.consume()) {
                continue;
            }
            int need = in.count();
            for (int i = 0; i < inv.getContainerSize() && need > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && in.ingredient().test(s)) {
                    int take = Math.min(need, s.getCount());
                    ItemStack remainder = s.hasCraftingRemainingItem() ? s.getCraftingRemainingItem().copyWithCount(take) : ItemStack.EMPTY;
                    s.shrink(take);
                    need -= take;
                    if (!remainder.isEmpty() && !inv.add(remainder)) {
                        inv.player.drop(remainder, false);
                    }
                }
            }
        }
        inv.setChanged();
    }

    @Override
    public boolean matches(Container container, Level level) {
        return false; // picked from a list, never matched against a grid
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (MachineRecipe.Input in : inputs) {
            list.add(in.ingredient());
        }
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true; // keeps it out of the vanilla recipe book
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.DRAFTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.DRAFTING_TYPE.get();
    }

    public static class Serializer implements RecipeSerializer<DraftingRecipe> {
        @Override
        public DraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            List<MachineRecipe.Input> inputs = new ArrayList<>();
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "inputs")) {
                JsonObject o = GsonHelper.convertToJsonObject(element, "input");
                inputs.add(new MachineRecipe.Input(CraftingHelper.getIngredient(o.get("ingredient"), false),
                        GsonHelper.getAsInt(o, "count", 1), GsonHelper.getAsBoolean(o, "consume", true)));
            }
            if (inputs.isEmpty() || inputs.size() > MAX_INPUTS) {
                throw new IllegalArgumentException("Drafting recipe " + id + " needs 1.." + MAX_INPUTS + " inputs");
            }
            ItemStack result = CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, "result"), true, true);
            return new DraftingRecipe(id, GsonHelper.getAsString(json, "category", "other"), GsonHelper.getAsInt(json, "sort", 0),
                    inputs, result);
        }

        @Override
        public DraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            String category = buf.readUtf();
            int sort = buf.readVarInt();
            int n = buf.readVarInt();
            List<MachineRecipe.Input> inputs = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                inputs.add(new MachineRecipe.Input(Ingredient.fromNetwork(buf), buf.readVarInt(), buf.readBoolean()));
            }
            return new DraftingRecipe(id, category, sort, inputs, buf.readItem());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, DraftingRecipe recipe) {
            buf.writeUtf(recipe.category);
            buf.writeVarInt(recipe.sort);
            buf.writeVarInt(recipe.inputs.size());
            for (MachineRecipe.Input in : recipe.inputs) {
                in.ingredient().toNetwork(buf);
                buf.writeVarInt(in.count());
                buf.writeBoolean(in.consume());
            }
            buf.writeItem(recipe.result);
        }
    }
}
