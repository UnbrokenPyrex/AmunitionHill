package com.tacztycoon.economy;

import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.BalanceSyncPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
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

/** All money movement goes through here so ranks, multipliers, companies and client sync stay consistent. */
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

    /** What a sale pays per dollar of list price: config x rank bonus x prestige x Sales Licenses. */
    public static double saleMultiplier(Bank.Account account) {
        int rank = Ranks.rankFor(account.lifetime);
        return TycoonConfig.COMMON.sellMultiplier.get()
                * (1.0D + TycoonConfig.COMMON.rankBonusPerRank.get() * rank)
                * (1.0D + TycoonConfig.COMMON.prestigeBonus.get() * account.prestige)
                * (1.0D + Licenses.SALES_BONUS * account.perk(Licenses.SALES));
    }

    /**
     * Pays {@code owner} for goods worth {@code baseCents} (list price, before bonuses). Works for offline owners.
     * A company's payroll share goes to the company. Returns what was paid in total.
     */
    public static long payForGoods(MinecraftServer server, UUID owner, long baseCents, double extraRate) {
        return payForGoods(server, owner, baseCents, extraRate, IncomeLog.Source.OTHER);
    }

    public static long payForGoods(MinecraftServer server, UUID owner, long baseCents, double extraRate, IncomeLog.Source source) {
        if (baseCents <= 0) {
            return 0L;
        }
        Bank bank = Bank.get(server);
        Bank.Account account = bank.account(owner);
        int rankBefore = Ranks.rankFor(account.lifetime);
        long paid = Math.max(0L, Math.round(baseCents * saleMultiplier(account) * extraRate));
        long toCompany = 0L;
        Companies companies = Companies.get(server);
        Companies.Company company = companies.of(owner);
        if (company != null && company.share > 0) {
            toCompany = paid * company.share / 100L;
            company.balance = Money.safeAdd(company.balance, toCompany);
            company.earned = Money.safeAdd(company.earned, toCompany);
            companies.changed(company);
        }
        bank.deposit(owner, paid - toCompany, true);
        bank.addLifetime(owner, toCompany);
        IncomeLog.record(server, owner, source, paid);
        int rankAfter = Ranks.rankFor(account.lifetime);
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        if (online != null && rankAfter > rankBefore) {
            announceRankUp(online, rankAfter);
        }
        return paid;
    }

    public static void sellFromMenu(ServerPlayer player, long baseCents, int itemCount) {
        long paid = payForGoods(player.server, player.getUUID(), baseCents, 1.0D, IncomeLog.Source.SALES);
        player.displayClientMessage(Component.translatable("message.tacztycoon.sold", itemCount, Money.format(paid))
                .withStyle(ChatFormatting.GREEN), true);
        player.level().playSound(null, player.blockPosition(), ModSounds.SALE.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        TycoonTrigger.fire(player, "sell", paid);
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
        boolean blackMarket = BlackMarket.CATEGORY.equals(offer.category());
        if (blackMarket) {
            times = 1;
            if (BlackMarket.bought(player, offer)) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.black_market_sold_out").withStyle(ChatFormatting.RED), true);
                return false;
            }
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
        if (blackMarket) {
            BlackMarket.markBought(player, offer);
            TycoonTrigger.fire(player, "black_market");
        }
        player.displayClientMessage(Component.translatable("message.tacztycoon.bought",
                offer.stack().getCount() * times, com.tacztycoon.compat.TaczCompat.chatName(offer.stack()), Money.format(total)).withStyle(ChatFormatting.GREEN), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.5F, 1.2F);
        sync(player);
        return true;
    }

    public static void sync(ServerPlayer player) {
        Bank.Account account = Bank.get(player.server).account(player.getUUID());
        int rank = Ranks.rankFor(account.lifetime);
        Companies.Company company = Companies.get(player.server).of(player.getUUID());
        TycoonNetwork.sendTo(player, new BalanceSyncPacket(account.balance, account.lifetime, rank,
                Ranks.nextThresholdCents(rank), saleMultiplier(account), account.prestige,
                company == null ? "" : company.name, company == null ? 0L : company.balance));
        TycoonTrigger.fire(player, "balance", account.balance / 100L);
        TycoonTrigger.fire(player, "lifetime", account.lifetime / 100L);
        TycoonTrigger.fire(player, "rank", rank);
        TycoonTrigger.fire(player, "prestige", account.prestige);
    }

    /** Re-sends the account to every online member of a company (after its balance changed). */
    public static void syncCompany(MinecraftServer server, Companies.Company company) {
        for (UUID m : company.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m);
            if (p != null) {
                sync(p);
            }
        }
    }

    public static long prestigeCost(int level) {
        return Money.toCents(TycoonConfig.COMMON.prestigeCost.get()) * (level + 1L);
    }

    /** Top rank and enough cash: trade both for a permanent sales bonus. Returns a problem, or null when done. */
    public static Component prestige(ServerPlayer player, boolean confirm) {
        Bank bank = Bank.get(player.server);
        Bank.Account a = bank.account(player.getUUID());
        int rank = Ranks.rankFor(a.lifetime);
        long cost = prestigeCost(a.prestige);
        int pct = (int) Math.round(TycoonConfig.COMMON.prestigeBonus.get() * 100.0D);
        if (rank < Ranks.count() - 1) {
            return Component.translatable("message.tacztycoon.prestige_rank", Ranks.name(Ranks.count() - 1));
        }
        if (a.balance < cost) {
            return Component.translatable("message.tacztycoon.prestige_money", Money.format(cost));
        }
        if (!confirm) {
            return Component.translatable("message.tacztycoon.prestige_confirm", a.prestige + 1, pct * (a.prestige + 1), Money.format(cost));
        }
        a.balance = 0L;
        a.lifetime = 0L;
        a.prestige++;
        bank.setDirty();
        Component stars = Component.literal("★".repeat(Math.min(10, a.prestige))).withStyle(ChatFormatting.GOLD);
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("message.tacztycoon.prestige_done",
                player.getDisplayName(), a.prestige, stars).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        player.connection.send(new ClientboundSetTitleTextPacket(stars));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.tacztycoon.prestige_title", a.prestige, pct * a.prestige)
                .withStyle(ChatFormatting.LIGHT_PURPLE)));
        player.level().playSound(null, player.blockPosition(), ModSounds.PRESTIGE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        sync(player);
        return null;
    }

    private static void announceRankUp(ServerPlayer player, int rank) {
        player.sendSystemMessage(Component.translatable("message.tacztycoon.rank_up", Ranks.name(rank))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.connection.send(new ClientboundSetTitleTextPacket(Ranks.name(rank).copy().withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.tacztycoon.rank_up", Ranks.name(rank))
                .withStyle(ChatFormatting.YELLOW)));
        player.level().playSound(null, player.blockPosition(), ModSounds.RANK_UP.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Players' own small bits of saved state (black market purchases). */
    public static CompoundTag tycoonData(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData();
        if (!persisted.contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)) {
            persisted.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        CompoundTag root = persisted.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (!root.contains("tacztycoon")) {
            root.put("tacztycoon", new CompoundTag());
        }
        return root.getCompound("tacztycoon");
    }
}
