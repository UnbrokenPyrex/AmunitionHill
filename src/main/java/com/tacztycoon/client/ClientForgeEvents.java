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

    /** Lists the Tinkers' parts fitted to a gun and what their traits do. */
    @SubscribeEvent
    public static void onGunTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!GunParts.hasParts(stack)) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.tacztycoon.tinkered_header").withStyle(ChatFormatting.GOLD));
        for (String slot : GunParts.SLOTS) {
            String mat = GunParts.installed(stack, slot);
            if (mat != null) {
                event.getToolTip().add(Component.literal("  ").append(Component.translatable("tooltip.tacztycoon.tinkered_line",
                        Component.translatable("tooltip.tacztycoon.slot." + slot), Component.translatable("material.tacztycoon." + mat)))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        for (Map.Entry<String, Integer> e : GunParts.levels(stack).entrySet()) {
            event.getToolTip().add(Component.literal("  ")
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
