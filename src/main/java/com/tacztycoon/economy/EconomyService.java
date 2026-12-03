package com.tacztycoon.economy;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.BalanceSyncPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** All money movement goes through here so ranks, multipliers and client sync stay consistent. */
public final class EconomyService {
    private EconomyService() {
    }

    public static void onLogin(ServerPlayer player) {
        Bank bank = Bank.get(player.server);
        if (!bank.has(player.getUUID())) {
            long start = Money.toCents(TycoonConfig.COMMON.startingBalance.get());
            bank.account(player.getUUID());
            bank.deposit(player.getUUID(), start, false);
            player.sendSystemMessage(Component.translatable("message.tacztycoon.welcome", Money.format(start))
                    .withStyle(ChatFormatting.GOLD));
        }
        sync(player);
    }

    public static double saleMultiplier(int rank) {
        return TycoonConfig.COMMON.sellMultiplier.get() * (1.0D + TycoonConfig.COMMON.rankBonusPerRank.get() * rank);
    }

    /**
     * Pays {@code owner} for goods worth {@code baseCents} (list price, before rank bonus).
     * Works for offline owners. Returns what was actually paid.
     */
    public static long payForGoods(MinecraftServer server, UUID owner, long baseCents, double extraRate) {
        if (baseCents <= 0) {
            return 0L;
        }
        Bank bank = Bank.get(server);
        Bank.Account account = bank.account(owner);
        int rankBefore = Ranks.rankFor(account.lifetime);
        long paid = Math.max(0L, Math.round(baseCents * saleMultiplier(rankBefore) * extraRate));
        bank.deposit(owner, paid, true);
        int rankAfter = Ranks.rankFor(account.lifetime);
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        if (online != null && rankAfter > rankBefore) {
            announceRankUp(online, rankAfter);
        }
        return paid;
    }

    public static void sellFromMenu(ServerPlayer player, long baseCents, int itemCount) {
        long paid = payForGoods(player.server, player.getUUID(), baseCents, 1.0D);
        player.displayClientMessage(Component.translatable("message.tacztycoon.sold", itemCount, Money.format(paid))
                .withStyle(ChatFormatting.GREEN), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.3F);
        sync(player);
    }

    public static boolean buy(ServerPlayer player, ShopOffer offer, int times) {
        times = Mth.clamp(times, 1, 64);
        Bank bank = Bank.get(player.server);
        Bank.Account account = bank.account(player.getUUID());
        int rank = Ranks.rankFor(account.lifetime);
        if (rank < offer.minRank()) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.rank_locked", Ranks.name(offer.minRank()))
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        long total = offer.priceCents() * times;
        if (!bank.withdraw(player.getUUID(), total)) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.not_enough_money", Money.format(total))
                    .withStyle(ChatFormatting.RED), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6F, 1.0F);
            return false;
        }
        for (int i = 0; i < times; i++) {
            ItemStack give = offer.stack().copy();
            if (!player.getInventory().add(give) && !give.isEmpty()) {
                player.drop(give, false);
            }
        }
        player.displayClientMessage(Component.translatable("message.tacztycoon.bought",
                offer.stack().getCount() * times, offer.stack().getHoverName(), Money.format(total)).withStyle(ChatFormatting.GREEN), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.5F, 1.2F);
        sync(player);
        return true;
    }

    public static void sync(ServerPlayer player) {
        Bank.Account account = Bank.get(player.server).account(player.getUUID());
        int rank = Ranks.rankFor(account.lifetime);
        TycoonNetwork.sendTo(player, new BalanceSyncPacket(account.balance, account.lifetime, rank,
                Ranks.nextThresholdCents(rank), saleMultiplier(rank)));
    }

    private static void announceRankUp(ServerPlayer player, int rank) {
        player.sendSystemMessage(Component.translatable("message.tacztycoon.rank_up", Ranks.name(rank))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.connection.send(new ClientboundSetTitleTextPacket(Ranks.name(rank).copy().withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.tacztycoon.rank_up", Ranks.name(rank))
                .withStyle(ChatFormatting.YELLOW)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.0F);
    }
}
