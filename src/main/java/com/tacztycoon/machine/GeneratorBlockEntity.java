package com.tacztycoon.machine;

import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Burns furnace fuel into Forge Energy and pushes it into neighbouring machines, cables and batteries. */
public class GeneratorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 80_000;
    public static final int GENERATION = 60;
    public static final int PUSH_RATE = 1_000;

    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return ForgeHooks.getBurnTime(stack, null) > 0;
        }
    };
    private final TycoonEnergyStorage energy = new TycoonEnergyStorage(CAPACITY, 0, PUSH_RATE, this::setChanged);
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> items);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    private int burnTime;
    private int burnDuration;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnDuration <= 0 ? 0 : burnTime * 1000 / burnDuration;
                case 1 -> energy.getEnergyStored() & 0x7FFF;
                case 2 -> energy.getEnergyStored() >> 15;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GENERATOR.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GeneratorBlockEntity be) {
        be.tick(level, pos, state);
    }

    private final ComparatorOutput comparator = new ComparatorOutput();

    /** How much of the current fuel item is left, 0-1000 (0 = not burning). */
    public int burnPermille() {
        return burnDuration <= 0 ? 0 : burnTime * 1000 / burnDuration;
    }

    public net.minecraftforge.energy.IEnergyStorage energyStorage() {
        return energy;
    }

    public boolean hasFuel() {
        for (int i = 0; i < items.getSlots(); i++) {
            if (!items.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Comparator level: how full the fuel slot is. */
    public int comparatorSignal() {
        return ComparatorOutput.of(items);
    }

    private void tick(Level level, BlockPos pos, BlockState state) {
        comparator.tick(level, pos, state.getBlock(), this::comparatorSignal);
        if (burnTime > 0) {
            burnTime--;
            energy.generate(GENERATION);
        } else if (energy.getEnergyStored() < CAPACITY) {
            ItemStack fuel = items.getStackInSlot(0);
            int time = ForgeHooks.getBurnTime(fuel, null);
            if (!fuel.isEmpty() && time > 0) {
                ItemStack remainder = fuel.getCraftingRemainingItem();
                items.extractItem(0, 1, false);
                if (!remainder.isEmpty() && items.getStackInSlot(0).isEmpty()) {
                    items.setStackInSlot(0, remainder.copy());
                }
                burnTime = burnDuration = time;
            }
        }
        // push energy into neighbours
        for (Direction dir : Direction.values()) {
            if (energy.getEnergyStored() <= 0) {
                break;
            }
            BlockEntity neighbour = level.getBlockEntity(pos.relative(dir));
            if (neighbour == null) {
                continue;
            }
            neighbour.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite()).ifPresent(target -> {
                if (target.canReceive()) {
                    int sent = target.receiveEnergy(Math.min(PUSH_RATE, energy.getEnergyStored()), false);
                    energy.consume(sent);
                }
            });
        }
        boolean lit = burnTime > 0;
        if (state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    public ContainerData data() {
        return data;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new GeneratorMenu(containerId, inventory, this, data);
    }

    public void dropContents(Level level, BlockPos pos) {
        ItemStack s = items.getStackInSlot(0);
        if (!s.isEmpty()) {
            Block.popResource(level, pos, s.copy());
            items.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemCap.cast();
        }
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCap = LazyOptional.of(() -> items);
        energyCap = LazyOptional.of(() -> energy);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnDuration", burnDuration);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            items.deserializeNBT(tag.getCompound("Items"));
        }
        energy.setEnergy(tag.getInt("Energy"));
        burnTime = tag.getInt("BurnTime");
        burnDuration = tag.getInt("BurnDuration");
    }
}
