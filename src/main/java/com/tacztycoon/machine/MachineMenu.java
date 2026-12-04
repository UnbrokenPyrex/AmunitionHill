package com.tacztycoon.machine;

import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class MachineMenu extends AbstractContainerMenu {
    public static final int UPGRADE_X = 8;
    public static final int[] UPGRADE_Y = {21, 39};

    private final MachineBlockEntity machine;
    private final ContainerData data;
    private final int machineSlots;
    @Nullable
    private ResourceLocation selected;

    public static MachineMenu fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        BlockEntity be = inventory.player.level().getBlockEntity(buf.readBlockPos());
        ResourceLocation sel = buf.readBoolean() ? buf.readResourceLocation() : null;
        if (!(be instanceof MachineBlockEntity machine)) {
            throw new IllegalStateException("Machine block entity missing on client");
        }
        return new MachineMenu(containerId, inventory, machine, new SimpleContainerData(MachineBlockEntity.DATA_COUNT), sel);
    }

    public MachineMenu(int containerId, Inventory inventory, MachineBlockEntity machine, ContainerData data, @Nullable ResourceLocation selected) {
        super(ModMenus.MACHINE.get(), containerId);
        this.machine = machine;
        this.data = data;
        this.selected = selected;
        MachineType type = machine.type();
        ItemStackHandler items = machine.items();
        for (int i = 0; i < type.inputs(); i++) {
            int[] p = type.inputPos(i);
            addSlot(new SlotItemHandler(items, i, p[0], p[1]));
        }
        addSlot(new SlotItemHandler(items, machine.outputSlot(), MachineType.OUTPUT_X, MachineType.OUTPUT_Y) {
            @Override
            public boolean mayPlace(@Nonnull ItemStack stack) {
                return false;
            }
        });
        for (int i = 0; i < MachineBlockEntity.UPGRADE_SLOTS; i++) {
            addSlot(new SlotItemHandler(items, machine.upgradeStart() + i, UPGRADE_X, UPGRADE_Y[i]));
        }
        this.machineSlots = this.slots.size();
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

    public MachineBlockEntity machine() {
        return machine;
    }

    public MachineType type() {
        return machine.type();
    }

    @Nullable
    public ResourceLocation selected() {
        return selected;
    }

    public void setSelectedClient(@Nullable ResourceLocation id) {
        this.selected = id;
    }

    public List<ItemStack> inputStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < type().inputs(); i++) {
            list.add(this.slots.get(i).getItem());
        }
        return list;
    }

    public float progress() {
        return data.get(0) / 1000.0F;
    }

    public int energy() {
        return data.get(1) | (data.get(2) << 15);
    }

    public int status() {
        return data.get(3);
    }

    public int energyPerTick() {
        return data.get(4);
    }

    /** Energy buffer size (synced in kFE). */
    public int capacity() {
        int k = data.get(5);
        return k <= 0 ? MachineBlockEntity.CAPACITY : k * 1000;
    }

    public RedstoneMode redstone() {
        return RedstoneMode.byId(data.get(7));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == REDSTONE_BUTTON) {
            machine.cycleRedstone();
            return true;
        }
        return false;
    }

    public static final int REDSTONE_BUTTON = 0;

    /** How many crafts are running side by side (multiblocks). */
    public int batch() {
        return Math.max(1, data.get(6));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return result;
        }
        ItemStack stack = slot.getItem();
        result = stack.copy();
        int inputs = type().inputs();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (MachineBlockEntity.isUpgrade(stack)) {
            if (!moveItemStackTo(stack, inputs + 1, machineSlots, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, inputs, false)) {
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
        return !machine.isRemoved() && player.distanceToSqr(machine.getBlockPos().getCenter()) < 64.0D;
    }
}
