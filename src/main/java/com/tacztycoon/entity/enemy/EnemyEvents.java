package com.tacztycoon.entity.enemy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class EnemyEvents {
    private EnemyEvents() {
    }

    /** The undead don't shoot each other (stray rounds still stop on them). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof TycoonEnemy && event.getSource().getEntity() instanceof TycoonEnemy) {
            event.setCanceled(true);
        }
    }

    /** Their bullets are toned down (config) and the elemental troopers' rounds burn or chill. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        DamageSource src = event.getSource();
        if (src.getEntity() instanceof com.tacztycoon.turret.SentryGunner && src.getDirectEntity() != src.getEntity()) {
            event.setAmount((float) (event.getAmount() * TycoonConfig.COMMON.turretDamage.get()));
        }
        if (src.getEntity() instanceof TycoonEnemy mob && src.getDirectEntity() != null && src.getDirectEntity() != mob) {
            event.setAmount((float) (event.getAmount() * TycoonConfig.COMMON.enemyGunDamage.get()));
            mob.onHit(event.getEntity(), event.getAmount());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        // Sentry Turret kills: counted on the turret; armed undead pay their owner part of the bounty
        if (event.getSource().getEntity() instanceof com.tacztycoon.turret.SentryGunner gunner && !event.getEntity().level().isClientSide) {
            com.tacztycoon.turret.SentryTurretBlockEntity turret = gunner.turret();
            if (turret != null) {
                turret.onKill(event.getEntity());
                if (event.getEntity() instanceof TycoonEnemy mob && turret.owner() != null) {
                    net.minecraft.server.MinecraftServer server = mob.getServer();
                    boolean full = com.tacztycoon.economy.Bank.get(server).perk(turret.owner(), com.tacztycoon.economy.Licenses.DEFENCE) > 0;
                    double rate = full ? 1.0D : TycoonConfig.COMMON.turretBountyRate.get();
                    double licence = com.tacztycoon.economy.Bank.get(server).perk(turret.owner(), com.tacztycoon.economy.Licenses.BOUNTY) > 0 ? 1.5D : 1.0D;
                    long cents = Money.toCents(mob.kind().bounty * TycoonConfig.COMMON.enemyBountyMultiplier.get() * rate * licence);
                    if (cents > 0) {
                        EconomyService.payForGoods(server, turret.owner(), cents, 1.0D, com.tacztycoon.economy.IncomeLog.Source.BOUNTIES);
                        ServerPlayer owner = server.getPlayerList().getPlayer(turret.owner());
                        if (owner != null) {
                            EconomyService.sync(owner);
                        }
                    }
                }
            }
            return;
        }
        if (!(event.getEntity() instanceof TycoonEnemy mob)) {
            return;
        }
        if (mob.getPersistentData().contains("dusklegion_shadow")) {
            return; // a player's own shadow falling pays nobody
        }
        // a Dusk Legion shadow's kill pays its caller (at the legion rate, like a turret's)
        ServerPlayer caller = event.getSource().getEntity() == null ? null : com.tacztycoon.api.TycoonApi.shadowOwner(event.getSource().getEntity());
        if (caller != null) {
            double rate = TycoonConfig.COMMON.legionBountyRate.get();
            double licence = com.tacztycoon.economy.Bank.get(caller.server).perk(caller.getUUID(), com.tacztycoon.economy.Licenses.BOUNTY) > 0 ? 1.5D : 1.0D;
            long cents = Money.toCents(mob.kind().bounty * TycoonConfig.COMMON.enemyBountyMultiplier.get() * rate * licence);
            if (cents > 0) {
                long paid = EconomyService.payForGoods(caller.server, caller.getUUID(), cents, 1.0D, com.tacztycoon.economy.IncomeLog.Source.BOUNTIES);
                if (paid > 0) {
                    caller.displayClientMessage(Component.translatable("message.tacztycoon.legion_bounty", mob.getDisplayName(), Money.format(paid))
                            .withStyle(ChatFormatting.GOLD), true);
                    EconomyService.sync(caller);
                    if (legionLogged++ < 5) {
                        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: a shadow of {} kills a {}; {} paid", caller.getScoreboardName(),
                                mob.kind().id, Money.format(paid));
                    }
                }
            }
            return;
        }
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer p ? p
                : mob.getKillCredit() instanceof ServerPlayer p2 ? p2 : null;
        double mult = TycoonConfig.COMMON.enemyBountyMultiplier.get();
        if (killer == null || mult <= 0) {
            return;
        }
        if (com.tacztycoon.economy.Bank.get(killer.server).perk(killer.getUUID(), com.tacztycoon.economy.Licenses.BOUNTY) > 0) {
            mult *= 1.5D;
        }
        long paid = EconomyService.payForGoods(killer.server, killer.getUUID(), Money.toCents(mob.kind().bounty * mult), 1.0D,
                com.tacztycoon.economy.IncomeLog.Source.BOUNTIES);
        if (paid > 0) {
            killer.displayClientMessage(Component.translatable("message.tacztycoon.enemy_bounty",
                    mob.getDisplayName(), Money.format(paid)).withStyle(ChatFormatting.GOLD), true);
            EconomyService.sync(killer);
        }
    }

    private static int legionLogged;

    /** No sleeping through a horde night. */
    @SubscribeEvent
    public static void onSleep(PlayerSleepInBedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || event.getResultStatus() != null) {
            return;
        }
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        long time = player.level().getDayTime();
        long day = time / 24000L;
        if (every > 0 && player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && day >= 1
                && (day + 1) % every == 0 && time % 24000L >= 11000L) {
            event.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.tacztycoon.no_sleep_horde").withStyle(ChatFormatting.RED), true);
        } else if (player instanceof ServerPlayer sp && com.tacztycoon.wave.WaveManager.waveOf(sp) != null) {
            event.setResult(Player.BedSleepingProblem.NOT_SAFE);
        }
    }
}
