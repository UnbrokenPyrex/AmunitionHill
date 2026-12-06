package com.tacztycoon.hardcore;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.util.RandomSource;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Option hardcore.noReadyMadeTools: no pickaxes, axes, shovels, hoes or swords from traders or mob drops, so every
 * tool is built (Tinkers' Construct's own tools are never touched).
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class NoReadyMadeTools {

    private NoReadyMadeTools() {}

    public static boolean isReadyMadeTool(ItemStack stack) {
        if (stack.isEmpty() || "tconstruct".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
            return false;
        }
        return stack.getItem() instanceof DiggerItem || stack.getItem() instanceof SwordItem
                || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES) || stack.is(ItemTags.SWORDS);
    }

    /** A trade that is skipped (no offer) whenever it would sell a ready-made tool. */
    private record NoTools(VillagerTrades.ItemListing inner) implements VillagerTrades.ItemListing {
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            MerchantOffer offer = inner.getOffer(trader, random);
            return offer != null && isReadyMadeTool(offer.getResult()) ? null : offer;
        }
    }

    private static void wrap(List<VillagerTrades.ItemListing> listings) {
        listings.replaceAll(l -> l instanceof NoTools ? l : new NoTools(l));
    }

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (TycoonConfig.COMMON.noReadyMadeTools.get()) {
            event.getTrades().values().forEach(NoReadyMadeTools::wrap);
        }
    }

    @SubscribeEvent
    public static void onWandererTrades(WandererTradesEvent event) {
        if (TycoonConfig.COMMON.noReadyMadeTools.get()) {
            wrap(event.getGenericTrades());
            wrap(event.getRareTrades());
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (TycoonConfig.COMMON.noReadyMadeTools.get() && event.getEntity() instanceof Mob) {
            event.getDrops().removeIf(drop -> isReadyMadeTool(drop.getItem()));
        }
    }
}
