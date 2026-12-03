package com.tacztycoon.block;

import com.tacztycoon.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Chlorophyte ore. Like its namesake it is alive: deep underground (below y=32) it slowly grows into neighbouring
 * mud and moss blocks, up to a few ore blocks per cluster, so it can be farmed.
 */
public class ChlorophyteOreBlock extends DropExperienceBlock {
    private static final int MAX_Y = 32;
    private static final int MAX_NEARBY = 6;

    public ChlorophyteOreBlock(Properties properties) {
        super(properties, UniformInt.of(3, 7));
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (pos.getY() >= MAX_Y || random.nextInt(8) != 0) {
            return;
        }
        BlockPos target = pos.relative(Direction.getRandom(random));
        BlockState there = level.getBlockState(target);
        if (!there.is(Blocks.MUD) && !there.is(Blocks.MOSS_BLOCK)) {
            return;
        }
        int nearby = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.CHLOROPHYTE_ORE.get()) || s.is(ModBlocks.DEEPSLATE_CHLOROPHYTE_ORE.get())) {
                nearby++;
            }
        }
        if (nearby < MAX_NEARBY) {
            level.setBlockAndUpdate(target, ModBlocks.CHLOROPHYTE_ORE.get().defaultBlockState());
        }
    }
}
