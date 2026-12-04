package com.tacztycoon.block;

import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.market.MarketMenu;
import com.tacztycoon.orders.OrderBoardMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** The Order Board (delivery orders) and the Trading Post (the player market). */
public class TradeBlock extends Block {
    public enum Kind { ORDER_BOARD, TRADING_POST }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape BOARD = Block.box(1, 0, 6, 15, 16, 10);
    private static final VoxelShape POST_NS = Block.box(0, 0, 2.5, 16, 10, 14.5);
    private static final VoxelShape POST_EW = Block.box(1.5, 0, 0, 13.5, 10, 16);
    private final Kind kind;

    public TradeBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = state.getValue(FACING);
        if (kind == Kind.TRADING_POST) {
            return f.getAxis() == Direction.Axis.X ? POST_EW : POST_NS;
        }
        return f.getAxis() == Direction.Axis.X ? Block.box(6, 0, 1, 10, 16, 15) : BOARD;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof com.tacztycoon.item.GunsmithWrenchItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) {
            ItemStack held = sp.getItemInHand(hand);
            if (kind == Kind.TRADING_POST && sp.isSecondaryUseActive() && !held.isEmpty()) {
                // suggest a listing price: 1.5x what the Arms Dealer would pay, or $10 a piece
                long unit = PriceTable.server().unitCents(held);
                long price = Math.max(1000L, Math.round(Math.max(unit, 1000L) * 1.5D)) * held.getCount();
                String dollars = String.format(Locale.ROOT, "%.2f", price / 100.0D);
                String cmd = "/tycoon market sell " + dollars;
                sp.sendSystemMessage(Component.translatable("message.tacztycoon.market_suggest", com.tacztycoon.compat.TaczCompat.chatName(held), Money.format(price))
                        .withStyle(st -> st.withColor(ChatFormatting.AQUA)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, cmd))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(cmd)))));
                return InteractionResult.CONSUME;
            }
            if (kind == Kind.ORDER_BOARD) {
                OrderBoardMenu.open(sp);
            } else {
                MarketMenu.open(sp);
            }
        }
        return InteractionResult.CONSUME;
    }
}
