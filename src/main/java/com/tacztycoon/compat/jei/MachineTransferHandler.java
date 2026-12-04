package com.tacztycoon.compat.jei;

import com.tacztycoon.machine.MachineFill;
import com.tacztycoon.machine.MachineMenu;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.network.FillMachinePacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.recipe.MachineRecipe;
import com.tacztycoon.registry.ModMenus;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JEI's "+" button on a machine recipe: fills the open machine's input slots from the inventory (shift: as many sets
 * as fit) and selects that recipe. Uses this mod's own packet, so JEI isn't needed on the server.
 */
public class MachineTransferHandler implements IRecipeTransferHandler<MachineMenu, MachineRecipe> {
    private final MachineType machine;
    private final RecipeType<MachineRecipe> type;
    private final IRecipeTransferHandlerHelper helper;

    public MachineTransferHandler(MachineType machine, RecipeType<MachineRecipe> type, IRecipeTransferHandlerHelper helper) {
        this.machine = machine;
        this.type = type;
        this.helper = helper;
    }

    @Override
    public Class<? extends MachineMenu> getContainerClass() {
        return MachineMenu.class;
    }

    @Override
    public Optional<MenuType<MachineMenu>> getMenuType() {
        return Optional.of(ModMenus.MACHINE.get());
    }

    @Override
    public RecipeType<MachineRecipe> getRecipeType() {
        return type;
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(MachineMenu menu, MachineRecipe recipe, IRecipeSlotsView slots, Player player,
                                               boolean maxTransfer, boolean doTransfer) {
        // all machines share one menu: a lathe's screen has no "+" for foundry recipes
        if (menu.type() != machine || recipe.machine() != machine || recipe.inputs().size() > machine.inputs()) {
            return helper.createInternalError();
        }
        MachineFill.Plan plan = MachineFill.plan(recipe, MachineFill.pool(player.getInventory(), menu.inputStacks()), maxTransfer ? 64 : 1);
        if (!plan.ok()) {
            List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missing = new ArrayList<>();
            for (int i : plan.missing()) {
                if (i < inputs.size()) {
                    missing.add(inputs.get(i));
                }
            }
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missing);
        }
        if (doTransfer) {
            menu.setSelectedClient(recipe.getId());
            TycoonNetwork.sendToServer(new FillMachinePacket(menu.containerId, recipe.getId(), maxTransfer));
        }
        return null;
    }
}
