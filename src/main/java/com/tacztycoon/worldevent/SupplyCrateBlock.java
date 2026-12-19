package com.tacztycoon.worldevent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A military supply crate from a world event. While nobody has opened it, a red signal flare smokes on top (seen from far
 * away). The first player to open it secures the event and its cash reward. Loot only comes out: nothing goes in, and an
 * emptied crate vanishes.
 */
public class SupplyCrateBlock extends BaseEntityBlock {
    public static final BooleanProperty SIGNAL = BooleanProperty.create("signal");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.05F), 2.0F);

    public SupplyCrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIGNAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIGNAL);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupplyCrateBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be && player instanceof ServerPlayer sp) {
            boolean crash = be.holdsCrashLoot();
            sp.openMenu(be);
            be.opened(sp, crash);
        }
        return InteractionResult.CONSUME;
    }

    /** An emptied crate goes (see {@link SupplyCrateBlockEntity#setChanged}). */
    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
            be.checkEmpty();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
                be.unpackLootTable(null);
                Containers.dropContents(level, pos, be);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(state, level, pos, newState, moving);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(SIGNAL)) {
            return;
        }
        double x = pos.getX() + 0.5D, y = pos.getY() + 0.95D, z = pos.getZ() + 0.5D;
        level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x + random.nextGaussian() * 0.1D, y,
                z + random.nextGaussian() * 0.1D, 0.0D, 0.09D, 0.0D);
        level.addParticle(RED, x + random.nextGaussian() * 0.15D, y + random.nextDouble() * 0.6D, z + random.nextGaussian() * 0.15D,
                0.0D, 0.05D, 0.0D);
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.FLAME, x, y + 0.05D, z, 0.0D, 0.03D, 0.0D);
        }
    }
}
