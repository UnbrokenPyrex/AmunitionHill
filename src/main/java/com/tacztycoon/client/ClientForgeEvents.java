package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Money;
import com.tacztycoon.machine.MachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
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
