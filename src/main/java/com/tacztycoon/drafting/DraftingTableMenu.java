package com.tacztycoon.drafting;

import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.recipe.ModRecipes;
import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Drafting Table: shows the player's inventory; the blueprint list lives in the screen and is paid from the inventory. */
public class DraftingTableMenu extends AbstractContainerMenu {
    public static final int INV_X = 43;
    public static final int INV_Y = 148;
    private final ContainerLevelAccess access;
    private final Player player;

    public DraftingTableMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(ModMenus.DRAFTING_TABLE.get(), id);
        this.access = access;
        this.player = inv.player;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        }
    }

    public static DraftingTableMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        return new DraftingTableMenu(id, inv, ContainerLevelAccess.NULL);
    }

    /** All drafting recipes, grouped by category then sort order. */
    public static List<DraftingRecipe> recipes(net.minecraft.world.level.Level level) {
        List<DraftingRecipe> list = new ArrayList<>(level.getRecipeManager().getAllRecipesFor(ModRecipes.DRAFTING_TYPE.get()));
        list.sort(Comparator.comparingInt(DraftingRecipe::sort).thenComparing(r -> r.getId().toString()));
        return list;
    }

    /** Server side: draw one blueprint (or as many as the materials allow, up to {@code times}). */
    public void draft(ServerPlayer sp, ResourceLocation recipeId, int times) {
        Optional<? extends Recipe<?>> found = sp.serverLevel().getRecipeManager().byKey(recipeId);
        if (found.isEmpty() || !(found.get() instanceof DraftingRecipe recipe)) {
            return;
        }
        int made = 0;
        for (int i = 0; i < Math.max(1, Math.min(16, times)); i++) {
            if (!recipe.canAfford(sp.getInventory())) {
                break;
            }
            recipe.consume(sp.getInventory());
            ItemStack out = recipe.result().copy();
            if (!sp.getInventory().add(out)) {
                sp.drop(out, false);
            }
            made++;
        }
        if (made > 0) {
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.8F, 1.0F);
            broadcastChanges();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // move between the main inventory and the hotbar
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 27) {
            if (!moveItemStackTo(stack, 27, 36, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 27, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.DRAFTING_TABLE.get());
    }

    public Player player() {
        return player;
    }
}
