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
    private final LazyOptional<IItemHandler> handler = LazyOptional.of(() -> items);

    public GunsmithBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUNSMITH_BENCH.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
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
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            items.deserializeNBT(tag.getCompound("Items"));
        }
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
}
