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
        if (Shadows.isTransient(mob)) {
            Shadows.adopt(mob);
            if (event.getLevel().getGameTime() > Shadows.expires(mob)) {
                event.setCanceled(true);
            }
        } else if (Shadows.isShadow(mob)) {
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
            return;
        }
        // village defenders (iron golems, Guard Villagers' guards, Villager Recruits, tamed beasts) leave a caller's
        // shadows be unless a shadow struck them first: the legion is not a raid
        if (!Shadows.isShadow(event.getEntity()) && event.getNewTarget() instanceof Mob tm && Shadows.isShadow(tm) && !Shadows.isTransient(tm)
                && !(event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) && !event.getEntity().level().isClientSide) {
            LivingEntity by = event.getEntity().getLastHurtByMob();
            boolean provoked = by != null && Shadows.isShadow(by) && event.getEntity().tickCount - event.getEntity().getLastHurtByMobTimestamp() < 200;
            if (!provoked) {
                event.setCanceled(true);
                return;
            }
        }
        // a foe held by a Challenge has eyes only for its challenger
        if (!Shadows.isShadow(event.getEntity()) && event.getNewTarget() != null && !event.getEntity().level().isClientSide) {
            java.util.UUID by = Threat.tauntedBy(event.getEntity(), event.getEntity().level().getGameTime());
            if (by != null && !by.equals(event.getNewTarget().getUUID())) {
                event.setCanceled(true);
            }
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
        if (victim instanceof Mob vm && Shadows.isShadow(vm) && !Shadows.isTransient(vm) && !Shadows.allied(attacker, vm)
                && !victim.level().isClientSide && Callings.dodge(vm, event.getSource())) {
            event.setCanceled(true);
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
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) {
            return;
        }
        long now = victim.level().getGameTime();
        float amount = event.getAmount();
        if (attacker != null && Shadows.isShadow(attacker)) {
            amount *= Shadows.multiplier(attacker);
        }
        // callings: a Reaver's frenzy, a Stalker's back-stab, a Herald's banner, marks and hexes; a Bulwark's guard, an Aegis
        if (attacker instanceof LivingEntity la && (Shadows.isShadow(la) || la instanceof Player) && !Shadows.allied(la, victim)) {
            amount = Callings.outgoing(la, victim, amount, now);
        }
        if (Shadows.isShadow(victim) || victim instanceof Player) {
            amount = Callings.incoming(victim, amount, now);
        }
        event.setAmount(amount);
    }

    /** After every change to a blow: hatred in the foe it landed on, rage for a Reaver. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurtAfter(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        float amount = event.getAmount();
        if (victim.level().isClientSide || amount <= 0.0F || event.isCanceled()) {
            return;
        }
        long now = victim.level().getGameTime();
        if (victim instanceof Mob && !Shadows.isShadow(victim) && attacker instanceof LivingEntity la) {
            if (Shadows.isShadow(la) || la instanceof ServerPlayer sp && (Threat.tracked(victim)
                    || DuskData.profile(sp.server, sp.getUUID()).deployedCount() > 0)) {
                Threat.add(victim, la, amount, now);
            }
        }
        if (attacker instanceof Mob am && Shadows.isShadow(am) && !Shadows.isTransient(am)) {
            Callings.dealt(am, victim, amount, now);
        }
        if (victim instanceof Mob vm && Shadows.isShadow(vm) && !Shadows.isTransient(vm)) {
            Callings.taken(vm, amount);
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
        if (Shadows.isTransient(mob) && mob.level().getGameTime() > Shadows.expires(mob)) {
            Legion.puff(mob, false);
            mob.discard();
            return;
        }
        Mind.tick(mob);
        if (mob.isRemoved() || mob.tickCount % 20 != 0) {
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
        if (dead instanceof Mob dm && Shadows.isShadow(dm) && !Shadows.isTransient(dm) && Callings.rescue(dm, dead.level().getGameTime())) {
            event.setCanceled(true);
            return;
        }
        Threat.forget(dead.getUUID());
        Callings.forget(dead.getUUID());
        if (killer != null && Shadows.isShadow(killer) && !Shadows.isShadow(dead)) {
            credit(killer, dead);
            if (killer instanceof Mob km && !Shadows.isTransient(km)) {
                Callings.killed(km);
            }
        }
        if (!Shadows.isShadow(dead)) {
            return;
        }
        LegionRecord r = Legion.recordOf(dead);
        Legion.puff(dead, false);
        if (r != null) {
            struckDown(dead, r);
            DuskData.dirty(dead.getServer());
            ServerPlayer owner = Shadows.ownerPlayer(dead);
            if (owner != null) {
                boolean rebirth = "rebirth".equals(com.dusklegion.nature.Natures.of(dead).art().id());
                owner.displayClientMessage(rebirth
                        ? Component.translatable("message.dusklegion.shadow_reborn", r.label()).withStyle(ChatFormatting.DARK_GRAY)
                        : Component.translatable("message.dusklegion.shadow_down", r.label(), DLConfig.COMMON.restSeconds.get())
                        .withStyle(ChatFormatting.DARK_GRAY), true);
                Ascension.sync(owner);
                Ascension.syncLegion(owner);
            }
        }
        if (killLog++ < 12) {
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} was struck down and returns to its legion", dead.getType().getDescriptionId());
        }
    }

    /**
     * A shadow is gone from the field (struck down, or burst like a creeper): it re-forms in its legion after a rest, or
     * at once in its caller's shadow if its art is Ash Rebirth.
     */
    static void struckDown(Entity dead, LegionRecord r) {
        r.entity = null;
        long now = dead.getServer().overworld().getGameTime();
        boolean rebirth = "rebirth".equals(com.dusklegion.nature.Natures.of(dead).art().id());
        if (r.tempUntil > 0L) {
            // one of Arise's extras: back to the legion
            r.deployed = false;
            r.submerged = false;
            r.tempUntil = 0L;
        } else if (r.deployed) {
            // it re-forms in its caller's shadow and comes back by itself (beside them, unless the legion lurks)
            r.submerged = true;
        }
        r.restUntil = now + (rebirth ? 160L : DLConfig.COMMON.restSeconds.get() * 20L);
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
        checkRank(shadow, r);
        DuskData.dirty(shadow.getServer());
    }

    /** After its kills go up: a shadow that has earned its next rank takes it (healed, with a banner for its caller). */
    public static void checkRank(Entity shadow, LegionRecord r) {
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
                DLNetwork.sendTo(owner, new EventPacket(EventPacket.RANK, rank, 0, 0.0F, r.label()));
                if (rank >= 2) {
                    com.dusklegion.progress.Awards.award(owner, "rank_wraith");
                }
                if (rank >= 4) {
                    com.dusklegion.progress.Awards.award(owner, "rank_dread");
                }
            }
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} rose to rank {}", r.type, Progression.RANKS[rank]);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (Shadows.isShadow(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        // the gate's dead leave mana cores: often a common one, always a few from a lieutenant or the master
        net.minecraft.nbt.CompoundTag tag = event.getEntity().getPersistentData();
        if (tag.contains(com.dusklegion.gate.DungeonRun.TAG) && event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel sl) {
            com.dusklegion.gate.Dungeon d = com.dusklegion.gate.DungeonData.get(sl.getServer()).byId(tag.getInt(com.dusklegion.gate.DungeonRun.TAG));
            if (d == null) {
                return;
            }
            int tier = d.tier.ordinal();
            int n = tag.getBoolean(com.dusklegion.gate.DungeonRun.MASTER) ? 3 + tier
                    : tag.getBoolean(com.dusklegion.gate.DungeonRun.LIEUTENANT) ? 2 + sl.random.nextInt(2)
                    : sl.random.nextFloat() < 0.25F + tier * 0.04F ? 1 : 0;
            net.minecraft.world.entity.LivingEntity e = event.getEntity();
            if (n > 0) {
                drop(event, sl, e, new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.CORES[tier].get(), n));
            }
            boolean master = tag.getBoolean(com.dusklegion.gate.DungeonRun.MASTER), lt = tag.getBoolean(com.dusklegion.gate.DungeonRun.LIEUTENANT);
            // a master of a Black gate always leaves the S-rank stone; one of a Violet gate now and then
            if (master && (tier == 4 || (tier == 3 && sl.random.nextFloat() < 0.2F))) {
                drop(event, sl, e, new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.SOVEREIGN_CORE.get()));
            }
            // and a shard or two of the crystal that grows in the gates
            int crystals = master ? 4 + tier * 2 : lt ? 2 + sl.random.nextInt(3) : sl.random.nextFloat() < 0.12F ? 1 : 0;
            if (crystals > 0) {
                drop(event, sl, e, new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.MANA_CRYSTAL.get(), crystals));
            }
            return;
        }
        // outside the gates, TaCZ Tycoon's armed dead carry low mana stones now and then (killed by a player)
        net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        if (id != null && id.getNamespace().equals("tacztycoon") && event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy
                && (event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player
                || Shadows.owner(event.getSource().getEntity()) != null)
                && event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel sl) {
            float big = event.getEntity().getMaxHealth() >= 60.0F ? 3.0F : 1.0F;
            float roll = sl.random.nextFloat();
            int rank = roll < 0.01F * big ? 2 : roll < 0.04F * big ? 1 : roll < 0.10F * big ? 0 : -1;
            if (rank >= 0) {
                drop(event, sl, event.getEntity(), new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.stone(rank)));
            }
        }
    }

    private static void drop(LivingDropsEvent event, net.minecraft.server.level.ServerLevel sl, net.minecraft.world.entity.LivingEntity e,
                             net.minecraft.world.item.ItemStack stack) {
        event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(sl, e.getX(), e.getY() + 0.5D, e.getZ(), stack));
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
            DLNetwork.sendTo(sp, new ShadowInfoPacket(event.getTarget().getId(), true, sp.getUUID().equals(o), Shadows.rank(event.getTarget()),
                    event.getTarget() instanceof Mob tm && !Shadows.isTransient(tm) ? Callings.of(tm).ordinal() : -1));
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
    // ---------------------------------------------------------------------------------- the mind, gifts and stances

    /** A shadow left the world: forget what it was doing; if it simply vanished (a creeper's burst), it is struck down. */
    @SubscribeEvent
    public static void onLeave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob) || !Shadows.isShadow(mob)) {
            return;
        }
        Mind.forget(mob.getUUID());
        if (Shadows.isTransient(mob) || mob.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) {
            return;
        }
        LegionRecord r = Legion.recordOf(mob);
        if (r != null && mob.getUUID().equals(r.entity) && mob.getServer() != null) {
            struckDown(mob, r);
            DuskData.dirty(mob.getServer());
            ServerPlayer owner = Shadows.ownerPlayer(mob);
            if (owner != null) {
                Ascension.sync(owner);
                Ascension.syncLegion(owner);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        if (sp.tickCount % 4 == 0) {
            Lurk.tick(sp);
        }
        if (sp.tickCount % 20 == 7) {
            com.dusklegion.nature.Gifts.tick(sp);
        }
        if (sp.tickCount % 10 == 3) {
            Bonds.tick(sp);
            Legion.hordeCheck(sp);
        }
    }

    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
            com.dusklegion.nature.Arts.runDue();
            net.minecraft.server.MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null && server.getTickCount() % 10 == 0) {
                Threat.tick(server);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        com.dusklegion.gate.GateHazards.clear();
        com.dusklegion.nature.Arts.clear();
        Mind.clear();
        Threat.clear();
        Callings.clear();
        Bonds.clear();
    }

    /** Touching your own shadow uses its gift (sneak to touch it the ordinary way); other players cannot use your shadows. */
    @SubscribeEvent
    public static void onInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || !(event.getTarget() instanceof Mob mob) || !Shadows.isShadow(mob)
                || !(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (!Shadows.allied(sp, mob)) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            return;
        }
        net.minecraft.world.item.ItemStack inHand = sp.getMainHandItem();
        if (sp.isShiftKeyDown()) {
            // sneaking: hand it the weapon or armour you hold; with an empty hand, take back all you lent it
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                    && (inHand.isEmpty() ? takeBack(sp, mob) : equip(sp, mob, inHand))) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            return;
        }
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && com.dusklegion.compat.TycoonBridge.isGun(inHand)) {
            arm(sp, mob, inHand);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            if (!com.dusklegion.nature.Natures.of(mob).gift().is("trade")) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            return;
        }
        net.minecraft.world.item.ItemStack held = sp.getMainHandItem();
        if (held.is(com.dusklegion.registry.DLItems.GATE_SIGIL.get())
                || held.getItem() instanceof com.dusklegion.item.ManaCoreItem) {
            feedSigil(sp, mob, held);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        if (held.is(com.dusklegion.registry.DLItems.MANA_CRYSTAL.get())) {
            mend(sp, mob, held);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        net.minecraft.world.InteractionResult res = com.dusklegion.nature.Gifts.touch(sp, mob, event.getHand());
        if (res != net.minecraft.world.InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(res);
            DuskData.dirty(sp.server);
        }
    }

    /** Creatures with hands for a gun. */
    static boolean hasHands(Mob mob) {
        return mob instanceof net.minecraft.world.entity.monster.Zombie || mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton
                || mob instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin || mob instanceof net.minecraft.world.entity.monster.AbstractIllager
                || mob instanceof net.minecraft.world.entity.monster.Witch || mob instanceof net.minecraft.world.entity.npc.AbstractVillager
                || mob instanceof net.minecraft.world.entity.animal.allay.Allay || mob instanceof net.minecraft.world.entity.monster.Vex
                || "tacztycoon".equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()).getNamespace());
    }

    /**
     * Hand a shadow a weapon or a piece of armour: it takes it and fights with it. A TaCZ gun or anything that hits harder than
     * a fist goes in its hand (it needs hands), armour goes on whatever it is. What it had of its own in that place is kept and
     * comes back when the gear is taken back; gear lent before goes back to its caller. True if the item was gear at all.
     */
    public static boolean equip(ServerPlayer sp, Mob mob, net.minecraft.world.item.ItemStack held) {
        net.minecraft.world.entity.EquipmentSlot slot = Shadows.gearSlot(held);
        LegionRecord r = Legion.recordOf(mob);
        if (slot == null || r == null) {
            return false;
        }
        boolean gun = com.dusklegion.compat.TycoonBridge.isGun(held);
        if (slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND
                && (!hasHands(mob) || !gun && mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == null)) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.no_hands", r.label()).withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        net.minecraft.world.item.ItemStack old = mob.getItemBySlot(slot).copy();
        boolean hadGun = slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND && com.dusklegion.compat.TycoonBridge.isGun(old);
        if (r.own.contains(slot.getName()) || hadGun) {
            // what it holds there was lent: back to its caller, and what it had of its own stays remembered
            if (!r.own.contains(slot.getName())) {
                r.own.put(slot.getName(), new net.minecraft.nbt.CompoundTag());
            }
            if (!old.isEmpty()) {
                net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(sp, old);
            }
        } else {
            r.own.put(slot.getName(), old.isEmpty() ? new net.minecraft.nbt.CompoundTag() : old.save(new net.minecraft.nbt.CompoundTag()));
        }
        mob.setItemSlot(slot, held.copyWithCount(1));
        mob.setDropChance(slot, 0.0F);
        held.shrink(1);
        if (gun) {
            ShadowGunGoal.equip(mob);
            if (r.calling < 0) {
                Callings.set(mob, Calling.DEADEYE);
                mob.getPersistentData().getCompound(Shadows.KEY).putInt("Natural", Calling.DEADEYE.ordinal());
            }
        } else if (hadGun && r.calling < 0) {
            Callings.set(mob, Calling.natural(mob));
            mob.getPersistentData().getCompound(Shadows.KEY).putInt("Natural", Calling.natural(mob).ordinal());
        }
        Legion.stowState(mob, r);
        mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.PLAYERS,
                0.8F, 0.8F);
        // a TaCZ gun only knows its own name on the client: say "the gun"
        sp.displayClientMessage((gun ? Component.translatable("message.dusklegion.armed_gun", r.label())
                : Component.translatable("message.dusklegion.armed", r.label(), mob.getItemBySlot(slot).getHoverName())).withStyle(ChatFormatting.GOLD), true);
        DuskData.dirty(sp.server);
        Ascension.syncLegion(sp);
        DuskLegion.LOGGER.info("Dusk Legion: {} hands a shadow {} {} ({})", sp.getScoreboardName(), r.type,
                net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(mob.getItemBySlot(slot).getItem()), slot.getName());
        return true;
    }

    /** Hand a shadow a TaCZ gun (the Legion screen's button, and a plain use of a gun on it). */
    public static void arm(ServerPlayer sp, Mob mob, net.minecraft.world.item.ItemStack gun) {
        equip(sp, mob, gun);
    }

    /** Take back every piece of gear its caller lent it; it takes up what it had of its own again. True if anything came back. */
    public static boolean takeBack(ServerPlayer sp, Mob mob) {
        LegionRecord r = Legion.recordOf(mob);
        if (r == null) {
            return false;
        }
        boolean hadGun = com.dusklegion.compat.TycoonBridge.isGun(mob.getMainHandItem());
        if (hadGun && !r.own.contains(net.minecraft.world.entity.EquipmentSlot.MAINHAND.getName())) {
            r.own.put(net.minecraft.world.entity.EquipmentSlot.MAINHAND.getName(), new net.minecraft.nbt.CompoundTag());
        }
        int back = 0;
        net.minecraft.world.item.ItemStack last = net.minecraft.world.item.ItemStack.EMPTY;
        for (String key : new java.util.ArrayList<>(r.own.getAllKeys())) {
            net.minecraft.world.entity.EquipmentSlot slot;
            try {
                slot = net.minecraft.world.entity.EquipmentSlot.byName(key);
            } catch (IllegalArgumentException e) {
                r.own.remove(key);
                continue;
            }
            net.minecraft.world.item.ItemStack cur = mob.getItemBySlot(slot).copy();
            mob.setItemSlot(slot, net.minecraft.world.item.ItemStack.of(r.own.getCompound(key)));
            mob.setDropChance(slot, 0.085F);
            r.own.remove(key);
            if (!cur.isEmpty()) {
                net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(sp, cur);
                last = cur;
                back++;
            }
        }
        if (back == 0) {
            return false;
        }
        if (hadGun && r.calling < 0) {
            Callings.set(mob, Calling.natural(mob));
            mob.getPersistentData().getCompound(Shadows.KEY).putInt("Natural", Calling.natural(mob).ordinal());
        }
        Legion.stowState(mob, r);
        sp.displayClientMessage((back == 1 && hadGun ? Component.translatable("message.dusklegion.disarmed_gun", r.label())
                : back == 1 ? Component.translatable("message.dusklegion.disarmed", r.label(), last.getHoverName())
                : Component.translatable("message.dusklegion.gear_back", r.label(), back)).withStyle(ChatFormatting.GRAY), true);
        DuskData.dirty(sp.server);
        Ascension.syncLegion(sp);
        DuskLegion.LOGGER.info("Dusk Legion: {} takes {} piece(s) of gear back from a shadow {}", sp.getScoreboardName(), back, r.type);
        return true;
    }

    public static void disarm(ServerPlayer sp, Mob mob) {
        takeBack(sp, mob);
    }

    /** A shadow let go for good: the gear its caller lent it (kept in its record) goes back to them. */
    public static void returnGear(ServerPlayer sp, LegionRecord r) {
        net.minecraft.nbt.ListTag hands = r.nbt.getList("HandItems", net.minecraft.nbt.Tag.TAG_COMPOUND);
        net.minecraft.nbt.ListTag armor = r.nbt.getList("ArmorItems", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            net.minecraft.nbt.ListTag list = slot.isArmor() ? armor : hands;
            if (slot == net.minecraft.world.entity.EquipmentSlot.OFFHAND || slot.getIndex() >= list.size()) {
                continue;
            }
            net.minecraft.world.item.ItemStack st = net.minecraft.world.item.ItemStack.of(list.getCompound(slot.getIndex()));
            if (!st.isEmpty() && (r.own.contains(slot.getName())
                    || slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND && com.dusklegion.compat.TycoonBridge.isGun(st))) {
                net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(sp, st);
            }
        }
        r.own = new net.minecraft.nbt.CompoundTag();
    }

    /** A shadow drinks a gate's sigil: so many kills' worth toward its next rank. */
    private static void feedSigil(ServerPlayer sp, Mob mob, net.minecraft.world.item.ItemStack held) {
        LegionRecord r = Legion.recordOf(mob);
        if (r == null) {
            return;
        }
        if (r.rank >= Progression.RANKS.length - 1) {
            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.sigil_full", r.label()), true);
            return;
        }
        int worth = held.getItem() instanceof com.dusklegion.item.ManaCoreItem stone ? stone.shadowWorth()
                : com.dusklegion.item.GateSigilItem.worth(held);
        r.kills += worth;
        if (!sp.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (mob.level() instanceof ServerLevel sl) {
            sl.sendParticles(com.dusklegion.registry.DLParticles.EMBER.get(), mob.getX(), mob.getY() + mob.getBbHeight() * 0.6D, mob.getZ(), 30,
                    mob.getBbWidth() * 0.5D, mob.getBbHeight() * 0.4D, mob.getBbWidth() * 0.5D, 0.06D);
            sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                    1.0F, 0.6F);
        }
        int next = Progression.rankFor(r.kills) + 1;
        String toNext = next < Progression.RANK_KILLS.length ? (Progression.RANK_KILLS[next] - r.kills) + " to " + Progression.RANKS[next]
                : Progression.RANKS[Progression.RANKS.length - 1];
        checkRank(mob, r);
        com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.FEED, null, 1);
        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.sigil_fed", r.label(), "+" + worth, toNext),
                true);
        DuskData.dirty(sp.server);
        DuskLegion.LOGGER.info("Dusk Legion: {} fed a sigil to a shadow {} (+{} kills, {} now)", sp.getName().getString(), r.type, worth, r.kills);
    }

    /** A mana crystal crushed over a wounded shadow mends it (a third of its health) and steadies it for a moment. */
    private static void mend(ServerPlayer sp, Mob mob, net.minecraft.world.item.ItemStack held) {
        LegionRecord r = Legion.recordOf(mob);
        if (r == null) {
            return;
        }
        if (mob.getHealth() >= mob.getMaxHealth()) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.crystal_whole", r.label()).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        mob.heal(mob.getMaxHealth() / 3.0F);
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100, 0));
        if (!sp.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (mob.level() instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, mob.getX(), mob.getY() + mob.getBbHeight() * 0.6D, mob.getZ(), 16,
                    mob.getBbWidth() * 0.5D, mob.getBbHeight() * 0.4D, mob.getBbWidth() * 0.5D, 0.03D);
            sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8F, 1.4F);
        }
        sp.displayClientMessage(Component.translatable("message.dusklegion.crystal_mend", r.label()).withStyle(st -> st.withColor(0x9FD8FF)), true);
        com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.MEND, null, 1);
    }

    /** The evoker's bargain: a killing blow taken in its caller's place. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOwnerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !event.isCanceled() && com.dusklegion.nature.Gifts.saveFromDeath(sp)) {
            event.setCanceled(true);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer killer && event.getEntity() != killer) {
            com.dusklegion.nature.Gifts.onOwnerKill(killer);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOwnerHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && event.getAmount() > 0.0F) {
            com.dusklegion.nature.Gifts.onOwnerHurt(sp, event.getSource(), event.getAmount());
        }
    }

    /** No falls for the caller of a slime (or the rider of a shadow). */
    @SubscribeEvent
    public static void onFall(net.minecraftforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && com.dusklegion.nature.Gifts.noFallDamage(sp)) {
            event.setDamageMultiplier(0.0F);
        }
    }

    /** A rider is not hurt when its shadow mount lands hard. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRiderFall(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)
                && sp.getVehicle() != null && Shadows.isShadow(sp.getVehicle()) && Shadows.allied(sp.getVehicle(), sp)) {
            event.setCanceled(true);
        }
    }

    /** Gifts that keep mobs from setting their sights on the caller (the dead's kinship, a cat, stealth, a piglin, an enderman). */
    @SubscribeEvent
    public static void onVeil(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof ServerPlayer sp && event.getEntity() instanceof Mob m && !Shadows.isShadow(m)
                && com.dusklegion.nature.Gifts.veils(m, sp)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onForget(PlayerEvent.PlayerLoggedOutEvent event) {
        Lurk.forget(event.getEntity().getUUID());
        Bonds.forget(event.getEntity().getUUID());
        com.dusklegion.nature.Gifts.forget(event.getEntity().getUUID());
    }
}
