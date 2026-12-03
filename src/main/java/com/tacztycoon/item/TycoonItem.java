package com.tacztycoon.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

import java.util.List;

/** Plain crafting component with an optional production tier and description line. */
public class TycoonItem extends Item {
    private static final ChatFormatting[] TIER_COLORS = {
            ChatFormatting.GRAY, ChatFormatting.GOLD, ChatFormatting.YELLOW, ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE
    };

    private final int tier;
    private final boolean hasDescription;

    public TycoonItem(Properties properties, int tier, boolean hasDescription) {
        super(properties);
        this.tier = tier;
        this.hasDescription = hasDescription;
    }

    public int getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (tier > 0) {
            tooltip.add(Component.translatable("tooltip.tacztycoon.tier." + tier)
                    .withStyle(TIER_COLORS[Math.min(tier, TIER_COLORS.length - 1)]));
        }
        if (hasDescription) {
            tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
