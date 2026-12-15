package com.tacztycoon.support;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** One UAV recon flight: right-click and every hostile around you glows through walls for half a minute. */
public class UavUplinkItem extends Item {
    public UavUplinkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!TycoonConfig.COMMON.supportEnabled.get()) {
            player.displayClientMessage(Component.translatable("support.tacztycoon.disabled").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        FireSupport.uav((ServerPlayer) player);
        player.getCooldowns().addCooldown(this, 20 * 20);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tacztycoon.uav_uplink.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.tacztycoon.uav_uplink", TycoonConfig.COMMON.uavRadius.get(),
                TycoonConfig.COMMON.uavSeconds.get()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
