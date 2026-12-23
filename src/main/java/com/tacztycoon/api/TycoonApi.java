package com.tacztycoon.api;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.IncomeLog;
import com.tacztycoon.economy.Licenses;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * What other mods (Dusk Legion, by name, without depending on this one) call to work with the Tycoon economy. Every
 * method is static and takes only Minecraft and Java types, so it can be called by reflection.
 */
public final class TycoonApi {
    private TycoonApi() {
    }

    /**
     * Pay a bounty into a player's account: counted as bounty income (the Bounty license's half again applies), shown
     * on screen with what it was for. Returns what was paid, in cents.
     */
    public static long payBounty(ServerPlayer player, double dollars, String reason) {
        double mult = Bank.get(player.server).perk(player.getUUID(), Licenses.BOUNTY) > 0 ? 1.5D : 1.0D;
        long paid = EconomyService.payForGoods(player.server, player.getUUID(), Money.toCents(dollars * mult), 1.0D, IncomeLog.Source.BOUNTIES);
        if (paid > 0) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.api_bounty", Money.format(paid), reason)
                    .withStyle(ChatFormatting.GOLD), false);
            EconomyService.sync(player);
            TaczTycoon.LOGGER.info("TaCZ Tycoon: paid {} a bounty of {} ({})", player.getScoreboardName(), Money.format(paid), reason);
        }
        return paid;
    }

    /** The player's Tycoon rank (0 is the first), by lifetime earnings. */
    public static int rank(ServerPlayer player) {
        return Ranks.rankFor(Bank.get(player.server).account(player.getUUID()).lifetime);
    }

    /** The player's balance, in cents. */
    public static long balance(ServerPlayer player) {
        return Bank.get(player.server).account(player.getUUID()).balance;
    }
}
