package com.tacztycoon.machine;

import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;

/** Shared block for every Tycoon machine. {@code type == null} means the Combustion Generator. */
public class MachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    @Nullable
    private final MachineType type;

    public MachineBlock(Properties properties, @Nullable MachineType type) {
        super(properties);
        this.type = type;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Nullable
    public MachineType machineType() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @SuppressWarnings("deprecation")
    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @SuppressWarnings("deprecation")
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type == null ? new GeneratorBlockEntity(pos, state) : new MachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide) {
            return null;
        }
        if (type == null) {
            return createTickerHelper(blockEntityType, ModBlockEntities.GENERATOR.get(), GeneratorBlockEntity::serverTick);
        }
        return createTickerHelper(blockEntityType, ModBlockEntities.MACHINE.get(), MachineBlockEntity::serverTick);
    }

    @SuppressWarnings("deprecation")
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof com.tacztycoon.item.GunsmithWrenchItem) {
            return InteractionResult.PASS; // the wrench turns, picks up or reports instead
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (player instanceof ServerPlayer serverPlayer) {
            if (be instanceof MachineBlockEntity machine) {
                NetworkHooks.openScreen(serverPlayer, machine, machine::writeOpenData);
            } else if (be instanceof GeneratorBlockEntity generator) {
                NetworkHooks.openScreen(serverPlayer, generator, pos);
            }
        }
        return InteractionResult.CONSUME;
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @SuppressWarnings("deprecation")
    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MachineBlockEntity machine) {
            return machine.comparatorSignal();
        }
        if (be instanceof GeneratorBlockEntity generator) {
            return generator.comparatorSignal();
        }
        return 0;
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MachineBlockEntity machine) {
                machine.dropContents(level, pos);
            } else if (be instanceof GeneratorBlockEntity generator) {
                generator.dropContents(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(net.minecraft.ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override
    public void animateTick(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
                            net.minecraft.util.RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        String id = String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this));
        // positions in model pixels for a machine facing north, rotated to the real facing
        double[] at = id.endsWith("arms_foundry") ? new double[]{12.5, 16.2, 13.5}
                : id.endsWith("combustion_generator") ? new double[]{5, 16.2, 10} : null;
        if (at == null || random.nextInt(3) != 0) {
            return;
        }
        net.minecraft.core.Direction f = state.getValue(FACING);
        double x = at[0] / 16.0 - 0.5;
        double z = at[2] / 16.0 - 0.5;
        double rx;
        double rz;
        switch (f) {
            case EAST -> { rx = -z; rz = x; }
            case SOUTH -> { rx = -x; rz = -z; }
            case WEST -> { rx = z; rz = -x; }
            default -> { rx = x; rz = z; }
        }
        level.addParticle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5 + rx, pos.getY() + at[1] / 16.0,
                pos.getZ() + 0.5 + rz, 0, 0.04, 0);
    }
}
