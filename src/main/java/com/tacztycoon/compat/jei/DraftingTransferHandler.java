package com.tacztycoon.compat.jei;

import com.tacztycoon.drafting.DraftingTableMenu;
import com.tacztycoon.network.DraftPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.recipe.DraftingRecipe;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JEI's "+" button on a drafting recipe while the Drafting Table is open: draws the blueprint straight away from what
 * is in the inventory (shift: as many as you can afford, up to 16). Missing inputs light up red.
 */
public class DraftingTransferHandler implements IRecipeTransferHandler<DraftingTableMenu, DraftingRecipe> {
    private final RecipeType<DraftingRecipe> type;
    private final IRecipeTransferHandlerHelper helper;

    public DraftingTransferHandler(RecipeType<DraftingRecipe> type, IRecipeTransferHandlerHelper helper) {
        this.type = type;
        this.helper = helper;
    }

    @Override
    public Class<? extends DraftingTableMenu> getContainerClass() {
        return DraftingTableMenu.class;
    }

    @Override
    public Optional<MenuType<DraftingTableMenu>> getMenuType() {
        return Optional.of(ModMenus.DRAFTING_TABLE.get());
    }

    @Override
    public RecipeType<DraftingRecipe> getRecipeType() {
        return type;
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(DraftingTableMenu menu, DraftingRecipe recipe, IRecipeSlotsView slots, Player player,
                                               boolean maxTransfer, boolean doTransfer) {
        Inventory inv = player.getInventory();
        if (!recipe.canAfford(inv)) {
            List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missing = new ArrayList<>();
            List<MachineRecipe.Input> inputs = recipe.inputs();
            for (int i = 0; i < inputs.size() && i < views.size(); i++) {
                int have = 0;
                for (ItemStack s : inv.items) {
                    if (!s.isEmpty() && inputs.get(i).ingredient().test(s)) {
                        have += s.getCount();
                    }
                }
                if (have < inputs.get(i).count()) {
                    missing.add(views.get(i));
                }
            }
            return missing.isEmpty()
                    ? helper.createUserErrorWithTooltip(Component.translatable("jei.tooltip.error.recipe.transfer.missing"))
                    : helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missing);
        }
        if (doTransfer) {
            TycoonNetwork.sendToServer(new DraftPacket(menu.containerId, recipe.getId(), maxTransfer ? 16 : 1));
        }
        return null;
    }
}
