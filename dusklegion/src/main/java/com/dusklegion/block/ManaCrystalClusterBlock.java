package com.dusklegion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A cluster of mana crystals: it hums, and now and then a mote of light drifts off it. */
public class ManaCrystalClusterBlock extends AmethystClusterBlock {
    public ManaCrystalClusterBlock(int height, int offset, Properties props) {
        super(height, offset, props);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.2D + r.nextDouble() * 0.6D, pos.getY() + 0.2D + r.nextDouble() * 0.6D,
                    pos.getZ() + 0.2D + r.nextDouble() * 0.6D, 0.0D, 0.01D, 0.0D);
        }
    }
}
