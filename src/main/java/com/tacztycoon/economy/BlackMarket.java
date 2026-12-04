package com.tacztycoon.economy;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The Shopkeeper's Black Market tab: a few rare offers (shop files, category "black_market") picked anew every in-game
 * day. Each can be bought once per player per day.
 */
public final class BlackMarket {
    public static final String CATEGORY = "black_market";

    private BlackMarket() {
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public static List<ShopOffer> today(MinecraftServer server) {
        List<ShopOffer> pool = new ArrayList<>(ShopRegistry.INSTANCE.blackMarketPool());
        if (pool.isEmpty()) {
            return List.of();
        }
        long seed = day(server) * 0x9E3779B97F4A7C15L ^ server.overworld().getSeed();
        Collections.shuffle(pool, new Random(seed));
        List<ShopOffer> picked = new ArrayList<>(pool.subList(0, Math.min(pool.size(), TycoonConfig.COMMON.blackMarketOffers.get())));
        picked.sort(Comparator.comparingLong(ShopOffer::priceCents));
        return picked;
    }

    static String key(ShopOffer offer) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(offer.stack().getItem())) + offer.stack().getTag() + "x" + offer.stack().getCount()
                + "@" + offer.priceCents();
    }

    private static ListTag todays(ServerPlayer player) {
        CompoundTag data = EconomyService.tycoonData(player);
        long day = day(player.server);
        if (data.getLong("BlackMarketDay") != day) {
            data.putLong("BlackMarketDay", day);
            data.put("BlackMarketBought", new ListTag());
        }
        return data.getList("BlackMarketBought", Tag.TAG_STRING);
    }

    public static boolean bought(ServerPlayer player, ShopOffer offer) {
        String k = key(offer);
        for (Tag t : todays(player)) {
            if (k.equals(t.getAsString())) {
                return true;
            }
        }
        return false;
    }

    public static void markBought(ServerPlayer player, ShopOffer offer) {
        ListTag list = todays(player);
        list.add(StringTag.valueOf(key(offer)));
        EconomyService.tycoonData(player).put("BlackMarketBought", list);
    }
}
