package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.network.ShadowInfoPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Keeps shadows on their side: AI on load, friendly fire, targets, deaths, kills and ranks, and the caller's comings and goings. */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class ShadowEvents {
    private static int killLog;

    private ShadowEvents() {
    }

    /** Goals are not saved: a shadow gets its shadow AI back each time it is loaded; hostiles learn to fight shadows. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (Shadows.isShadow(mob)) {
            Shadows.adopt(mob);
            LegionRecord r = Legion.recordOf(mob);
            if (Shadows.profileOf(mob) != null && (r == null || r.entity == null || !r.entity.equals(mob.getUUID()))) {
                // its caller released it, or a stale copy came back with an old chunk after it was summoned again: it fades
                event.setCanceled(true);
            }
        } else if (mob instanceof Enemy) {
            mob.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, Mob.class, 10, true, false, Shadows::isShadow));
        }
    }

    /** A shadow never takes its own side (or a player, a villager, a pet) as a target, whoever tells it to. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (Shadows.isShadow(event.getEntity()) && event.getNewTarget() != null && !Shadows.mayAttack(event.getEntity(), event.getNewTarget())) {
            event.setCanceled(true);
        }
    }

    /** No friendly fire: shadows and their caller never hurt each other (bullets and blasts included). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        Entity attacker = event.getSource().getEntity();
        LivingEntity victim = event.getEntity();
        if (Shadows.isShadow(victim) && unharmedBy(event.getSource())) {
            event.setCanceled(true);
            return;
        }
        if (attacker == null || attacker == victim) {
            return;
        }
        if (Shadows.isShadow(attacker) && !Shadows.mayAttack(attacker, victim)) {
            event.setCanceled(true);
        } else if (attacker instanceof Player && Shadows.isShadow(victim) && Shadows.allied(attacker, victim)) {
            event.setCanceled(true);
        }
    }

    /** A shadow is ash and will: water, air, falls, fire, cold and hunger do nothing to it, whatever it was in life. */
    private static boolean unharmedBy(net.minecraft.world.damagesource.DamageSource src) {
        return src.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || src.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || src.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING)
                || src.is(net.minecraft.world.damagesource.DamageTypes.DRY_OUT) || src.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || src.is(net.minecraft.world.damagesource.DamageTypes.STARVE) || src.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                || src.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH) || src.is(net.minecraft.world.damagesource.DamageTypes.CACTUS);
    }

    /** Shadows hit harder with rank and their caller's Dominion. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && Shadows.isShadow(attacker)) {
            event.setAmount(event.getAmount() * Shadows.multiplier(attacker));
        }
    }

    /** A shadow's blasts (a bound creeper, a ghast's fireball) break no blocks and spare its side. */
    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate event) {
        Entity src = event.getExplosion().getIndirectSourceEntity();
        Entity direct = event.getExplosion().getDirectSourceEntity();
        Entity shadow = Shadows.isShadow(src) ? src : Shadows.isShadow(direct) ? direct : null;
        if (shadow == null) {
            return;
        }
        if (!DLConfig.COMMON.shadowExplosionsBreakBlocks.get()) {
            event.getAffectedBlocks().clear();
        }
        event.getAffectedEntities().removeIf(e -> e instanceof LivingEntity le && !Shadows.mayAttack(shadow, le) && e != shadow);
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || !Shadows.isShadow(e) || !(e instanceof Mob mob)) {
            return;
        }
        // the sun does not burn a shadow
        if (mob.isOnFire() && !mob.isInLava()) {
            mob.clearFire();
        }
        if (mob.tickCount % 20 != 0) {
            return;
        }
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        // out of the fight it knits back together
        if (mob.getTarget() == null && mob.getHealth() < mob.getMaxHealth() && mob.tickCount - mob.getLastHurtByMobTimestamp() > 100) {
            mob.heal(Math.max(0.5F, mob.getMaxHealth() * 0.02F));
        }
        if (owner == null || owner.level() != mob.level()) {
            return;
        }
        // creatures with no path finding (slimes, ghasts, phantoms, bats) catch up by stepping through the dark
        if (!(mob instanceof net.minecraft.world.entity.PathfinderMob) && mob.getTarget() == null && mob.distanceToSqr(owner) > 24.0D * 24.0D) {
            ShadowFollowGoal.teleportNear(mob, owner);
        }
        // brain-driven creatures (piglins, hoglins, wardens): keep their memories on our side
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            LivingEntity t = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
            if (t != null && !Shadows.mayAttack(mob, t)) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
            if (mob.getBrain().checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED)) {
                mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
            }
            if (mob.getTarget() == null && mob.distanceToSqr(owner) > 6.0D * 6.0D
                    && mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED)) {
                mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(owner, 1.2F, 3));
            }
            if (mob.distanceToSqr(owner) > 30.0D * 30.0D && mob.getTarget() == null) {
                ShadowFollowGoal.teleportNear(mob, owner);
            }
        }
    }

    /** A shadow struck down goes back to its legion to re-form; its kills raise its rank. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (killer != null && Shadows.isShadow(killer) && !Shadows.isShadow(dead)) {
            credit(killer, dead);
        }
        if (!Shadows.isShadow(dead)) {
            return;
        }
        LegionRecord r = Legion.recordOf(dead);
        Legion.puff(dead, false);
        if (r != null) {
            r.deployed = false;
            r.entity = null;
            r.restUntil = dead.getServer().overworld().getGameTime() + DLConfig.COMMON.restSeconds.get() * 20L;
            DuskData.dirty(dead.getServer());
            ServerPlayer owner = Shadows.ownerPlayer(dead);
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("message.dusklegion.shadow_down", r.name, DLConfig.COMMON.restSeconds.get())
                        .withStyle(ChatFormatting.DARK_GRAY), true);
                Ascension.sync(owner);
                Ascension.syncLegion(owner);
            }
        }
        if (killLog++ < 12) {
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} was struck down and returns to its legion", dead.getType().getDescriptionId());
        }
    }

    private static void credit(Entity shadow, LivingEntity victim) {
        LegionRecord r = Legion.recordOf(shadow);
        if (killLog++ < 20) {
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} killed a {}", shadow.getType().getDescriptionId(), victim.getType().getDescriptionId());
        }
        if (r == null) {
            return;
        }
        r.kills++;
        int rank = Progression.rankFor(r.kills);
        if (rank > r.rank) {
            r.rank = rank;
            Shadows.setRank(shadow, rank);
            if (shadow instanceof Mob mob) {
                Shadows.applyModifiers(mob);
                mob.heal(mob.getMaxHealth());
            }
            Legion.puff(shadow, true);
            if (shadow.level() instanceof ServerLevel sl) {
                sl.playSound(null, shadow.getX(), shadow.getY(), shadow.getZ(), DLSounds.RANK_UP.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            ServerPlayer owner = Shadows.ownerPlayer(shadow);
            if (owner != null) {
                DLNetwork.sendTo(owner, new EventPacket(EventPacket.RANK, rank, 0, 0.0F, r.name));
                if (rank >= 2) {
                    com.dusklegion.progress.Awards.award(owner, "rank_wraith");
                }
                if (rank >= 4) {
                    com.dusklegion.progress.Awards.award(owner, "rank_dread");
                }
            }
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} rose to rank {}", r.type, Progression.RANKS[rank]);
        }
        DuskData.dirty(shadow.getServer());
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (Shadows.isShadow(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onXpDrop(LivingExperienceDropEvent event) {
        if (Shadows.isShadow(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Players see which mobs are shadows (and which are theirs), for the shadow look and the HUD. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (Shadows.isShadow(event.getTarget()) && event.getEntity() instanceof ServerPlayer sp) {
            UUID o = Shadows.owner(event.getTarget());
            DLNetwork.sendTo(sp, new ShadowInfoPacket(event.getTarget().getId(), true, sp.getUUID().equals(o), Shadows.rank(event.getTarget())));
        }
    }

    // ---------------------------------------------------------------- the caller's comings and goings

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Legion.dismissAll(sp, true);
            DuskData.dirty(sp.server);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Legion.redeploy(sp);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            for (LegionRecord r : p.legion) {
                if (r.deployed && r.entity != null) {
                    Legion.stow(sp.server.getLevel(event.getFrom()), r, true);
                }
            }
            Legion.redeploy(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !event.isCanceled()) {
            Legion.dismissAll(sp, true);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !event.isEndConquered()) {
            Legion.redeploy(sp);
        }
    }
}
