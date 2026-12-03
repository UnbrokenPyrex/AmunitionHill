package com.tacztycoon.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacztycoon.machine.MachineType;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.CraftingHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A recipe for one of the Tycoon machines.
 * <pre>{ "type": "tacztycoon:machining", "machine": "arms_foundry",
 *   "inputs": [ { "ingredient": {...}, "count": 2, "consume": true } ],
 *   "result": { "item": "...", "count": 1, "nbt": "..." }, "time": 100, "energy_per_tick": 40 }</pre>
 * Matching is shapeless: identical items spread over several slots are pooled, every input must be met by a
 * different item and every non-empty input slot must be used by the recipe.
 */
public class MachineRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final MachineType machine;
    private final List<Input> inputs;
    private final ItemStack result;
    private final int time;
    private final int energyPerTick;

    public MachineRecipe(ResourceLocation id, MachineType machine, List<Input> inputs, ItemStack result, int time, int energyPerTick) {
        this.id = id;
        this.machine = machine;
        this.inputs = List.copyOf(inputs);
        this.result = result;
        this.time = Math.max(1, time);
        this.energyPerTick = Math.max(0, energyPerTick);
    }

    public record Input(Ingredient ingredient, int count, boolean consume) {
    }

    /** A pool of identical stacks found in the machine's input slots. */
    public static final class Group {
        public final ItemStack proto;
        public int total;
        public final List<Integer> slots = new ArrayList<>();

        Group(ItemStack proto) {
            this.proto = proto;
        }
    }

    public MachineType machine() {
        return machine;
    }

    public List<Input> inputs() {
        return inputs;
    }

    public ItemStack result() {
        return result;
    }

    public int time() {
        return time;
    }

    public int energyPerTick() {
        return energyPerTick;
    }

    public static List<Group> group(List<ItemStack> stacks) {
        List<Group> groups = new ArrayList<>();
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStack s = stacks.get(slot);
            if (s.isEmpty()) {
                continue;
            }
            Group target = null;
            for (Group g : groups) {
                if (ItemStack.isSameItemSameTags(g.proto, s)) {
                    target = g;
                    break;
                }
            }
            if (target == null) {
                target = new Group(s);
                groups.add(target);
            }
            target.total += s.getCount();
            target.slots.add(slot);
        }
        return groups;
    }

    /** @return for each input, the group that satisfies it; or null if this recipe does not fit the slots. */
    @Nullable
    public Group[] assign(List<ItemStack> stacks) {
        List<Group> groups = group(stacks);
        if (groups.size() != inputs.size()) {
            return null;
        }
        Group[] out = new Group[inputs.size()];
        boolean[] used = new boolean[groups.size()];
        return solve(0, groups, used, out) ? out : null;
    }

    private boolean solve(int i, List<Group> groups, boolean[] used, Group[] out) {
        if (i == inputs.size()) {
            return true;
        }
        Input in = inputs.get(i);
        for (int g = 0; g < groups.size(); g++) {
            if (used[g]) {
                continue;
            }
            Group group = groups.get(g);
            if (group.total >= in.count() && in.ingredient().test(group.proto)) {
                used[g] = true;
                out[i] = group;
                if (solve(i + 1, groups, used, out)) {
                    return true;
                }
                used[g] = false;
            }
        }
        return false;
    }

    public boolean matches(List<ItemStack> stacks) {
        return assign(stacks) != null;
    }

    @Override
    public boolean matches(Container container, Level level) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < Math.min(container.getContainerSize(), machine.inputs()); i++) {
            stacks.add(container.getItem(i));
        }
        return matches(stacks);
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MACHINE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.MACHINE_TYPE.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<MachineRecipe> {
        @Override
        public MachineRecipe fromJson(ResourceLocation id, JsonObject json) {
            MachineType machine = MachineType.byId(GsonHelper.getAsString(json, "machine"));
            if (machine == null) {
                throw new IllegalArgumentException("Unknown machine in " + id + ": " + GsonHelper.getAsString(json, "machine"));
            }
            List<Input> inputs = new ArrayList<>();
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "inputs")) {
                JsonObject o = GsonHelper.convertToJsonObject(element, "input");
                Ingredient ingredient = CraftingHelper.getIngredient(o.get("ingredient"), false);
                inputs.add(new Input(ingredient, GsonHelper.getAsInt(o, "count", 1), GsonHelper.getAsBoolean(o, "consume", true)));
            }
            if (inputs.isEmpty() || inputs.size() > machine.inputs()) {
                throw new IllegalArgumentException("Recipe " + id + " needs 1.." + machine.inputs() + " inputs");
            }
            ItemStack result = CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, "result"), true, true);
            int time = GsonHelper.getAsInt(json, "time", 100);
            int energy = GsonHelper.getAsInt(json, "energy_per_tick", machine.defaultEnergyPerTick());
            return new MachineRecipe(id, machine, inputs, result, time, energy);
        }

        @Override
        public MachineRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            MachineType machine = buf.readEnum(MachineType.class);
            int n = buf.readVarInt();
            List<Input> inputs = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                inputs.add(new Input(Ingredient.fromNetwork(buf), buf.readVarInt(), buf.readBoolean()));
            }
            ItemStack result = buf.readItem();
            return new MachineRecipe(id, machine, inputs, result, buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, MachineRecipe recipe) {
            buf.writeEnum(recipe.machine);
            buf.writeVarInt(recipe.inputs.size());
            for (Input in : recipe.inputs) {
                in.ingredient().toNetwork(buf);
                buf.writeVarInt(in.count());
                buf.writeBoolean(in.consume());
            }
            buf.writeItem(recipe.result);
            buf.writeVarInt(recipe.time);
            buf.writeVarInt(recipe.energyPerTick);
        }
    }
}
