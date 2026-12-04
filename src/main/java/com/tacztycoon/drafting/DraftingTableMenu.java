package com.tacztycoon.drafting;

import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.recipe.ModRecipes;
import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.core.BlockPos;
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
    public static final int AUTO_IN_X = 5;
    public static final int AUTO_OUT_X = 209;
    public static final int REDSTONE_BUTTON = 0;
    public static final int PLAYER_SLOTS = 36;

    private final ContainerLevelAccess access;
    private final Player player;
    @javax.annotation.Nullable
    private final DraftingTableBlockEntity table;
    @javax.annotation.Nullable
    private ResourceLocation job;
    private final net.minecraft.world.inventory.DataSlot redstone = net.minecraft.world.inventory.DataSlot.standalone();

    public DraftingTableMenu(int id, Inventory inv, ContainerLevelAccess access, @javax.annotation.Nullable DraftingTableBlockEntity table) {
        super(ModMenus.DRAFTING_TABLE.get(), id);
        this.access = access;
        this.player = inv.player;
        this.table = table;
        this.job = table == null ? null : table.job();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        }
        // the automatic job's buffers (after the player's slots so their indices stay 0-35)
        net.minecraftforge.items.IItemHandler in = table != null ? table.inputs() : new net.minecraftforge.items.ItemStackHandler(DraftingTableBlockEntity.INPUTS);
        net.minecraftforge.items.IItemHandler out = table != null ? table.outputs() : new net.minecraftforge.items.ItemStackHandler(DraftingTableBlockEntity.OUTPUTS);
        for (int i = 0; i < DraftingTableBlockEntity.INPUTS; i++) {
            addSlot(new net.minecraftforge.items.SlotItemHandler(in, i, AUTO_IN_X + (i % 2) * 18, INV_Y + (i / 2) * 18));
        }
        for (int i = 0; i < DraftingTableBlockEntity.OUTPUTS; i++) {
            addSlot(new net.minecraftforge.items.SlotItemHandler(out, i, AUTO_OUT_X + (i % 2) * 18, INV_Y + (i / 2) * 18) {
                @Override
                public boolean mayPlace(@javax.annotation.Nonnull ItemStack stack) {
                    return false;
                }
            });
        }
        addDataSlot(redstone);
        if (table != null) {
            redstone.set(table.redstone().ordinal());
        }
    }

    public static DraftingTableMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        ResourceLocation job = buf.readBoolean() ? buf.readResourceLocation() : null;
        DraftingTableBlockEntity table = inv.player.level().getBlockEntity(pos) instanceof DraftingTableBlockEntity t ? t : null;
        DraftingTableMenu menu = new DraftingTableMenu(id, inv, ContainerLevelAccess.NULL, table);
        menu.job = job;
        return menu;
    }

    @javax.annotation.Nullable
    public ResourceLocation job() {
        return job;
    }

    public com.tacztycoon.machine.RedstoneMode redstone() {
        return com.tacztycoon.machine.RedstoneMode.byId(redstone.get());
    }

    /** Client: show the new job straight away. */
    public void setJobClient(@javax.annotation.Nullable ResourceLocation id) {
        this.job = id;
    }

    /** Server: make (or clear) the automatic job. */
    public void setJob(ServerPlayer sp, @javax.annotation.Nullable ResourceLocation id) {
        if (table == null) {
            return;
        }
        if (id != null && !(sp.serverLevel().getRecipeManager().byKey(id).orElse(null) instanceof DraftingRecipe)) {
            return;
        }
        table.setJob(id);
        this.job = id;
        if (id != null) {
            com.tacztycoon.advancement.TycoonTrigger.fire(sp, "auto_draft");
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == REDSTONE_BUTTON && table != null) {
            table.setRedstone(table.redstone().next());
            redstone.set(table.redstone().ordinal());
            return true;
        }
        return false;
    }

    @Override
    public void broadcastChanges() {
        if (table != null) {
            redstone.set(table.redstone().ordinal());
        }
        super.broadcastChanges();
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
        if (index >= PLAYER_SLOTS) {
            // out of the job buffers into the inventory
            if (!moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
                return ItemStack.EMPTY;
            }
        } else if (table != null && table.accepts(stack) && moveItemStackTo(stack, PLAYER_SLOTS, PLAYER_SLOTS + DraftingTableBlockEntity.INPUTS, false)) {
            // into the job's input buffer
        } else if (index < 27) {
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
