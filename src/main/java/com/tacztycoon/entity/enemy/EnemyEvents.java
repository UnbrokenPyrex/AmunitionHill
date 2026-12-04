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
        if (src.getEntity() instanceof TycoonEnemy mob && src.getDirectEntity() != null && src.getDirectEntity() != mob) {
            event.setAmount((float) (event.getAmount() * TycoonConfig.COMMON.enemyGunDamage.get()));
            mob.onHit(event.getEntity(), event.getAmount());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TycoonEnemy mob)) {
            return;
        }
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer p ? p
                : mob.getKillCredit() instanceof ServerPlayer p2 ? p2 : null;
        double mult = TycoonConfig.COMMON.enemyBountyMultiplier.get();
        if (killer == null || mult <= 0) {
            return;
        }
        long paid = EconomyService.payForGoods(killer.server, killer.getUUID(), Money.toCents(mob.kind().bounty * mult), 1.0D);
        if (paid > 0) {
            killer.displayClientMessage(Component.translatable("message.tacztycoon.enemy_bounty",
                    mob.getDisplayName(), Money.format(paid)).withStyle(ChatFormatting.GOLD), true);
            EconomyService.sync(killer);
        }
    }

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
