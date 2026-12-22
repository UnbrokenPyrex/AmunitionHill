package com.tacztycoon.economy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.DemandPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Market demand: each day the Arms Dealer wants a few guns more than the rest and pays extra for them (+50% by default),
 * at the counter and through a Shipping Crate. The day's picks follow from the world seed and the day, so everyone sees
 * the same list; it changes at dawn. Shown beside the Arms Dealer's screen and in the gun's tooltip.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class MarketDemand {
    /** Today's guns (both sides: the server works it out, clients are told). */
    private static volatile List<String> hot = List.of();
    private static volatile double bonus;
    private static long day = Long.MIN_VALUE;
    private static int clock;

    private MarketDemand() {
    }

    public static List<String> hot() {
        return hot;
    }

    public static double bonus() {
        return bonus;
    }

    /** The extra multiplier for this stack (1.0 unless it is a gun in demand). */
    public static double multiplier(ItemStack stack) {
        if (hot.isEmpty() || !TaczCompat.isGun(stack)) {
            return 1.0D;
        }
        ResourceLocation id = TaczCompat.gunId(stack);
        return id != null && hot.contains(id.toString()) ? 1.0D + bonus : 1.0D;
    }

    public static boolean inDemand(ItemStack stack) {
        return multiplier(stack) > 1.0D;
    }

    /** Set on the client by {@link DemandPacket}. */
    public static void set(List<String> guns, double extra) {
        hot = List.copyOf(guns);
        bonus = extra;
    }

    /** Works out a day's guns from the priced guns, the seed and the day. */
    static List<String> pick(long seed, long d) {
        int n = TycoonConfig.COMMON.demandGuns.get();
        List<String> guns = new ArrayList<>();
        for (PriceEntry e : PriceTable.server().entries()) {
            CompoundTag t = e.nbt();
            if (t != null && t.contains("GunId") && e.cents() > 0) {
                String id = t.getString("GunId");
                if (!guns.contains(id) && TaczCompat.gunExists(new ResourceLocation(id))) {
                    guns.add(id);
                }
            }
        }
        guns.sort(String::compareTo);
        List<String> out = new ArrayList<>();
        Random r = new Random(seed * 31L + d * 0x9E3779B97F4A7C15L);
        while (out.size() < n && !guns.isEmpty()) {
            out.add(guns.remove(r.nextInt(guns.size())));
        }
        return out;
    }

    private static void refresh(MinecraftServer server, boolean announce) {
        long d = server.overworld().getDayTime() / 24000L;
        day = d;
        set(pick(server.overworld().getSeed(), d), TycoonConfig.COMMON.demandBonus.get());
        TaczTycoon.LOGGER.info("TaCZ Tycoon market demand for day {}: {} (+{}%)", d, hot, Math.round(bonus * 100.0D));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p);
        }
    }

    public static void send(ServerPlayer p) {
        TycoonNetwork.sendTo(p, new DemandPacket(hot, bonus));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++clock % 100 != 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        long d = server.overworld().getDayTime() / 24000L;
        if (d != day) {
            refresh(server, day != Long.MIN_VALUE);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            if (day == Long.MIN_VALUE) {
                refresh(p.server, false);
            } else {
                send(p);
            }
        }
    }

    /** After /reload the priced guns may have changed. */
    public static void reloaded(MinecraftServer server) {
        if (day != Long.MIN_VALUE) {
            refresh(server, false);
        }
    }
}
