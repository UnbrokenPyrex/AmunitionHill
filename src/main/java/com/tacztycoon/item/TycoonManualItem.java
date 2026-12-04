package com.tacztycoon.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/** The Tycoon Field Manual: the in-game guide to everything in the mod. */
public class TycoonManualItem extends Item {
    public TycoonManualItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            // a manual can be bookmarked at a chapter: {Chapter:"multiblocks"}
            ItemStack stack = player.getItemInHand(hand);
            String chapter = stack.hasTag() && stack.getTag().contains("Chapter") ? stack.getTag().getString("Chapter") : null;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.screen.ManualScreen.open(chapter));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.tacztycoon.tycoon_manual.desc").withStyle(ChatFormatting.GRAY));
    }
}
