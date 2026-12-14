package com.tacztycoon.defence;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.vehicle.VehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Coils of barbed wire: everything that walks into it is slowed right down, hostile mobs are cut every second, and mobs path
 * around it while they can (so it funnels a horde). Vehicles flatten it, and now and then a strand snaps.
 */
public class BarbedWireBlock extends Block {
    private static final VoxelShape OUTLINE = Block.box(0, 0, 0, 16, 13, 16);
    private static final Vec3 SLOW = new Vec3(0.3D, 0.55D, 0.3D);

    public BarbedWireBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return OUTLINE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    public @Nullable BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return BlockPathTypes.DAMAGE_OTHER;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof VehicleEntity) {
            if (!level.isClientSide) {
                level.destroyBlock(pos, false); // crushed under the wheels
            }
            return;
        }
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        entity.makeStuckInBlock(state, SLOW);
        if (level.isClientSide || !(living instanceof Enemy) || living instanceof Player || (level.getGameTime() + pos.hashCode()) % 20 != 0) {
            return;
        }
        float dmg = TycoonConfig.COMMON.barbedWireDamage.get().floatValue();
        if (dmg > 0 && living.hurt(DefenceTags.source(level, DefenceTags.BARBED_WIRE), dmg) && level.random.nextInt(80) == 0) {
            level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8F, 1.3F);
            level.destroyBlock(pos, false);
        }
    }
}
