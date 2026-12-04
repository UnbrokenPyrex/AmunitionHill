package com.tacztycoon.bench;

import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.SlotItemHandler;

public class GunsmithBenchMenu extends AbstractContainerMenu {
    public static final int GUN_X = 44;
    public static final int GUN_Y = 35;
    public static final int PART_X = 80;
    public static final int PART_Y = 35;
    public static final int OUT_X = 134;
    public static final int OUT_Y = 35;
    public static final int INV_Y = 96;

    private final GunsmithBenchBlockEntity bench;
    private final ContainerLevelAccess access;
    private final Container result = new SimpleContainer(1);

    public GunsmithBenchMenu(int id, Inventory inv, GunsmithBenchBlockEntity bench) {
        super(ModMenus.GUNSMITH_BENCH.get(), id);
        this.bench = bench;
        this.access = ContainerLevelAccess.create(bench.getLevel(), bench.getBlockPos());
        addSlot(new SlotItemHandler(bench.items(), GunsmithBenchBlockEntity.GUN, GUN_X, GUN_Y) {
            @Override
            public void setChanged() {
                super.setChanged();
                refresh();
            }
        });
        addSlot(new SlotItemHandler(bench.items(), GunsmithBenchBlockEntity.PART, PART_X, PART_Y) {
            @Override
            public void setChanged() {
                super.setChanged();
                refresh();
            }
        });
        addSlot(new Slot(result, 0, OUT_X, OUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return hasItem();
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                finish(player);
                super.onTake(player, stack);
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, INV_Y + 58));
        }
        refresh();
        addDataSlot(new net.minecraft.world.inventory.DataSlot() {
            @Override
            public int get() {
                return bench.redstone().ordinal();
            }

            @Override
            public void set(int value) {
                bench.setRedstone(com.tacztycoon.machine.RedstoneMode.byId(value));
            }
        });
    }

    public static final int REDSTONE_BUTTON = 0;

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == REDSTONE_BUTTON) {
            bench.setRedstone(bench.redstone().next());
            return true;
        }
        return false;
    }

    public static GunsmithBenchMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        BlockEntity be = inv.player.level().getBlockEntity(buf.readBlockPos());
        if (be instanceof GunsmithBenchBlockEntity bench) {
            return new GunsmithBenchMenu(id, inv, bench);
        }
        throw new IllegalStateException("Gunsmith Bench missing");
    }

    public GunsmithBenchBlockEntity bench() {
        return bench;
    }

    private void refresh() {
        result.setItem(0, GunsmithBenchBlockEntity.preview(bench.items().getStackInSlot(0), bench.items().getStackInSlot(1)));
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    /** The new gun was taken: use up the part and the old gun, hand back the part that came off. */
    private void finish(Player player) {
        ItemStack gun = bench.items().getStackInSlot(0);
        ItemStack part = bench.items().getStackInSlot(1);
        String slot = com.tacztycoon.gunmod.GunParts.slotOf(part);
        if (slot == null) {
            return;
        }
        ItemStack old = com.tacztycoon.gunmod.GunParts.partStack(gun, slot);
        int needed = GunsmithBenchBlockEntity.needed(gun, slot);
        bench.items().extractItem(1, needed, false);
        bench.items().setStackInSlot(0, ItemStack.EMPTY);
        if (!old.isEmpty() && !player.level().isClientSide) {
            if (!player.getInventory().add(old)) {
                player.drop(old, false);
            }
        }
        refresh();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 2) {
            if (!moveItemStackTo(stack, 3, 39, true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, copy);
            return copy;
        }
        if (index < 2) {
            if (!moveItemStackTo(stack, 3, 39, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 2, false)) {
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
        return stillValid(access, player, ModBlocks.GUNSMITH_BENCH.get());
    }
}
