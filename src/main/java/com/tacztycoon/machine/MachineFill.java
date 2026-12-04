package com.tacztycoon.machine;

import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills a machine's input slots with a recipe's ingredients from the player's inventory (JEI's "+" button). The plan
 * runs on both sides: the client uses it to show what is missing, the server to move the items.
 */
public final class MachineFill {
    private MachineFill() {
    }

    /** For each recipe input, the item variant to use (null where the player has none), and how many sets fit. */
    public record Plan(ItemStack[] variants, int sets, List<Integer> missing) {
        public boolean ok() {
            return missing.isEmpty();
        }
    }

    /**
     * @param pool everything the player can use: inventory plus what already sits in the machine's input slots
     * @param wantSets 1 for a click, a large number for shift-click (fill as many sets as there is stuff for)
     */
    public static Plan plan(MachineRecipe recipe, List<ItemStack> pool, int wantSets) {
        // tally the pool by item variant (same item, same NBT)
        List<ItemStack> protos = new ArrayList<>();
        List<Integer> totals = new ArrayList<>();
        for (ItemStack s : pool) {
            if (s.isEmpty()) {
                continue;
            }
            int found = -1;
            for (int v = 0; v < protos.size(); v++) {
                if (ItemStack.isSameItemSameTags(protos.get(v), s)) {
                    found = v;
                    break;
                }
            }
            if (found < 0) {
                protos.add(s.copyWithCount(1));
                totals.add(s.getCount());
            } else {
                totals.set(found, totals.get(found) + s.getCount());
            }
        }
        List<MachineRecipe.Input> inputs = recipe.inputs();
        ItemStack[] chosen = new ItemStack[inputs.size()];
        int[] have = new int[inputs.size()];
        boolean[] used = new boolean[protos.size()];
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            MachineRecipe.Input in = inputs.get(i);
            int best = -1;
            // each input needs its own variant (the machine tells inputs apart by item), the one there is most of
            for (int v = 0; v < protos.size(); v++) {
                if (!used[v] && totals.get(v) >= in.count() && in.ingredient().test(protos.get(v))
                        && (best < 0 || totals.get(v) > totals.get(best))) {
                    best = v;
                }
            }
            if (best < 0) {
                missing.add(i);
                continue;
            }
            used[best] = true;
            chosen[i] = protos.get(best);
            have[i] = totals.get(best);
        }
        if (!missing.isEmpty()) {
            return new Plan(chosen, 0, missing);
        }
        int sets = Math.max(1, wantSets);
        for (int i = 0; i < inputs.size(); i++) {
            MachineRecipe.Input in = inputs.get(i);
            if (in.consume()) {
                int perSlot = Math.min(chosen[i].getMaxStackSize(), 64) / in.count();
                sets = Math.min(sets, Math.min(have[i] / in.count(), perSlot));
            }
        }
        return new Plan(chosen, Math.max(1, sets), missing);
    }

    /**
     * What the player has to work with: the machine's current inputs (they get swapped out) plus the main inventory.
     * Machine inputs come first so that, between equally plentiful variants, the parts already loaded are kept.
     */
    public static List<ItemStack> pool(Inventory inv, List<ItemStack> machineInputs) {
        List<ItemStack> pool = new ArrayList<>();
        for (ItemStack s : machineInputs) {
            pool.add(s.copy());
        }
        for (ItemStack s : inv.items) {
            pool.add(s.copy());
        }
        return pool;
    }

    /** Server side: empty the input slots back into the inventory, then move the recipe's ingredients in. */
    public static boolean apply(ServerPlayer player, MachineMenu menu, MachineRecipe recipe, boolean max) {
        if (recipe.machine() != menu.type() || recipe.inputs().size() > menu.type().inputs()) {
            return false;
        }
        Inventory inv = player.getInventory();
        Plan plan = plan(recipe, pool(inv, menu.inputStacks()), max ? 64 : 1);
        if (!plan.ok()) {
            return false;
        }
        ItemStackHandler items = menu.machine().items();
        for (int i = 0; i < menu.type().inputs(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                ItemStack back = s.copy();
                items.setStackInSlot(i, ItemStack.EMPTY);
                // plain add (no instant slot packets): the menu syncs the inventory once everything has moved
                if (!inv.add(back) && !back.isEmpty()) {
                    player.drop(back, false);
                }
            }
        }
        List<MachineRecipe.Input> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            MachineRecipe.Input in = inputs.get(i);
            int need = in.consume() ? in.count() * plan.sets() : in.count();
            ItemStack taken = take(inv, plan.variants()[i], need);
            if (!taken.isEmpty()) {
                items.setStackInSlot(i, taken);
            }
        }
        menu.machine().setSelected(recipe.getId());
        menu.setSelectedClient(recipe.getId());
        menu.broadcastChanges();
        return true;
    }

    private static ItemStack take(Inventory inv, @Nullable ItemStack proto, int need) {
        if (proto == null) {
            return ItemStack.EMPTY;
        }
        int got = 0;
        for (int slot = 0; slot < inv.items.size() && got < need; slot++) {
            ItemStack s = inv.items.get(slot);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, proto)) {
                int n = Math.min(need - got, s.getCount());
                s.shrink(n);
                got += n;
            }
        }
        return got == 0 ? ItemStack.EMPTY : proto.copyWithCount(got);
    }
}
