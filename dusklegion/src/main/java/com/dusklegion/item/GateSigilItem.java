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
 * A Gate Sigil, taken from a gate's master (one in every master's chest and vault). Used on one of your shadows, it
 * counts as a number of kills toward the shadow's next rank: the stronger the gate, the more.
 */
public class GateSigilItem extends Item {
    /** Kills' worth, by gate. */
    public static final int[] WORTH = {15, 40, 100, 200, 400};

    public GateSigilItem(Properties props) {
        super(props);
    }

    public static GateTier tier(ItemStack stack) {
        return GateTier.byIndex(stack.hasTag() ? stack.getTag().getInt("Tier") : 0);
    }

    public static ItemStack of(Item item, GateTier tier) {
        ItemStack s = new ItemStack(item);
        s.getOrCreateTag().putInt("Tier", tier.ordinal());
        return s;
    }

    public static int worth(ItemStack stack) {
        return WORTH[tier(stack).ordinal()];
    }

    @Override
    public Component getName(ItemStack stack) {
        GateTier t = tier(stack);
        return Component.translatable("item.dusklegion.gate_sigil.tier", Component.translatable("gate.dusklegion." + t.id))
                .withStyle(st -> st.withColor(t.color));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return tier(stack).ordinal() >= 3;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.dusklegion.gate_sigil.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.dusklegion.gate_sigil.worth", worth(stack)).withStyle(ChatFormatting.DARK_AQUA));
    }
}
