package com.tacztycoon.worldevent;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.IncomeLog;
import com.tacztycoon.economy.Money;
import com.tacztycoon.entity.enemy.EnemyKind;
import com.tacztycoon.entity.enemy.TycoonEnemy;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.network.WorldEventsPacket;
import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleType;
import com.tacztycoon.wave.WaveManager;
import com.tacztycoon.world.WreckEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * World events between horde nights (Overworld): every 14-24 minutes something happens 60-130 blocks from a player - a supply
 * drop, an outbreak or a zombie convoy (helicopter crashes are a rare structure). Each is announced on the radio and shown on
 * the HUD; guards turn up when a player gets close, and the first player to open the cargo (or destroy the nest) secures it
 * and the cash reward. When an event is over, every block it changed is put back the way it was.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class WorldEventManager {
    public static final ResourceLocation LOOT_SUPPLY = TaczTycoon.id("gameplay/supply_drop");
    public static final ResourceLocation LOOT_CRASH = TaczTycoon.id("gameplay/crash_cargo");
    public static final ResourceLocation LOOT_CONVOY = TaczTycoon.id("gameplay/convoy_cargo");
    public static final ResourceLocation LOOT_NEST = TaczTycoon.id("gameplay/zombie_nest");
    private static final int FALLING = 3;
    private static int clock;

    private WorldEventManager() {
    }

    // =================================================================================================================
    // the clock
    // =================================================================================================================
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++clock % 20 != 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel ow = server.overworld();
        WorldEventData d = WorldEventData.get(server);
        long now = ow.getGameTime();
        boolean changed = false;
        for (Iterator<WorldEvent> it = d.events.iterator(); it.hasNext(); ) {
            WorldEvent ev = it.next();
            if (now > ev.expires) {
                if (anyoneNear(ow, ev.target, 64.0D)) {
                    if (ev.stage == WorldEvent.GUARDED) {
                        changed |= advance(ow, ev, now); // a bounty's bar and a relay's uplink carry on
                    }
                    if (ev.stage == WorldEvent.FINISHED) {
                        it.remove();
                        changed = true;
                    }
                    continue; // someone is fighting for it: let them finish
                }
                it.remove();
                expire(ow, ev);
                changed = true;
                continue;
            }
            changed |= advance(ow, ev, now);
            if (ev.stage == WorldEvent.FINISHED) {
                it.remove(); // done during its own tick (a relay): off the list here, not inside the loop's iteration
                changed = true;
            }
        }
        if (TycoonConfig.COMMON.eventsEnabled.get() && !ow.players().isEmpty()) {
            if (d.next == 0L) {
                d.next = now + gap(ow.random) / 2;
                changed = true;
            }
            if (now >= d.next) {
                d.next = now + gap(ow.random);
                changed = true;
                if (eligible(ow, d)) {
                    WorldEventType type = pick(ow, ow.random);
                    List<ServerPlayer> players = ow.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
                    if (type != null && !players.isEmpty()) {
                        start(ow, type, players.get(ow.random.nextInt(players.size())).blockPosition(), null);
                    }
                }
            }
        }
        boolean cleaned = false;
        for (Iterator<EventCleanup> it = d.cleanups.iterator(); it.hasNext(); ) {
            EventCleanup c = it.next();
            if (now >= c.due && restore(ow, c, now)) {
                it.remove();
                cleaned = true;
            }
        }
        if (cleaned) {
            d.setDirty();
        }
        if (changed) {
            d.setDirty();
            syncAll(server);
        }
    }

    private static long gap(RandomSource r) {
        int lo = TycoonConfig.COMMON.eventsMinMinutes.get();
        int hi = Math.max(lo, TycoonConfig.COMMON.eventsMaxMinutes.get());
        return (lo + r.nextInt(hi - lo + 1)) * 1200L;
    }

    private static boolean eligible(ServerLevel ow, WorldEventData d) {
        long day = ow.getDayTime() / 24000L;
        return day >= TycoonConfig.COMMON.eventsFirstDay.get() && d.events.size() < TycoonConfig.COMMON.eventsMaxActive.get()
                && !WaveManager.isHordeNight(ow) && !WaveManager.anyActive()
                && com.tacztycoon.finale.FinaleData.get(ow.getServer()).phase == com.tacztycoon.finale.FinaleData.NONE;
    }

    @Nullable
    private static WorldEventType pick(ServerLevel ow, RandomSource r) {
        long day = ow.getDayTime() / 24000L;
        int[] w = new int[WorldEventType.values().length];
        w[WorldEventType.SUPPLY_DROP.ordinal()] = 4;
        // helicopter crashes are a rare structure now (tacztycoon:crash_site), not a world event
        w[WorldEventType.CRASH_SITE.ordinal()] = 0;
        w[WorldEventType.OUTBREAK.ordinal()] = day >= TycoonConfig.COMMON.outbreakFromDay.get() ? 3 : 0;
        w[WorldEventType.CONVOY.ordinal()] = day >= TycoonConfig.COMMON.convoyFromDay.get() && TycoonConfig.COMMON.enemyVehicles.get() ? 2 : 0;
        w[WorldEventType.BOUNTY.ordinal()] = day >= TycoonConfig.COMMON.bountyFromDay.get() ? 2 : 0;
        w[WorldEventType.RELAY.ordinal()] = day >= TycoonConfig.COMMON.relayFromDay.get() ? 3 : 0;
        int total = 0;
        for (int x : w) {
            total += x;
        }
        int roll = r.nextInt(Math.max(1, total));
        for (WorldEventType t : WorldEventType.values()) {
            roll -= w[t.ordinal()];
            if (roll < 0) {
                return t;
            }
        }
        return WorldEventType.SUPPLY_DROP;
    }

    // =================================================================================================================
    // starting, placing, guarding
    // =================================================================================================================
    /** Starts an event near a spot (a site 60-130 blocks away is picked), or exactly at {@code exact}. */
    @Nullable
    public static WorldEvent start(ServerLevel ow, WorldEventType type, BlockPos around, @Nullable BlockPos exact) {
        BlockPos site = exact != null ? ground(ow, exact) : findSite(ow, around, type == WorldEventType.CONVOY);
        if (site == null) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon world event: no site for a {} near {}", type.id, around.toShortString());
            return null;
        }
        long now = ow.getGameTime();
        WorldEvent ev = new WorldEvent(UUID.randomUUID(), type, site, now, now + TycoonConfig.COMMON.eventsLifetimeMinutes.get() * 1200L);
        WorldEventData d = WorldEventData.get(ow.getServer());
        d.events.add(ev);
        d.started++;
        d.setDirty();
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: {} at {}", type.id, site.toShortString());
        announce(ow, ev);
        advance(ow, ev, now);
        syncAll(ow.getServer());
        return ev;
    }

    private static boolean advance(ServerLevel ow, WorldEvent ev, long now) {
        switch (ev.stage) {
            case WorldEvent.ANNOUNCED -> {
                if (ow.isLoaded(ev.pos) && ow.shouldTickBlocksAt(net.minecraft.world.level.ChunkPos.asLong(ev.pos))) {
                    place(ow, ev);
                    return true;
                }
            }
            case FALLING -> {
                // the crate should be down after a minute and a half: if its chunk unloaded mid-air, put it down by hand
                if (now - ev.created > 20L * 120L && ow.isLoaded(ev.pos)) {
                    ev.target = placeCrate(ow, ev, ground(ow, ev.pos), LOOT_SUPPLY);
                    ev.stage = WorldEvent.PLACED;
                    return true;
                }
            }
            case WorldEvent.PLACED -> {
                if (ev.type == WorldEventType.RELAY) {
                    if (anyoneNear(ow, ev.target, RELAY_RANGE)) {
                        ev.stage = WorldEvent.GUARDED;
                        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: relay uplink started at {}", ev.target.toShortString());
                        return true;
                    }
                    return false;
                }
                if (anyoneNear(ow, ev.target, 72.0D)) {
                    guard(ow, ev);
                    ev.stage = WorldEvent.GUARDED;
                    return true;
                }
            }
            case WorldEvent.GUARDED -> {
                if (ev.type == WorldEventType.BOUNTY) {
                    bountyBar(ow, ev);
                } else if (ev.type == WorldEventType.RELAY) {
                    return relayTick(ow, ev);
                }
            }
            default -> {
            }
        }
        return false;
    }

    private static void place(ServerLevel ow, WorldEvent ev) {
        BlockPos g = ground(ow, ev.pos);
        RandomSource r = ow.random;
        switch (ev.type) {
            case SUPPLY_DROP -> {
                if (anyoneNear(ow, g, 120.0D)) {
                    ParachuteCrate crate = ModEntities.PARACHUTE_CRATE.get().create(ow);
                    if (crate != null) {
                        int y = Math.min(ow.getMaxBuildHeight() - 4, g.getY() + 64);
                        crate.moveTo(g.getX() + 0.5D, y, g.getZ() + 0.5D, 0.0F, 0.0F);
                        crate.setCargo(ev.id, LOOT_SUPPLY);
                        ow.addFreshEntity(crate);
                        ev.stage = FALLING;
                        return;
                    }
                }
                ev.target = placeCrate(ow, ev, g, LOOT_SUPPLY);
                ev.stage = WorldEvent.PLACED;
            }
            case CRASH_SITE -> {
                scorch(ow, ev, g, 5, r);
                WreckEntity w = WreckEntity.place(ow, ModEntities.WRECK.get(), "evac_helicopter", g.getX() + 0.5D, g.getY(), g.getZ() + 0.5D);
                if (w != null) {
                    w.setRoll((r.nextBoolean() ? 1 : -1) * Mth.randomBetween(r, 18.0F, 32.0F));
                    w.setBurning(TycoonConfig.COMMON.eventsLifetimeMinutes.get() * 1200 / 2);
                }
                Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(r);
                ev.target = placeCrate(ow, ev, ground(ow, g.relative(side, 4).relative(side.getClockWise(), 1)), LOOT_CRASH);
                for (int i = 0; i < 2; i++) {
                    BlockPos f = ground(ow, g.offset(r.nextInt(9) - 4, 0, r.nextInt(9) - 4));
                    if (ow.getBlockState(f).canBeReplaced() && ow.getBlockState(f.below()).isFaceSturdy(ow, f.below(), Direction.UP)) {
                        put(ow, ev, f, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
                    }
                }
                ow.playSound(null, g, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 6.0F, 0.6F);
                ow.sendParticles(ParticleTypes.EXPLOSION_EMITTER, g.getX() + 0.5D, g.getY() + 1.0D, g.getZ() + 0.5D, 1, 0, 0, 0, 0);
                ev.stage = WorldEvent.PLACED;
            }
            case OUTBREAK -> {
                infest(ow, ev, g, 4, r);
                put(ow, ev, g, ModBlocks.ZOMBIE_NEST.get().defaultBlockState());
                if (ow.getBlockEntity(g) instanceof ZombieNestBlockEntity nest) {
                    nest.setEvent(ev.id);
                }
                ev.target = g;
                ev.stage = WorldEvent.GUARDED; // the nest spawns its own guards
            }
            case CONVOY -> {
                ev.target = placeCrate(ow, ev, g, LOOT_CONVOY);
                long day = ow.getDayTime() / 24000L;
                List<VehicleType> plan = new ArrayList<>();
                plan.add(VehicleType.TECHNICAL);
                if (day >= TycoonConfig.COMMON.convoyFromDay.get() + 10) {
                    plan.add(VehicleType.UTILITY_TRUCK);
                }
                if (day >= TycoonConfig.COMMON.convoyFromDay.get() + 25) {
                    plan.add(VehicleType.APC);
                }
                float yaw = r.nextFloat() * 360.0F;
                for (int i = 0; i < plan.size(); i++) {
                    double a = Math.toRadians(yaw + i * 360.0D / plan.size());
                    BlockPos at = ground(ow, g.offset((int) Math.round(Math.cos(a) * 7), 0, (int) Math.round(Math.sin(a) * 7)));
                    VehicleEntity v = zombieVehicle(ow, plan.get(i), at, yaw + 90.0F * i);
                    if (v != null) {
                        ev.mobs.add(v.getUUID());
                    }
                }
                ev.stage = WorldEvent.GUARDED;
            }
            case BOUNTY -> {
                // his camp: a fire and his colours
                put(ow, ev, g, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
                for (int i = 0; i < 2; i++) {
                    BlockPos b = ground(ow, g.offset(i == 0 ? 3 : -3, 0, i == 0 ? 1 : -2));
                    if (ow.getBlockState(b).canBeReplaced() && ow.getBlockState(b.below()).isFaceSturdy(ow, b.below(), Direction.UP)) {
                        put(ow, ev, b, Blocks.RED_BANNER.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.BannerBlock.ROTATION, r.nextInt(16)));
                    }
                }
                ev.target = g;
                ev.name = BOUNTY_NAMES[r.nextInt(BOUNTY_NAMES.length)];
                ev.stage = WorldEvent.PLACED;
            }
            case RELAY -> {
                // a relay post: the set on a lodestone, its antenna, sandbags round it
                put(ow, ev, g, Blocks.LODESTONE.defaultBlockState());
                put(ow, ev, g.above(), Blocks.LIGHTNING_ROD.defaultBlockState());
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    for (int side = -1; side <= 1; side++) {
                        BlockPos b = ground(ow, g.relative(dir, 3).relative(dir.getClockWise(), side));
                        if (ow.getBlockState(b).canBeReplaced() && ow.getBlockState(b.below()).isFaceSturdy(ow, b.below(), Direction.UP)) {
                            put(ow, ev, b, com.tacztycoon.registry.ModBlocks.SANDBAGS.get().defaultBlockState());
                        }
                    }
                }
                ev.target = g;
                ev.stage = WorldEvent.PLACED;
            }
        }
    }

    /** The dead turn up when a player comes close. */
    private static void guard(ServerLevel ow, WorldEvent ev) {
        long day = ow.getDayTime() / 24000L;
        RandomSource r = ow.random;
        List<EnemyKind> kinds = new ArrayList<>();
        if (ev.type == WorldEventType.SUPPLY_DROP) {
            int n = (int) Math.min(7, 2 + day / 7);
            for (int i = 0; i < n; i++) {
                kinds.add(day >= 3 && r.nextInt(3) == 0 ? EnemyKind.SOLDIER : EnemyKind.GUNNER);
            }
        } else if (ev.type == WorldEventType.CRASH_SITE) {
            int n = (int) Math.min(7, 3 + day / 8);
            for (int i = 0; i < n; i++) {
                kinds.add(r.nextInt(3) == 0 ? EnemyKind.GUNNER : EnemyKind.SOLDIER);
            }
            if (day >= 12) {
                kinds.add(EnemyKind.JUGGERNAUT);
            }
        }
        if (ev.type == WorldEventType.BOUNTY) {
            TycoonEnemy boss = bountyTarget(ow, ev, day, r);
            int n = (int) Math.min(6, 3 + day / 10);
            for (int i = 0; i < n; i++) {
                kinds.add(day >= 12 && r.nextInt(3) == 0 ? EnemyKind.SHOCK_TROOPER : r.nextBoolean() ? EnemyKind.SOLDIER : EnemyKind.GUNNER);
            }
            if (boss == null) {
                kinds.clear();
            }
        }
        Player near = ow.getNearestPlayer(ev.target.getX(), ev.target.getY(), ev.target.getZ(), 96.0D, false);
        for (EnemyKind k : kinds) {
            BlockPos at = WaveManager.findSpot(ow, ev.target, r, 8, 20);
            if (at == null) {
                continue;
            }
            TycoonEnemy mob = ModEntities.enemy(k).create(ow);
            if (mob == null) {
                continue;
            }
            mob.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, r.nextFloat() * 360.0F, 0.0F);
            if (!ow.noCollision(mob)) {
                continue;
            }
            mob.finalizeSpawn(ow, ow.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            mob.setPersistenceRequired();
            if (near != null) {
                mob.getNavigation().moveTo(ev.target.getX() + 0.5D, ev.target.getY(), ev.target.getZ() + 0.5D, 1.0D);
            }
            if (ow.tryAddFreshEntityWithPassengers(mob)) {
                ev.mobs.add(mob.getUUID());
            }
        }
        if (!kinds.isEmpty()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon world event: {} guards came for the {} at {}", ev.mobs.size(), ev.type.id,
                    ev.target.toShortString());
        }
    }

    // =================================================================================================================
    // bounty targets and relays
    // =================================================================================================================
    private static final String BOUNTY_TAG = "TycoonBounty";
    private static final double RELAY_RANGE = 7.0D;
    private static final String[] BOUNTY_NAMES = {"Sergeant Graves", "Captain Vane", "Lieutenant Ashcroft", "Major Kessler",
            "Colonel Rusk", "Corporal Hatch", "The Quartermaster", "Captain Morrow", "Sergeant Bleak", "Major Thorne",
            "The Butcher of Hill 9", "Lieutenant Crane"};
    private static final java.util.Map<UUID, net.minecraft.server.level.ServerBossEvent> BARS = new java.util.HashMap<>();

    /** The named commander: tougher than his kind (2.5x health), his name over his head, a bounty on him. */
    @Nullable
    private static TycoonEnemy bountyTarget(ServerLevel ow, WorldEvent ev, long day, RandomSource r) {
        EnemyKind k = day >= 30 ? EnemyKind.DEMOLISHER : day >= 15 ? EnemyKind.JUGGERNAUT : EnemyKind.SOLDIER;
        BlockPos at = WaveManager.findSpot(ow, ev.target, r, 2, 6);
        TycoonEnemy mob = ModEntities.enemy(k).create(ow);
        if (at == null || mob == null) {
            return null;
        }
        mob.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, r.nextFloat() * 360.0F, 0.0F);
        mob.finalizeSpawn(ow, ow.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        mob.setPersistenceRequired();
        var hp = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(TycoonEnemy.WAVE_BOOST);
            hp.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(TycoonEnemy.WAVE_BOOST, "Bounty target", 1.5D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
        mob.setCustomName(Component.literal(ev.name).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        mob.setCustomNameVisible(true);
        mob.getPersistentData().putUUID(BOUNTY_TAG, ev.id);
        mob.getPersistentData().putBoolean("TycoonBountyTarget", true);
        if (!ow.tryAddFreshEntityWithPassengers(mob)) {
            return null;
        }
        ev.mobs.add(0, mob.getUUID());
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: bounty target {} ({}, {} health) at {}", ev.name, k.id, mob.getMaxHealth(),
                at.toShortString());
        return mob;
    }

    private static net.minecraft.server.level.ServerBossEvent bar(WorldEvent ev, Component title,
                                                                    net.minecraft.world.BossEvent.BossBarColor color) {
        net.minecraft.server.level.ServerBossEvent bar = BARS.computeIfAbsent(ev.id, k -> new net.minecraft.server.level.ServerBossEvent(
                title, color, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10));
        bar.setName(title);
        bar.setColor(color);
        return bar;
    }

    /** Shows a bar to the players within {@code r} of a spot, and only to them. */
    private static void showBar(ServerLevel ow, net.minecraft.server.level.ServerBossEvent bar, BlockPos at, double r) {
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) {
            if (p.level() != ow || p.distanceToSqr(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D) > (r + 8.0D) * (r + 8.0D)) {
                bar.removePlayer(p);
            }
        }
        for (ServerPlayer p : ow.players()) {
            if (p.distanceToSqr(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D) < r * r) {
                bar.addPlayer(p);
            }
        }
    }

    private static void dropBar(UUID id) {
        net.minecraft.server.level.ServerBossEvent bar = BARS.remove(id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    private static void bountyBar(ServerLevel ow, WorldEvent ev) {
        Entity e = ev.mobs.isEmpty() ? null : ow.getEntity(ev.mobs.get(0));
        if (!(e instanceof TycoonEnemy boss) || !boss.isAlive()) {
            dropBar(ev.id);
            return;
        }
        var bar = bar(ev, Component.translatable("bar.tacztycoon.bounty", ev.name), net.minecraft.world.BossEvent.BossBarColor.RED);
        bar.setProgress(Math.max(0.0F, boss.getHealth() / boss.getMaxHealth()));
        showBar(ow, bar, boss.blockPosition(), 56.0D);
    }

    @SubscribeEvent
    public static void onBountyDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        Entity dead = event.getEntity();
        if (dead.level().isClientSide || !dead.getPersistentData().hasUUID(BOUNTY_TAG) || dead.getServer() == null) {
            return;
        }
        UUID id = dead.getPersistentData().getUUID(BOUNTY_TAG);
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer sp ? sp : null;
        if (killer == null && event.getSource().getEntity() != null) {
            // a Dusk Legion shadow's kill is its caller's
            ServerPlayer o = com.tacztycoon.api.TycoonApi.shadowOwner(event.getSource().getEntity());
            if (o != null) {
                killer = o;
            }
        }
        if (killer == null) {
            // a turret, a grenade: whoever is nearest gets it
            Player p = dead.level().getNearestPlayer(dead, 64.0D);
            killer = p instanceof ServerPlayer sp && !sp.isSpectator() ? sp : null;
        }
        bountyKilled(dead.getServer(), id, killer, dead.blockPosition());
    }

    private static void bountyKilled(MinecraftServer server, UUID id, @Nullable ServerPlayer player, BlockPos pos) {
        WorldEventData d = WorldEventData.get(server);
        WorldEvent ev = find(d, id);
        if (ev == null) {
            return;
        }
        d.events.remove(ev);
        finish(server, ev, player != null);
        d.setDirty();
        ServerLevel ow = server.overworld();
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: bounty target {} is dead", ev.name);
        if (player != null) {
            drop(ow, LOOT_CONVOY, pos, player);
            pay(server, ev, player);
        }
        syncAll(server);
    }

    /** A relay's second: it uplinks while someone stands by it, and its signal draws the dead in waves. */
    private static boolean relayTick(ServerLevel ow, WorldEvent ev) {
        int need = TycoonConfig.COMMON.relayHoldSeconds.get();
        boolean held = anyoneNear(ow, ev.target, RELAY_RANGE);
        if (held) {
            ev.progress++;
            ow.sendParticles(ParticleTypes.ELECTRIC_SPARK, ev.target.getX() + 0.5D, ev.target.getY() + 1.9D, ev.target.getZ() + 0.5D, 4,
                    0.1D, 0.3D, 0.1D, 0.05D);
            if (ev.progress % 4 == 0) {
                ow.playSound(null, ev.target, SoundEvents.NOTE_BLOCK_BIT.get(), SoundSource.BLOCKS, 0.6F, 1.6F + (ev.progress % 8) * 0.05F);
            }
            if (ev.progress == 1 || ev.progress % 25 == 0) {
                relayWave(ow, ev);
            }
        }
        float t = Math.min(1.0F, ev.progress / (float) need);
        var bar = bar(ev, Component.translatable(held ? "bar.tacztycoon.relay" : "bar.tacztycoon.relay_paused", Math.round(t * 100.0F)),
                held ? net.minecraft.world.BossEvent.BossBarColor.GREEN : net.minecraft.world.BossEvent.BossBarColor.YELLOW);
        bar.setProgress(t);
        showBar(ow, bar, ev.target, 64.0D);
        if (ev.progress >= need) {
            relayDone(ow, ev);
        }
        return held && ev.progress % 10 == 0;
    }

    private static void relayWave(ServerLevel ow, WorldEvent ev) {
        long day = ow.getDayTime() / 24000L;
        RandomSource r = ow.random;
        int n = (int) Math.min(7, 2 + day / 8 + ev.progress / 30);
        int made = 0;
        for (int i = 0; i < n; i++) {
            EnemyKind k = day >= 20 && r.nextInt(4) == 0 ? EnemyKind.SHOCK_TROOPER : day >= 6 && r.nextInt(3) == 0 ? EnemyKind.SOLDIER
                    : EnemyKind.GUNNER;
            BlockPos at = WaveManager.findSpot(ow, ev.target, r, 16, 28);
            TycoonEnemy mob = at == null ? null : ModEntities.enemy(k).create(ow);
            if (mob == null) {
                continue;
            }
            mob.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, r.nextFloat() * 360.0F, 0.0F);
            if (!ow.noCollision(mob)) {
                continue;
            }
            mob.finalizeSpawn(ow, ow.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            mob.setPersistenceRequired();
            mob.getNavigation().moveTo(ev.target.getX() + 0.5D, ev.target.getY(), ev.target.getZ() + 0.5D, 1.1D);
            if (ow.tryAddFreshEntityWithPassengers(mob)) {
                ev.mobs.add(mob.getUUID());
                made++;
            }
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: the relay's signal drew {} armed undead ({}s held)", made, ev.progress);
    }

    private static void relayDone(ServerLevel ow, WorldEvent ev) {
        MinecraftServer server = ow.getServer();
        WorldEventData d = WorldEventData.get(server);
        ev.stage = WorldEvent.FINISHED; // the tick loop takes it off the list
        Player p = ow.getNearestPlayer(ev.target.getX() + 0.5D, ev.target.getY(), ev.target.getZ() + 0.5D, 24.0D, false);
        ServerPlayer sp = p instanceof ServerPlayer s ? s : null;
        finish(server, ev, sp != null);
        d.setDirty();
        ow.playSound(null, ev.target, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 1.4F);
        ow.sendParticles(ParticleTypes.END_ROD, ev.target.getX() + 0.5D, ev.target.getY() + 2.0D, ev.target.getZ() + 0.5D, 40, 0.2D, 1.5D,
                0.2D, 0.08D);
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: relay uplink complete at {}", ev.target.toShortString());
        if (sp != null) {
            drop(ow, LOOT_SUPPLY, ev.target.above(), sp);
            pay(server, ev, sp);
        }
    }

    private static void drop(ServerLevel ow, ResourceLocation table, BlockPos pos, ServerPlayer player) {
        LootParams params = new LootParams.Builder(ow).withParameter(LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.GIFT);
        for (ItemStack st : ow.getServer().getLootData().getLootTable(table).getRandomItems(params)) {
            net.minecraft.world.Containers.dropItemStack(ow, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, st);
        }
    }

    @Nullable
    private static VehicleEntity zombieVehicle(ServerLevel ow, VehicleType t, BlockPos at, float yaw) {
        VehicleEntity v = ModEntities.vehicle(t).create(ow);
        if (v == null) {
            return null;
        }
        v.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, yaw, 0.0F);
        if (!ow.noCollision(v, v.getBoundingBox().deflate(0.05D))) {
            v.moveTo(at.getX() + 0.5D, at.getY() + 1, at.getZ() + 0.5D, yaw, 0.0F);
        }
        v.setZombie(true);
        v.setHealth(t.maxHealth);
        if (!ow.addFreshEntity(v)) {
            return null;
        }
        if (t == VehicleType.TECHNICAL || t == VehicleType.UTILITY_TRUCK) {
            TycoonEnemy crew = ModEntities.enemy(t == VehicleType.TECHNICAL ? EnemyKind.GUNNER : EnemyKind.SOLDIER).create(ow);
            if (crew != null) {
                crew.moveTo(v.getX(), v.getY() + 1.0D, v.getZ(), yaw, 0.0F);
                crew.finalizeSpawn(ow, ow.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
                crew.setPersistenceRequired();
                ow.addFreshEntity(crew);
                v.board(crew, v.seatIndex("gunner"));
            }
        }
        return v;
    }

    /** Puts the event's cargo crate down at (or just above) a spot and returns where it went. */
    private static BlockPos placeCrate(ServerLevel ow, WorldEvent ev, BlockPos p, ResourceLocation loot) {
        if (!ow.getBlockState(p).canBeReplaced()) {
            p = p.above();
        }
        BlockState was = ow.getBlockState(p);
        put(ow, ev, p, ModBlocks.SUPPLY_CRATE.get().defaultBlockState().setValue(SupplyCrateBlock.SIGNAL, true));
        if (ow.getBlockEntity(p) instanceof SupplyCrateBlockEntity be) {
            be.setLootTable(loot, ow.random.nextLong());
            be.setEvent(ev.id);
            be.setUnder(was);
        }
        return p;
    }

    /** Changes a block for an event, remembering what was there so it can be put back when the event is over. */
    static void put(ServerLevel ow, WorldEvent ev, BlockPos pos, BlockState state) {
        remember(ev, pos, ow.getBlockState(pos), state);
        ow.setBlock(pos, state, 3);
    }

    static void remember(WorldEvent ev, BlockPos pos, BlockState was, BlockState placed) {
        long key = pos.asLong();
        String id = String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(placed.getBlock()));
        for (CompoundTag c : ev.changes) {
            if (c.getLong("Pos") == key) {
                c.putString("Placed", id); // changed again: keep the first original, expect the newest block
                return;
            }
        }
        CompoundTag c = new CompoundTag();
        c.putLong("Pos", key);
        c.put("Was", NbtUtils.writeBlockState(was));
        c.putString("Placed", id);
        ev.changes.add(c);
    }

    /** Burnt ground around a crash. */
    private static void scorch(ServerLevel ow, WorldEvent ev, BlockPos c, int r, RandomSource rand) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r || rand.nextInt(3) == 0) {
                    continue;
                }
                BlockPos top = ground(ow, c.offset(dx, 0, dz)).below();
                BlockState s = ow.getBlockState(top);
                if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.SAND) || s.is(Blocks.PODZOL) || s.is(Blocks.SNOW_BLOCK)) {
                    put(ow, ev, top, rand.nextBoolean() ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    if (ow.getBlockState(top.above()).is(Blocks.GRASS) || ow.getBlockState(top.above()).is(Blocks.SNOW)) {
                        put(ow, ev, top.above(), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Diseased ground around a nest. */
    private static void infest(ServerLevel ow, WorldEvent ev, BlockPos c, int r, RandomSource rand) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r || rand.nextInt(4) == 0) {
                    continue;
                }
                BlockPos top = ground(ow, c.offset(dx, 0, dz)).below();
                BlockState s = ow.getBlockState(top);
                if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.SAND) || s.is(Blocks.COARSE_DIRT)) {
                    put(ow, ev, top, rand.nextInt(3) == 0 ? Blocks.SOUL_SOIL.defaultBlockState() : Blocks.MYCELIUM.defaultBlockState());
                    if (ow.getBlockState(top.above()).is(Blocks.GRASS)) {
                        put(ow, ev, top.above(), Blocks.AIR.defaultBlockState());
                    }
                }
                if (rand.nextInt(14) == 0 && (dx != 0 || dz != 0)) {
                    BlockPos w = ground(ow, c.offset(dx, 0, dz));
                    if (ow.getBlockState(w).canBeReplaced()) {
                        put(ow, ev, w, Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
        }
    }

    // =================================================================================================================
    // the end of an event
    // =================================================================================================================
    /** The cargo crate of an event was opened: the event is secured. */
    public static void claim(MinecraftServer server, UUID id, ServerPlayer player) {
        WorldEventData d = WorldEventData.get(server);
        WorldEvent ev = find(d, id);
        if (ev == null) {
            return;
        }
        d.events.remove(ev);
        finish(server, ev, true);
        d.setDirty();
        pay(server, ev, player);
        syncAll(server);
    }

    public static void nestDestroyed(MinecraftServer server, UUID id, @Nullable ServerPlayer player, BlockPos pos) {
        WorldEventData d = WorldEventData.get(server);
        WorldEvent ev = find(d, id);
        if (ev == null) {
            return;
        }
        d.events.remove(ev);
        finish(server, ev, player != null);
        d.setDirty();
        ServerLevel ow = server.overworld();
        if (player != null) {
            LootParams params = new LootParams.Builder(ow).withParameter(LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.GIFT);
            for (ItemStack s : server.getLootData().getLootTable(LOOT_NEST).getRandomItems(params)) {
                net.minecraft.world.Containers.dropItemStack(ow, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, s);
            }
            pay(server, ev, player);
        } else {
            say(server, Component.translatable("message.tacztycoon.event.nest_gone").withStyle(ChatFormatting.GRAY));
        }
        syncAll(server);
    }

    private static void pay(MinecraftServer server, WorldEvent ev, ServerPlayer player) {
        double dollars = ev.type.reward * TycoonConfig.COMMON.eventRewardMultiplier.get()
                * com.tacztycoon.finale.FinaleManager.endlessMultiplier(server);
        long paid = 0;
        if (dollars > 0) {
            paid = EconomyService.payForGoods(server, player.getUUID(), Money.toCents(dollars), 1.0D, IncomeLog.Source.BOUNTIES);
            EconomyService.sync(player);
        }
        say(server, radio().append(Component.translatable("message.tacztycoon.event.secured", player.getDisplayName(),
                Component.translatable("event.tacztycoon." + ev.type.id), Money.format(paid)).withStyle(ev.type.chat)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.2F);
        CompoundTagHolder.bump(player);
        TycoonTrigger.fire(player, ev.type.id);
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: {} secured by {}", ev.type.id, player.getName().getString());
    }

    /** Called off: guards and vehicles nobody is near are taken away; crates stay (without the reward). */
    private static void expire(ServerLevel ow, WorldEvent ev) {
        for (UUID u : ev.mobs) {
            Entity e = ow.getEntity(u);
            if (e != null && !anyoneNear(ow, e.blockPosition(), 48.0D)) {
                for (Entity crew : new ArrayList<>(e.getPassengers())) {
                    crew.discard();
                }
                e.discard();
            }
        }
        if (ow.isLoaded(ev.target)) {
            BlockState s = ow.getBlockState(ev.target);
            if (s.is(ModBlocks.SUPPLY_CRATE.get())) {
                if (ow.getBlockEntity(ev.target) instanceof SupplyCrateBlockEntity be) {
                    be.setEvent(null);
                }
                ow.setBlock(ev.target, s.setValue(SupplyCrateBlock.SIGNAL, false), 3);
            }
        }
        finish(ow.getServer(), ev, false); // the crate or nest and everything around it are put back

        say(ow.getServer(), radio().append(Component.translatable("message.tacztycoon.event.expired",
                Component.translatable("event.tacztycoon." + ev.type.id)).withStyle(ChatFormatting.GRAY)));
        TaczTycoon.LOGGER.info("TaCZ Tycoon world event: {} at {} expired", ev.type.id, ev.target.toShortString());
    }

    /** The event is over: queue putting the world back the way it was. */
    private static void finish(MinecraftServer server, WorldEvent ev, boolean secured) {
        dropBar(ev.id);
        long now = server.overworld().getGameTime();
        // secured: give the winner a minute, then put things back; their crate stays until emptied, or 10 minutes more
        EventCleanup c = new EventCleanup(ev.type.id, ev.target, now + (secured ? 1200L : 0L), now + (secured ? 13200L : 2400L), secured);
        c.changes.addAll(ev.changes);
        if (c.changes.isEmpty() && ev.stage != WorldEvent.ANNOUNCED && ev.type != WorldEventType.BOUNTY && ev.type != WorldEventType.RELAY) {
            // an event from before blocks were remembered: at least take its crate or nest away
            CompoundTag t = new CompoundTag();
            t.putLong("Pos", ev.target.asLong());
            t.put("Was", NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()));
            t.putString("Placed", String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(
                    ev.type == WorldEventType.OUTBREAK ? ModBlocks.ZOMBIE_NEST.get() : ModBlocks.SUPPLY_CRATE.get())));
            c.changes.add(t);
        }
        WorldEventData d = WorldEventData.get(server);
        d.cleanups.add(c);
        d.setDirty();
    }

    /**
     * Puts back what an event changed, newest first. A block somebody has since changed is left as it is. Waits while the
     * spot is unloaded or someone is standing in it (until {@link EventCleanup#hardDue}); a secured crate that still holds
     * loot stays until its owner empties it (it then vanishes by itself) or until the hard deadline. True when done.
     */
    private static boolean restore(ServerLevel ow, EventCleanup c, long now) {
        boolean hard = now >= c.hardDue;
        if (!ow.isLoaded(c.target) || (!hard && anyoneNear(ow, c.target, 24.0D))) {
            return false;
        }
        for (CompoundTag t : c.changes) {
            if (!ow.isLoaded(BlockPos.of(t.getLong("Pos")))) {
                return false;
            }
        }
        net.minecraft.core.HolderGetter<net.minecraft.world.level.block.Block> blocks = ow.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
        int put = 0;
        int left = 0;
        boolean waiting = false;
        for (int i = c.changes.size() - 1; i >= 0; i--) {
            CompoundTag t = c.changes.get(i);
            BlockPos pos = BlockPos.of(t.getLong("Pos"));
            BlockState current = ow.getBlockState(pos);
            net.minecraft.world.level.block.Block placed = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation(t.getString("Placed")));
            if (placed == null || !current.is(placed)) {
                c.changes.remove(i); // gone already, or someone built or dug here since: leave it be
                left++;
                continue;
            }
            if (ow.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
                boolean keep = c.secured && !be.emptyNow() && !(hard && !anyoneNear(ow, pos, 32.0D));
                if (keep) {
                    waiting = true;
                    continue;
                }
                be.discardContents();
            }
            ow.setBlock(pos, NbtUtils.readBlockState(blocks, t.getCompound("Was")), 3);
            c.changes.remove(i);
            put++;
        }
        if (put > 0) {
            ow.sendParticles(ParticleTypes.POOF, c.target.getX() + 0.5D, c.target.getY() + 0.5D, c.target.getZ() + 0.5D, 12, 1.5D, 0.3D,
                    1.5D, 0.01D);
            TaczTycoon.LOGGER.info("TaCZ Tycoon world event: put back {} blocks of the {} at {} ({} changed since, left as they are)",
                    put, c.type, c.target.toShortString(), left);
        }
        return !waiting && c.changes.isEmpty();
    }

    public static boolean active(@Nullable MinecraftServer server, UUID id) {
        return server != null && find(WorldEventData.get(server), id) != null;
    }

    public static void landed(@Nullable MinecraftServer server, UUID id, BlockPos pos, BlockState was) {
        if (server == null) {
            return;
        }
        WorldEventData d = WorldEventData.get(server);
        WorldEvent ev = find(d, id);
        if (ev != null) {
            ev.target = pos;
            remember(ev, pos, was, ModBlocks.SUPPLY_CRATE.get().defaultBlockState());
            ev.stage = WorldEvent.PLACED;
            d.setDirty();
            syncAll(server);
            TaczTycoon.LOGGER.info("TaCZ Tycoon world event: the supply drop landed at {}", pos.toShortString());
        }
    }

    // =================================================================================================================
    // commands
    // =================================================================================================================
    public static List<String> describe(MinecraftServer server) {
        WorldEventData d = WorldEventData.get(server);
        long now = server.overworld().getGameTime();
        List<String> out = new ArrayList<>();
        for (WorldEvent ev : d.events) {
            out.add(ev.type.id + " at " + ev.target.toShortString() + " (stage " + ev.stage + ", " + ev.mobs.size() + " guards, "
                    + Math.max(0, (ev.expires - now) / 20) + " s left)");
        }
        out.add("next event in " + Math.max(0, (d.next - now) / 20) + " s; " + d.started + " started so far");
        return out;
    }

    public static int clearAll(MinecraftServer server) {
        WorldEventData d = WorldEventData.get(server);
        int n = d.events.size();
        for (WorldEvent ev : new ArrayList<>(d.events)) {
            d.events.remove(ev);
            expire(server.overworld(), ev);
        }
        d.setDirty();
        syncAll(server);
        return n;
    }

    public static void skipWait(MinecraftServer server) {
        WorldEventData d = WorldEventData.get(server);
        d.next = server.overworld().getGameTime();
        d.setDirty();
    }

    // =================================================================================================================
    // helpers
    // =================================================================================================================
    @Nullable
    private static WorldEvent find(WorldEventData d, UUID id) {
        for (WorldEvent ev : d.events) {
            if (ev.id.equals(id)) {
                return ev;
            }
        }
        return null;
    }

    private static boolean anyoneNear(ServerLevel ow, BlockPos p, double r) {
        for (ServerPlayer pl : ow.players()) {
            if (pl.isAlive() && !pl.isSpectator() && pl.distanceToSqr(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D) < r * r) {
                return true;
            }
        }
        return false;
    }

    /** The first open spot above solid ground in a column. */
    static BlockPos ground(ServerLevel ow, BlockPos p) {
        int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        return new BlockPos(p.getX(), y, p.getZ());
    }

    /** Open, dry, fairly flat ground 60-130 blocks from a spot, in loaded chunks. */
    @Nullable
    private static BlockPos findSite(ServerLevel ow, BlockPos around, boolean flat) {
        RandomSource r = ow.random;
        for (int attempt = 0; attempt < 40; attempt++) {
            double a = r.nextDouble() * Math.PI * 2.0D;
            double dist = 60 + r.nextDouble() * 70;
            int x = around.getX() + (int) Math.round(Math.cos(a) * dist);
            int z = around.getZ() + (int) Math.round(Math.sin(a) * dist);
            if (!ow.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }
            BlockPos g = ground(ow, new BlockPos(x, 0, z));
            if (!ow.getFluidState(g).isEmpty() || !ow.getFluidState(g.below()).isEmpty()
                    || !ow.getBlockState(g.below()).isFaceSturdy(ow, g.below(), Direction.UP)) {
                continue;
            }
            boolean ok = true;
            int spread = flat ? 8 : 3;
            for (int[] o : new int[][]{{spread, 0}, {-spread, 0}, {0, spread}, {0, -spread}}) {
                BlockPos q = new BlockPos(x + o[0], 0, z + o[1]);
                if (!ow.hasChunkAt(q) || Math.abs(ground(ow, q).getY() - g.getY()) > (flat ? 2 : 4)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                return g;
            }
        }
        return null;
    }

    private static MutableComponent radio() {
        return Component.translatable("message.tacztycoon.event.radio").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD)
                .append(Component.literal(" ").withStyle(ChatFormatting.RESET));
    }

    private static void announce(ServerLevel ow, WorldEvent ev) {
        for (ServerPlayer p : ow.players()) {
            double dx = ev.pos.getX() - p.getX(), dz = ev.pos.getZ() - p.getZ();
            int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            p.sendSystemMessage(radio().append(Component.translatable("message.tacztycoon.event." + ev.type.id, dist,
                    Component.translatable("direction.tacztycoon." + compass(dx, dz)), ev.pos.getX(), ev.pos.getZ()).withStyle(ev.type.chat)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(com.tacztycoon.registry.ModSounds.RADIO.get()),
                    SoundSource.PLAYERS, p.getX(), p.getEyeY(), p.getZ(), 0.9F, 1.0F, ow.random.nextLong()));
        }
    }

    /** n, ne, e, se, s, sw, w or nw (north is -Z). */
    public static String compass(double dx, double dz) {
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        int i = (int) Math.floorMod(Math.round(deg / 45.0D), 8);
        return new String[]{"n", "ne", "e", "se", "s", "sw", "w", "nw"}[i];
    }

    private static void say(MinecraftServer server, Component c) {
        for (ServerPlayer p : server.overworld().players()) {
            p.sendSystemMessage(c);
        }
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sync(p);
        }
    }

    public static void sync(ServerPlayer p) {
        List<WorldEventsPacket.Entry> list = new ArrayList<>();
        if (p.level() == p.server.overworld()) {
            for (WorldEvent ev : WorldEventData.get(p.server).events) {
                list.add(new WorldEventsPacket.Entry(ev.id, ev.type.ordinal(), ev.target.getX(), ev.target.getY(), ev.target.getZ(),
                        ev.expires, Money.toCents(ev.type.reward * TycoonConfig.COMMON.eventRewardMultiplier.get())));
            }
        }
        TycoonNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new WorldEventsPacket(list, p.server.overworld().getGameTime()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
        }
    }

    /** Counts secured events per player (for the advancement). */
    private static final class CompoundTagHolder {
        static void bump(ServerPlayer p) {
            int n = p.getPersistentData().getInt("TycoonEvents") + 1;
            p.getPersistentData().putInt("TycoonEvents", n);
            TycoonTrigger.fire(p, "world_event", n);
        }
    }
}
