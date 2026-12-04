package com.tacztycoon.turret;

import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.SlotItemHandler;

public class SentryTurretMenu extends AbstractContainerMenu {
    public static final int GUN_X = 26;
    public static final int GUN_Y = 35;
    public static final int AMMO_X = 62;
    public static final int AMMO_Y = 26;
    public static final int REDSTONE_BUTTON = 0;

    private final SentryTurretBlockEntity turret;
    private final ContainerData data;

    public SentryTurretMenu(int id, Inventory inv, SentryTurretBlockEntity turret, ContainerData data) {
        super(ModMenus.SENTRY_TURRET.get(), id);
        this.turret = turret;
        this.data = data;
        addSlot(new SlotItemHandler(turret.items(), SentryTurretBlockEntity.GUN, GUN_X, GUN_Y));
        for (int i = 0; i < SentryTurretBlockEntity.AMMO_SLOTS; i++) {
            addSlot(new SlotItemHandler(turret.items(), SentryTurretBlockEntity.AMMO_START + i, AMMO_X + (i % 3) * 18, AMMO_Y + (i / 3) * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public static SentryTurretMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        BlockEntity be = inv.player.level().getBlockEntity(buf.readBlockPos());
        if (be instanceof SentryTurretBlockEntity turret) {
            return new SentryTurretMenu(id, inv, turret, new SimpleContainerData(SentryTurretBlockEntity.DATA_COUNT));
        }
        throw new IllegalStateException("Sentry Turret missing on the client");
    }

    public SentryTurretBlockEntity turret() {
        return turret;
    }

    public int energy() {
        return data.get(0) | (data.get(1) << 15);
    }

    public int status() {
        return data.get(2);
    }

    public int kills() {
        return data.get(3);
    }

    public int loaded() {
        return data.get(4);
    }

    public int magazine() {
        return data.get(5);
    }

    public com.tacztycoon.machine.RedstoneMode redstone() {
        return com.tacztycoon.machine.RedstoneMode.byId(data.get(6));
    }

    public int range() {
        return data.get(7);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == REDSTONE_BUTTON) {
            turret.cycleRedstone();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int own = SentryTurretBlockEntity.SLOTS;
        if (index < own) {
            if (!moveItemStackTo(stack, own, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (com.tacztycoon.compat.TaczCompat.isGun(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 1, own, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !turret.isRemoved() && player.distanceToSqr(turret.getBlockPos().getCenter()) < 64.0D;
    }
}
