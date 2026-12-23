package com.dusklegion.item;

import com.dusklegion.gate.GateTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A mana core: what is left of the gate's dead when they fall, one kind per gate. The traders pay well for them (the
 * Tycoon market buys them, and traders order them), and they go into gate-forged things.
 */
public class ManaCoreItem extends Item {
    public final GateTier tier;

    public ManaCoreItem(GateTier tier, Properties props) {
        super(props);
        this.tier = tier;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.tier.ordinal() >= 3;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.mana_core.tip", Component.translatable("gate.dusklegion." + this.tier.id))
                .withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.dusklegion.mana_core.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
