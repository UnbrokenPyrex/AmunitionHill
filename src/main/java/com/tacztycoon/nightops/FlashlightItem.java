package com.tacztycoon.nightops;

import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** A weapon light: right-click to switch it on; while on (in either hand) it lights up what it points at. */
public class FlashlightItem extends Item {
    public FlashlightItem(Properties properties) {
        super(properties);
    }

    public static boolean isOn(ItemStack stack) {
        return stack.getItem() instanceof FlashlightItem && stack.hasTag() && stack.getTag().getBoolean("On");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean on = !isOn(stack);
        stack.getOrCreateTag().putBoolean("On", on);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.FLASHLIGHT_CLICK.get(), SoundSource.PLAYERS, 0.8F,
                on ? 1.2F : 0.9F);
        if (!level.isClientSide && !on) {
            Flashlights.clear(player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isOn(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tacztycoon.tactical_flashlight.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(isOn(stack) ? "tooltip.tacztycoon.flashlight_on" : "tooltip.tacztycoon.flashlight_off")
                .withStyle(isOn(stack) ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
    }
}
