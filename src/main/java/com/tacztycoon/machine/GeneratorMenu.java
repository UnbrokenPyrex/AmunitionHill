package com.tacztycoon.machine;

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

public class GeneratorMenu extends AbstractContainerMenu {
    private final GeneratorBlockEntity generator;
    private final ContainerData data;

    public static GeneratorMenu fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        BlockEntity be = inventory.player.level().getBlockEntity(buf.readBlockPos());
        if (!(be instanceof GeneratorBlockEntity generator)) {
            throw new IllegalStateException("Generator block entity missing on client");
        }
        return new GeneratorMenu(containerId, inventory, generator, new SimpleContainerData(3));
    }

    public GeneratorMenu(int containerId, Inventory inventory, GeneratorBlockEntity generator, ContainerData data) {
        super(ModMenus.GENERATOR.get(), containerId);
        this.generator = generator;
        this.data = data;
        addSlot(new SlotItemHandler(generator.items(), 0, 80, 44));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public float burn() {
        return data.get(0) / 1000.0F;
    }

    public int energy() {
        return data.get(1) | (data.get(2) << 15);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return !generator.isRemoved() && player.distanceToSqr(generator.getBlockPos().getCenter()) < 64.0D;
    }
}
