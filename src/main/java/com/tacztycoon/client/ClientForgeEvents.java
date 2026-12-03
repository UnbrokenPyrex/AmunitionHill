package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Money;
import com.tacztycoon.gunmod.GunParts;
import com.tacztycoon.machine.MachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {
    }

    /** The client keeps one RecipeManager and refills it, so cached machine lookups must be dropped. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRecipesUpdated(RecipesUpdatedEvent event) {
        MachineBlockEntity.clearCaches();
    }

    private static final String[] ROMAN = {"", "I", "II", "III"};

    /** Lists what a gun was built from: quality, parts, and the traits of metal parts. */
    @SubscribeEvent
    public static void onGunTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!GunParts.hasParts(stack)) {
            return;
        }
        var tip = event.getToolTip();
        String q = GunParts.qualityName(stack);
        if (q != null) {
            tip.add(Component.translatable("tooltip.tacztycoon.quality", Component.translatable("quality.tacztycoon." + q),
                    String.format(java.util.Locale.ROOT, "x%.2f", GunParts.damageMultiplier(stack))).withStyle(ChatFormatting.GOLD));
        }
        for (String slot : GunParts.SLOTS) {
            ItemStack part = GunParts.partStack(stack, slot);
            String mat = GunParts.installed(stack, slot);
            Component name;
            if (!part.isEmpty()) {
                name = part.getCount() > 1 ? part.getHoverName().copy().append(" x" + part.getCount()) : part.getHoverName();
            } else if (mat != null) {
                name = Component.translatable("material.tacztycoon." + mat);
            } else {
                continue;
            }
            tip.add(Component.literal("  ").append(Component.translatable("tooltip.tacztycoon.tinkered_line",
                    Component.translatable("tooltip.tacztycoon.slot." + slot), name)).withStyle(ChatFormatting.GRAY));
        }
        for (Map.Entry<String, Integer> e : GunParts.levels(stack).entrySet()) {
            tip.add(Component.literal("  ")
                    .append(Component.translatable("trait.tacztycoon." + e.getKey()))
                    .append(Component.literal(" " + ROMAN[Math.min(3, e.getValue())] + ": "))
                    .append(Component.translatable("trait.tacztycoon." + e.getKey() + ".desc"))
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!TycoonConfig.CLIENT.showPriceTooltips.get()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        long unit = ClientData.prices().unitCents(stack);
        if (unit <= 0) {
            return;
        }
        long each = Math.round(unit * ClientData.saleMultiplier());
        Component line = stack.getCount() > 1
                ? Component.translatable("tooltip.tacztycoon.sell_value_stack", Money.format(each), Money.format(each * stack.getCount()))
                : Component.translatable("tooltip.tacztycoon.sell_value", Money.format(each));
        event.getToolTip().add(line.copy().withStyle(ChatFormatting.DARK_GREEN));
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientData.reset();
    }
}
