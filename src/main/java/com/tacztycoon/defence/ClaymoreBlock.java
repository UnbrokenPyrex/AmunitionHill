package com.tacztycoon.defence;

import com.tacztycoon.vehicle.VehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A directional anti-personnel mine on little legs. It watches a 60-degree cone in front of it (the way it faces: away from
 * you when you place it) and, when a hostile mob walks in within 6 blocks, sprays fragments 9 blocks out that way. It never
 * fires at players, but anyone standing in front of it when it goes off gets hit.
 */
public class ClaymoreBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 8, 13);
    private static final double SENSE = 6.0D;
    private static final double REACH = 9.0D;

    public ClaymoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // the curved face points where the player is looking
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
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
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Vec3 origin = Vec3.atCenterOf(pos).add(0, -0.1D, 0);
        Vec3 dir = Vec3.atLowerCornerOf(state.getValue(FACING).getNormal());
        for (Entity e : level.getEntities((Entity) null, new AABB(pos).inflate(SENSE), e -> watched(e))) {
            if (inCone(origin, dir, e, SENSE, 0.5D) && clear(level, origin, e)) {
                detonate(level, pos, state);
                return;
            }
        }
        level.scheduleTick(pos, this, 4);
    }

    private static boolean watched(Entity e) {
        if (e instanceof VehicleEntity v) {
            return v.isZombie();
        }
        return e instanceof LivingEntity && com.tacztycoon.compat.DuskShadows.hostile(e) && e.isAlive();
    }

    private static boolean inCone(Vec3 origin, Vec3 dir, Entity e, double range, double minDot) {
        Vec3 to = e.position().add(0, e.getBbHeight() * 0.5D, 0).subtract(origin);
        double d = to.length();
        if (d > range || d < 0.01D) {
            return d < 0.01D;
        }
        Vec3 flat = new Vec3(to.x, 0, to.z);
        return flat.lengthSqr() < 0.01D || flat.normalize().dot(dir) >= minDot;
    }

    private static boolean clear(Level level, Vec3 from, Entity e) {
        Vec3 to = e.position().add(0, e.getBbHeight() * 0.5D, 0);
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getType() == HitResult.Type.MISS;
    }

    public static void detonate(ServerLevel level, BlockPos pos, BlockState state) {
        level.removeBlock(pos, false);
        Vec3 origin = Vec3.atCenterOf(pos).add(0, -0.1D, 0);
        Vec3 dir = Vec3.atLowerCornerOf(state.getValue(FACING).getNormal());
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 3.0F, 1.2F);
        level.sendParticles(ParticleTypes.EXPLOSION, origin.x, origin.y + 0.3D, origin.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 40; i++) {
            double spread = (level.random.nextDouble() - 0.5D) * 1.2D;
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            Vec3 v = dir.add(side.scale(spread)).add(0, level.random.nextDouble() * 0.35D, 0).normalize().scale(1.2D);
            level.sendParticles(i % 3 == 0 ? ParticleTypes.SMOKE : ParticleTypes.CRIT, origin.x, origin.y + 0.2D, origin.z, 0, v.x, v.y, v.z, 1.0D);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(pos).inflate(REACH), e -> e instanceof LivingEntity || e instanceof VehicleEntity)) {
            if (com.tacztycoon.compat.DuskShadows.is(e) || !inCone(origin, dir, e, REACH, 0.45D) || !clear(level, origin, e)) {
                continue;
            }
            double d = e.position().distanceTo(origin);
            float dmg = (float) (26.0D * Math.max(0.25D, 1.0D - d / (REACH + 1.0D)));
            e.hurt(DefenceTags.source(level, DefenceTags.CLAYMORE), e instanceof VehicleEntity ? dmg * 2.0F : dmg);
            e.push(dir.x * 0.6D, 0.25D, dir.z * 0.6D);
        }
    }
}
