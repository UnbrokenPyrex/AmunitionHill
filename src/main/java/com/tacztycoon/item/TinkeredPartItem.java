package com.tacztycoon.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A gun part made of a metal with a trait: a Tinkers' Construct metal, another mod's metal (copper, osmium, brass ...),
 * Chlorophyte or an element. Fit it to a TaCZ gun to give the gun the metal's trait.
 */
public class TinkeredPartItem extends Item {
    private final String material;
    private final String slot;

    public TinkeredPartItem(Properties properties, String material, String slot) {
        super(properties);
        this.material = material;
        this.slot = slot;
    }

    public String material() {
        return material;
    }

    public String slot() {
        return slot;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tacztycoon.part_slot", Component.translatable("tooltip.tacztycoon.slot." + slot))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("trait.tacztycoon." + material).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GOLD))
                .append(Component.translatable("trait.tacztycoon." + material + ".desc").withStyle(ChatFormatting.YELLOW)));
        tooltip.add(Component.translatable("tooltip.tacztycoon.part_apply").withStyle(ChatFormatting.DARK_GRAY));
    }
}
