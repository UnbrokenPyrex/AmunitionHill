package com.tacztycoon.bench;

import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.gunmod.GunParts;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Holds the gun being worked on (shown lying on the bench) and the new part. */
public class GunsmithBenchBlockEntity extends BlockEntity {
    public static final int GUN = 0;
    public static final int PART = 1;

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot == GUN ? TaczCompat.isGun(stack) : GunParts.slotOf(stack) != null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == GUN ? 1 : 64;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    };
    /** Finished guns and the parts they gave back, waiting for a hopper or pipe (automation only). */
    private final ItemStackHandler output = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Set when a hopper/pipe delivers a gun or part: the bench then fits the part by itself. */
    private boolean autoPending;
    private com.tacztycoon.machine.RedstoneMode redstone = com.tacztycoon.machine.RedstoneMode.IGNORED;
    private final com.tacztycoon.machine.ComparatorOutput comparator = new com.tacztycoon.machine.ComparatorOutput();
    private final IItemHandler automation = new Automation();
    private LazyOptional<IItemHandler> handler = LazyOptional.of(() -> automation);

    public GunsmithBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUNSMITH_BENCH.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public com.tacztycoon.machine.RedstoneMode redstone() {
        return redstone;
    }

    public void setRedstone(com.tacztycoon.machine.RedstoneMode mode) {
        this.redstone = mode;
        setChanged();
    }

    public boolean autoPending() {
        return autoPending;
    }

    /** Comparator level: how full the output buffer is (finished guns and swapped parts waiting to be pulled). */
    public int comparatorSignal() {
        return com.tacztycoon.machine.ComparatorOutput.of(output);
    }

    public ItemStackHandler output() {
        return output;
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, GunsmithBenchBlockEntity be) {
        be.comparator.tick(level, pos, state.getBlock(), be::comparatorSignal);
        if (be.autoPending && level.getGameTime() % 10 == 0 && be.redstone.allows(level.hasNeighborSignal(pos))) {
            be.autoInstall();
        }
    }

    /** Automation: fit the waiting part to the waiting gun and put both the gun and the old part in the output. */
    private void autoInstall() {
        ItemStack gun = items.getStackInSlot(GUN);
        ItemStack part = items.getStackInSlot(PART);
        if (gun.isEmpty()) {
            autoPending = !part.isEmpty();
            return;
        }
        if (part.isEmpty()) {
            return;
        }
        ItemStack made = preview(gun, part);
        String slot = GunParts.slotOf(part);
        if (made.isEmpty() || slot == null) {
            // this part doesn't go on this gun: send the gun on unchanged so the line keeps moving
            if (fits(gun)) {
                put(gun.copy());
                items.setStackInSlot(GUN, ItemStack.EMPTY);
            }
            return;
        }
        ItemStack old = GunParts.partStack(gun, slot);
        if (!fits(made) || (!old.isEmpty() && !fits(old))) {
            return;
        }
        items.extractItem(PART, needed(gun, slot), false);
        items.setStackInSlot(GUN, ItemStack.EMPTY);
        put(made);
        if (!old.isEmpty()) {
            put(old);
        }
        if (level != null) {
            level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.1F);
        }
    }

    private boolean fits(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < output.getSlots() && !rest.isEmpty(); i++) {
            rest = output.insertItem(i, rest, true);
        }
        return rest.isEmpty();
    }

    private void put(ItemStack stack) {
        ItemStack rest = stack;
        for (int i = 0; i < output.getSlots() && !rest.isEmpty(); i++) {
            rest = output.insertItem(i, rest, false);
        }
    }

    /** Hoppers and pipes: slot 0 takes guns, slot 1 parts, slots 2-5 hold finished guns and old parts to pull out. */
    private final class Automation implements IItemHandler {
        @Override
        public int getSlots() {
            return 2 + output.getSlots();
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < 2 ? items.getStackInSlot(slot) : output.getStackInSlot(slot - 2);
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot >= 2) {
                return stack;
            }
            ItemStack rest = items.insertItem(slot, stack, simulate);
            if (!simulate && rest.getCount() != stack.getCount()) {
                autoPending = true;
            }
            return rest;
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < 2 ? ItemStack.EMPTY : output.extractItem(slot - 2, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < 2 ? items.getSlotLimit(slot) : output.getSlotLimit(slot - 2);
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot < 2 && items.isItemValid(slot, stack);
        }
    }

    public ItemStack gun() {
        return items.getStackInSlot(GUN);
    }

    /** The gun with the new part fitted, or empty if the part does not fit (or is already fitted). */
    public static ItemStack preview(ItemStack gun, ItemStack part) {
        if (!TaczCompat.isGun(gun) || part.isEmpty()) {
            return ItemStack.EMPTY;
        }
        String slot = GunParts.slotOf(part);
        if (slot == null) {
            return ItemStack.EMPTY;
        }
        ItemStack current = GunParts.partStack(gun, slot);
        if ("stock".equals(slot) && current.isEmpty() && GunParts.hasParts(gun)) {
            return ItemStack.EMPTY; // this gun has no stock mount
        }
        if (!current.isEmpty() && current.getItem() == part.getItem()) {
            return ItemStack.EMPTY;
        }
        if (part.getCount() < needed(gun, slot)) {
            return ItemStack.EMPTY;
        }
        return GunParts.install(gun, slot, part);
    }

    /** How many of a part the swap takes: two barrels for guns built with two. */
    public static int needed(ItemStack gun, String slot) {
        return "barrel".equals(slot) ? Math.max(1, GunParts.partStack(gun, "barrel").getCount()) : 1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.put("Output", output.serializeNBT());
        tag.putBoolean("Auto", autoPending);
        tag.putByte("Redstone", (byte) redstone.ordinal());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            items.deserializeNBT(tag.getCompound("Items"));
        }
        if (tag.contains("Output")) {
            output.deserializeNBT(tag.getCompound("Output"));
        }
        autoPending = tag.getBoolean("Auto");
        redstone = com.tacztycoon.machine.RedstoneMode.byId(tag.getByte("Redstone"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ITEM_HANDLER ? handler.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handler.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handler = LazyOptional.of(() -> automation);
    }
}
