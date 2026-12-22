package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Money;
import com.tacztycoon.gunmod.GunParts;
import com.tacztycoon.machine.MachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraft.network.chat.Style;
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

    /** Lists what a gun was built from: quality, parts, and the traits of metal parts. */
    @SubscribeEvent
    public static void onGunTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!GunParts.hasTraits(stack)) {
            return;
        }
        var tip = event.getToolTip();
        Map.Entry<String, Integer> built = GunParts.intrinsic(stack);
        if (built != null) {
            tip.add(Component.translatable("tooltip.tacztycoon.built_in", Component.translatable("trait.tacztycoon." + built.getKey()),
                    GunParts.roman(built.getValue())).withStyle(Style.EMPTY.withColor(GunParts.traitColor(built.getKey()))));
        }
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
                    .append(Component.translatable("trait.tacztycoon." + e.getKey())
                            .withStyle(Style.EMPTY.withColor(GunParts.traitColor(e.getKey()))))
                    .append(Component.literal(" " + GunParts.roman(e.getValue()) + ": ").withStyle(ChatFormatting.YELLOW))
                    .append(Component.translatable("trait.tacztycoon." + e.getKey() + ".desc").withStyle(ChatFormatting.YELLOW)));
        }
    }

    /**
     * Long descriptions (traits, machines, items) wrap at a readable width instead of stretching the tooltip across the
     * screen.
     */
    @SubscribeEvent
    public static void onGatherTooltip(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        boolean ours = id != null && TaczTycoon.MODID.equals(id.getNamespace());
        if (ours || GunParts.hasTraits(stack)) {
            int width = Math.min(TOOLTIP_WIDTH, Math.max(120, event.getScreenWidth() / 2));
            if (event.getMaxWidth() <= 0 || event.getMaxWidth() > width) {
                event.setMaxWidth(width);
            }
        }
    }

    private static final int TOOLTIP_WIDTH = 230;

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
        if (com.tacztycoon.economy.MarketDemand.inDemand(stack)) {
            event.getToolTip().add(Component.translatable("tooltip.tacztycoon.in_demand",
                    Math.round(com.tacztycoon.economy.MarketDemand.bonus() * 100.0D)).withStyle(ChatFormatting.GOLD));
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientData.reset();
    }
}
