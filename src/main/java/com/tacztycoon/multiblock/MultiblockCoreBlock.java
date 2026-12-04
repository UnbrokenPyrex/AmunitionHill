package com.tacztycoon.multiblock;

import com.tacztycoon.machine.MachineBlock;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;

/**
 * The heart of a formed multiblock (the old machine's spot in the middle). Its model draws the whole 3x3x3 machine;
 * the blocks around it are invisible {@link MultiblockPartBlock}s. Not obtainable as an item.
 */
public class MultiblockCoreBlock extends MachineBlock {
    private final MultiblockType multiblock;

    public MultiblockCoreBlock(Properties properties, MultiblockType multiblock) {
        super(properties, multiblock.machine);
        this.multiblock = multiblock;
    }

    public MultiblockType multiblock() {
        return multiblock;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockCoreBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.MULTIBLOCK_CORE.get(),
                (l, p, s, be) -> MultiblockCoreBlockEntity.serverTick(l, p, s, be));
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof MultiblockCoreBlockEntity core) {
            core.disassemble(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @SuppressWarnings("deprecation")
    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(MultiblockStructure.coreItem(multiblock));
    }
}
