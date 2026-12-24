package com.tacztycoon.defence;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.vehicle.VehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.Direction;

/**
 * A buried pressure mine. A hostile mob (or a zombie vehicle) that steps on it sets it off: a blast that kills the weaker armed
 * undead and hurts the heavy ones, without tearing up your base. Players walk over it safely unless the server says otherwise.
 */
public class LandmineBlock extends Block {
    /** Set while a mine goes off, so its blast can spare the player's own shadows (see FireSupport.onExplosion). */
    public static final ThreadLocal<Boolean> BLAST = ThreadLocal.withInitial(() -> false);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 2, 13);

    public LandmineBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState other, net.minecraft.world.level.LevelAccessor level,
                                  BlockPos pos, BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !triggers(entity) || entity.getY() > pos.getY() + 0.5D) {
            return;
        }
        detonate(level, pos);
    }

    static boolean triggers(Entity e) {
        if (e instanceof VehicleEntity v) {
            return v.isZombie();
        }
        if (e instanceof Player p) {
            return TycoonConfig.COMMON.minesTriggeredByPlayers.get() && !p.isCreative() && !p.isSpectator();
        }
        return e instanceof LivingEntity && com.tacztycoon.compat.DuskShadows.hostile(e) && e.isAlive();
    }

    public static void detonate(Level level, BlockPos pos) {
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.6F);
        BLAST.set(true);
        try {
            level.explode(null, pos.getX() + 0.5D, pos.getY() + 0.2D, pos.getZ() + 0.5D, 3.0F, Level.ExplosionInteraction.NONE);
        } finally {
            BLAST.set(false);
        }
    }

    @Override
    public boolean dropFromExplosion(net.minecraft.world.level.Explosion explosion) {
        return false;
    }
}
