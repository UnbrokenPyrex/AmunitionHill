package com.tacztycoon.nightops;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The patch of light a Tactical Flashlight throws: an invisible, replaceable light source that removes itself as soon as
 * no flashlight points at it any more (also after a crash or restart: its scheduled tick finds nobody lighting it).
 */
public class FlashlightGlowBlock extends Block {
    public FlashlightGlowBlock() {
        super(BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable().instabreak()
                .lightLevel(s -> 15).pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, t) -> false));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Flashlights.isLit(level, pos)) {
            level.scheduleTick(pos, this, 10);
        } else {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Flashlights.QUIET);
        }
    }
}
