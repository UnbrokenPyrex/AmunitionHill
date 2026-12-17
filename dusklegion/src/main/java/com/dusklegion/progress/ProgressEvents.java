package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.shadow.Shadows;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class ProgressEvents {
    private ProgressEvents() {
    }

    /** Whoever earns a kill: the player who struck it, or the caller of the shadow that did (who gets 60%). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player || Shadows.isShadow(victim)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer sp) {
            Ascension.giveXp(sp, Ascension.killXp(victim));
        } else if (killer != null && Shadows.isShadow(killer)) {
            UUID owner = Shadows.owner(killer);
            ServerPlayer sp = owner == null ? null : victim.getServer().getPlayerList().getPlayer(owner);
            if (sp != null) {
                Ascension.giveXp(sp, Math.max(1L, Math.round(Ascension.killXp(victim) * 0.6D)));
            }
        }
    }

    /** Might: more damage from everything the player deals (fists, blades, arrows, bullets). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer sp && !(event.getEntity() instanceof Player)) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            event.setAmount(event.getAmount() * Progression.mightMultiplier(p));
        }
    }

    /** Mobs from spawners are worth a fifth: a mob farm is not a ladder. */
    @SubscribeEvent
    public static void onSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType() == MobSpawnType.SPAWNER) {
            event.getEntity().getPersistentData().putBoolean("dusklegion_spawner", true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp) || sp.tickCount % 20 != 0) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        float max = p.maxUmbra();
        if (p.umbra < max) {
            p.umbra = Math.min(max, p.umbra + Progression.umbraRegen(p));
            Ascension.sync(sp);
        } else if (sp.tickCount % 200 == 0) {
            Ascension.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            Ascension.applyStats(sp, p);
            Ascension.sync(sp);
            Ascension.syncLegion(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            Ascension.applyStats(sp, p);
            sp.setHealth(sp.getMaxHealth());
            Ascension.sync(sp);
        }
    }
}
