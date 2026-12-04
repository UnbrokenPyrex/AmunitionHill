package com.tacztycoon.multiblock;

import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * One block of a formed multiblock. Remembers where the core is; item ports and power ports hand pipes, hoppers and
 * cables straight through to the core's inventory and energy buffer.
 */
public class MultiblockPartBlockEntity extends BlockEntity {
    public static final int NONE = 0;
    public static final int ITEMS = 1;
    public static final int ENERGY = 2;

    @Nullable
    private BlockPos core;
    private int port;

    public MultiblockPartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MULTIBLOCK_PART.get(), pos, state);
    }

    void setup(BlockPos core, int port) {
        this.core = core.immutable();
        this.port = port;
        setChanged();
    }

    @Nullable
    public BlockPos corePos() {
        return core;
    }

    public int port() {
        return port;
    }

    @Nullable
    public MultiblockCoreBlockEntity core() {
        return core != null && level != null && level.isLoaded(core) && level.getBlockEntity(core) instanceof MultiblockCoreBlockEntity c ? c : null;
    }

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if ((port == ITEMS && cap == ForgeCapabilities.ITEM_HANDLER) || (port == ENERGY && cap == ForgeCapabilities.ENERGY)) {
            MultiblockCoreBlockEntity c = core();
            if (c != null) {
                return c.getCapability(cap, side);
            }
        }
        return super.getCapability(cap, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (core != null) {
            tag.put("Core", NbtUtils.writeBlockPos(core));
        }
        tag.putInt("Port", port);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        core = tag.contains("Core") ? NbtUtils.readBlockPos(tag.getCompound("Core")) : null;
        port = tag.getInt("Port");
    }
}
