package com.tacztycoon.wave;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.entity.enemy.EnemyKind;
import com.tacztycoon.entity.enemy.TycoonEnemy;
import com.tacztycoon.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Zombie waves: a horde of armed undead in rising waves around a group of players, with a boss bar, a Warlord at the
 * end and cash plus loot for every player who sees it through. Started by a War Horn, by command, or on its own every
 * few nights (horde nights).
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class WaveManager {
    private static final Map<UUID, Wave> WAVES = new LinkedHashMap<>();
    /** Breach test: the juggernaut's target (kept on it each check, like a horde keeps going for its player). */
    private static final Map<UUID, UUID> BREACH_TARGETS = new java.util.HashMap<>();
    public static final ResourceLocation REWARD_LOOT = TaczTycoon.id("gameplay/horde_reward");

    private WaveManager() {
    }

    public static Collection<Wave> active() {
        return WAVES.values();
    }

    @Nullable
    public static Wave byId(@Nullable UUID id) {
        return id == null ? null : WAVES.get(id);
    }

    /** Any wave or horde in progress (world events wait for it to end). */
    public static boolean anyActive() {
        return !WAVES.isEmpty();
    }

    @Nullable
    public static Wave waveOf(ServerPlayer player) {
        for (Wave w : WAVES.values()) {
            if (w.players.contains(player.getUUID())) {
                return w;
            }
        }
        return null;
    }

    /** Starts waves around a player (and everyone within 48 blocks who isn't in a wave already). */
    @Nullable
    public static Wave start(ServerPlayer leader, int waves, boolean hordeNight) {
        if (waveOf(leader) != null) {
            return null;
        }
        Wave w = new Wave(UUID.randomUUID(), leader.serverLevel(), leader.blockPosition(), Math.max(1, waves), hordeNight);
        for (ServerPlayer p : leader.serverLevel().players()) {
            if (p == leader || (p.distanceToSqr(leader) < 48 * 48 && waveOf(p) == null && fighting(p))) {
                w.join(p);
            }
        }
        WAVES.put(w.id, w);
        w.begin();
        return w;
    }

    /**
     * The final siege of Operation Last Stand: waves at the landing zone for every fighting player within 96 blocks of it, at
     * the highest horde level, a Warlord halfway and the Overlord at the end, zombie vehicles from the 2nd wave.
     */
    public static Wave startFinale(ServerPlayer leader, BlockPos lz, int waves) {
        if (finaleWave() != null) {
            return null;
        }
        ServerLevel level = leader.server.overworld();
        Wave w = new Wave(UUID.randomUUID(), level, lz, Math.max(2, waves), true);
        w.finale = true;
        w.tier = Math.max(w.tier, 9);
        for (ServerPlayer p : level.players()) {
            if (p == leader || (p.blockPosition().distSqr(lz) < 96 * 96 && fighting(p))) {
                Wave old = waveOf(p);
                if (old != null && old != w) {
                    old.end(false, Component.translatable("message.tacztycoon.finale.takes_over"));
                }
                w.join(p);
            }
        }
        WAVES.put(w.id, w);
        w.begin();
        return w;
    }

    /** The running final siege, if any. */
    @Nullable
    public static Wave finaleWave() {
        for (Wave w : WAVES.values()) {
            if (w.finale && !w.finished) {
                return w;
            }
        }
        return null;
    }

    /** Spawns one wave's worth of enemies at a spot, for testing (no players needed). */
    public static int test(ServerLevel level, BlockPos pos, int wave) {
        Wave w = new Wave(UUID.randomUUID(), level, pos, wave, false);
        w.wave = wave;
        List<EnemyKind> plan = Wave.plan(wave, w.tier, 1, level.getRandom());
        int n = 0;
        for (EnemyKind k : plan) {
            if (w.spawnOne(k, pos) != null) {
                n++;
            }
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon wave test: spawned {} of {} enemies for wave {} at horde level {} ({})", n, plan.size(), wave,
                w.tier, plan);
        return n;
    }

    public static boolean stop(ServerPlayer player) {
        Wave w = waveOf(player);
        if (w == null) {
            return false;
        }
        w.end(false, Component.translatable("message.tacztycoon.wave_stopped"));
        return true;
    }

    public static int stopAll() {
        int n = WAVES.size();
        for (Wave w : new ArrayList<>(WAVES.values())) {
            w.end(false, Component.translatable("message.tacztycoon.wave_stopped"));
        }
        return n;
    }

    /**
     * Breach test: a juggernaut in a late-horde wave (no players needed) near a spot. It goes for whatever it can target
     * there and breaks through weak blocks in its way. The test wave ends by itself after 30 seconds.
     */
    @Nullable
    public static TycoonEnemy breachTest(ServerLevel level, BlockPos pos) {
        Wave w = new Wave(UUID.randomUUID(), level, pos, 1, true);
        w.tier = 99;
        w.wave = 1;
        w.lonelyTicks = -1200; // no players near: give it a minute and a half before the test wave gives up
        w.holdTicks = 20 * 30; // and it stays up for its 30 seconds whatever happens to the juggernaut
        WAVES.put(w.id, w);
        BlockPos spot = findSpot(level, pos, level.getRandom(), 4, 7);
        TycoonEnemy mob = w.spawnOne(EnemyKind.JUGGERNAUT, spot != null ? spot : pos);
        List<net.minecraft.world.entity.LivingEntity> shutIn = new ArrayList<>(level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(6.0D), e -> e.isAlive() && !(e instanceof net.minecraft.world.entity.monster.Enemy)));
        if (shutIn.isEmpty()) {
            // nobody there: shut a villager in at the spot (stand it on the block above)
            net.minecraft.world.entity.npc.Villager v = EntityType.VILLAGER.create(level);
            if (v != null) {
                v.moveTo(pos.getX() + 0.5D, pos.getY() + 1, pos.getZ() + 0.5D, 0.0F, 0.0F);
                v.setNoAi(true);
                v.setPersistenceRequired();
                level.addFreshEntity(v);
                shutIn.add(v);
            }
        }
        if (mob != null && !shutIn.isEmpty()) {
            // hordes are told who to go for (no line of sight needed); here it is whoever is shut in near the spot
            mob.setTarget(shutIn.get(0));
            BREACH_TARGETS.put(mob.getUUID(), shutIn.get(0).getUUID());
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon breach test at {}: {}, {} shut in, target {}", pos.toShortString(), mob != null ? "juggernaut at "
                + mob.blockPosition().toShortString() : "no juggernaut", shutIn.size(), mob == null || mob.getTarget() == null ? "none"
                : mob.getTarget().getType().getDescriptionId());
        return mob;
    }

    /** A zombie vehicle of a wave was wrecked. */
    public static void vehicleDestroyed(com.tacztycoon.vehicle.VehicleEntity v) {
        Wave w = v.wave() == null ? null : WAVES.get(v.wave());
        if (w != null && w.alive.remove(v.getUUID())) {
            w.killed++;
        }
    }

    /** Spawns a zombie-crewed vehicle near a spot, for testing. */
    @Nullable
    public static com.tacztycoon.vehicle.VehicleEntity testVehicle(ServerLevel level, BlockPos pos, com.tacztycoon.vehicle.VehicleType type) {
        Wave w = new Wave(UUID.randomUUID(), level, pos, 1, false);
        return w.spawnVehicle(type, pos, 8, 14);
    }

    /** A mob summoned into an existing wave (the Warlord's reinforcements). */
    public static void adopt(TycoonEnemy mob) {
        Wave w = mob.wave() == null ? null : WAVES.get(mob.wave());
        if (w != null) {
            w.alive.add(mob.getUUID());
            w.total++;
        }
    }

    static boolean fighting(ServerPlayer p) {
        GameType mode = p.gameMode.getGameModeForPlayer();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    // ------------------------------------------------------------------------------------------------ events
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Wave w : new ArrayList<>(WAVES.values())) {
            w.tick();
            if (w.finished) {
                WAVES.remove(w.id);
            }
        }
        hordeNights(server);
        if (server.getTickCount() % 100 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                sendHordeInfo(p);
            }
        }
    }

    /** The day (of the overworld clock) whose night is the next horde night, from this day on; -1 if there are none. */
    public static long nextHordeDay(long day) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        if (every <= 0) {
            return -1L;
        }
        for (long d = day; d <= day + every + firstHordeNight() + 2L; d++) {
            if (hordeNumber(d) > 0) {
                return d;
            }
        }
        return -1L;
    }

    /** Tells a player's game when the next horde night is (for the countdown, the red sky and the music). */
    public static void sendHordeInfo(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        long day = level.getDayTime() / 24000L;
        boolean on = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
        long next = on ? nextHordeDay(day) : -1L;
        com.tacztycoon.network.TycoonNetwork.sendTo(player, new com.tacztycoon.network.HordeInfoPacket(next,
                next < 0 ? 0 : (int) hordeNumber(next), next < 0 ? 0 : hordeNightWaves(next)));
    }

    @SubscribeEvent
    public static void onLoginHorde(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            sendHordeInfo(p);
        }
    }

    @SubscribeEvent
    public static void onDimensionHorde(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            sendHordeInfo(p);
        }
    }

    private static void hordeNights(MinecraftServer server) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        ServerLevel level = server.overworld();
        if (every <= 0 || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) {
            return;
        }
        long time = level.getDayTime();
        long day = time / 24000L;
        long tod = time % 24000L;
        if (hordeNumber(day) < 1) {
            return;
        }
        if (tod == 1000L) {
            for (ServerPlayer p : level.players()) {
                p.sendSystemMessage(Component.translatable("message.tacztycoon.horde_warning").withStyle(ChatFormatting.RED));
            }
        } else if (tod == 13000L) {
            for (ServerPlayer p : level.players()) {
                if (fighting(p) && waveOf(p) == null) {
                    start(p, hordeNightWaves(day), true);
                }
            }
        }
    }

    /**
     * Waves on the horde night that falls on this day: hordeStartWaves the first time, then one more every hordeWaveEvery
     * horde nights, up to hordeWaves.
     */
    public static int hordeNightWaves(long day) {
        int max = TycoonConfig.COMMON.hordeWaves.get();
        int startWaves = TycoonConfig.COMMON.hordeStartWaves.get();
        if (startWaves <= 0) {
            return max;
        }
        long nth = Math.max(1, hordeNumber(day));   // 1 for the first horde night
        long step = Math.max(1, TycoonConfig.COMMON.hordeWaveEvery.get());
        return (int) Math.max(1, Math.min(max, startWaves + (nth - 1) / step));
    }

    /** How many horde nights came before this day (the night that ends this day not counted). */
    public static int hordesPassed(long day) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        int first = firstHordeNight();
        if (every <= 0 || day < first) {
            return 0;
        }
        return (int) Math.min(1000, (day - first) / every + 1);
    }

    /** The horde level of waves started on this day: the horde night's number on a horde night, else the hordes so far. */
    public static int hordeLevel(long day, boolean hordeNight) {
        long n = hordeNight ? hordeNumber(day) : 0;
        return (int) Math.max(1, n > 0 ? n : hordesPassed(day));
    }

    /** Extra health for armed undead outside waves: a little more for every horde night survived. */
    public static double levelBoost(long day) {
        return Math.min(0.4D, 0.04D * hordesPassed(day));
    }

    /** How big waves are at a horde level: hordeStartSize at the first, growing 10% a horde night to full size. */
    public static double levelSize(int tier) {
        return Math.min(1.0D, TycoonConfig.COMMON.hordeStartSize.get() + 0.1D * Math.max(0, tier - 1));
    }

    /** The night of the first horde (1-based). */
    public static int firstHordeNight() {
        int first = TycoonConfig.COMMON.hordeFirstNight.get();
        return first > 0 ? first : Math.max(1, TycoonConfig.COMMON.hordeNightInterval.get());
    }

    /** Which horde night falls on this day (1 = the first), or 0 if this day's night is not a horde night. */
    public static long hordeNumber(long day) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        long night = day + 1;
        int first = firstHordeNight();
        if (every <= 0 || night < Math.max(2, first) || (night - first) % every != 0) {
            return 0;
        }
        return (night - first) / every + 1;
    }

    /** True from dusk on a horde night until the next morning. */
    public static boolean isHordeNight(net.minecraft.world.level.Level level) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        if (every <= 0) {
            return false;
        }
        long time = level.getDayTime();
        return hordeNumber(time / 24000L) > 0 && time % 24000L >= 12000L;
    }

    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        int every = TycoonConfig.COMMON.hordeNightInterval.get();
        int from = TycoonConfig.COMMON.armedUndeadFromDay.get();
        TaczTycoon.LOGGER.info("TaCZ Tycoon danger curve: armed undead from day {} (all of them from day {}), kinds appear {}x later,"
                        + " first horde on night {}, then every {} nights, with {} to {} waves (one more every {} horde nights)", from,
                from + TycoonConfig.COMMON.armedUndeadRampDays.get(), TycoonConfig.COMMON.enemyDayScale.get(), firstHordeNight(), every,
                hordeNightWaves(firstHordeNight() - 1L), TycoonConfig.COMMON.hordeWaves.get(), TycoonConfig.COMMON.hordeWaveEvery.get());
    }

    @SubscribeEvent
    public static void onSleep(net.minecraftforge.event.entity.player.PlayerSleepInBedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !TycoonConfig.COMMON.noSleepOnHordeNights.get()) {
            return;
        }
        if (waveOf(player) != null || (player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD
                && isHordeNight(player.level()))) {
            event.setResult(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.tacztycoon.horde_no_sleep").withStyle(ChatFormatting.RED), true);
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} cannot sleep, the horde is coming", player.getGameProfile().getName());
        }
    }

    /** Lowest priority, and only deaths nobody cancelled: a mob that cheats death (a totem, a revive) still counts as alive. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof TycoonEnemy mob && mob.wave() != null) {
            Wave w = WAVES.get(mob.wave());
            if (w != null && w.alive.remove(mob.getUUID())) {
                w.killed++;
            }
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        for (Wave w : WAVES.values()) {
            w.bar.removeAllPlayers();
        }
        WAVES.clear();
    }

    // ------------------------------------------------------------------------------------------------ a wave
    public static final class Wave {
        final UUID id;
        final ServerLevel level;
        final BlockPos center;
        final int maxWaves;
        final boolean hordeNight;
        /** The horde level: 1 on the first horde night, 2 on the second and so on; decides which kinds come and how many. */
        int tier;
        /** The final siege of Operation Last Stand (center = the landing zone). */
        boolean finale;
        final Set<UUID> players = new HashSet<>();
        final Set<UUID> alive = new HashSet<>();
        final ServerBossEvent bar;
        int wave;
        int total;
        int killed;
        final List<EnemyKind> queue = new ArrayList<>();
        final List<com.tacztycoon.vehicle.VehicleType> vehicleQueue = new ArrayList<>();
        int spawnDelay;
        int vehicleDelay;
        int breakTicks;
        int lonelyTicks;
        int checkTicks;
        /** A test wave stays up this long, even with nobody left in it (the breach test). */
        int holdTicks;
        /** How many checks in a row each member could not be found (unloaded for a moment, or gone for good). */
        final java.util.Map<UUID, Integer> missing = new java.util.HashMap<>();
        boolean finished;

        Wave(UUID id, ServerLevel level, BlockPos center, int maxWaves, boolean hordeNight) {
            this.id = id;
            this.level = level;
            this.center = center;
            this.maxWaves = maxWaves;
            this.hordeNight = hordeNight;
            this.tier = hordeLevel(level.getDayTime() / 24000L, hordeNight);
            this.bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        }

        public int wave() {
            return wave;
        }

        public int tier() {
            return tier;
        }

        public boolean isFinale() {
            return finale;
        }

        public int maxWaves() {
            return maxWaves;
        }

        public int remaining() {
            return alive.size() + queue.size() + vehicleQueue.size();
        }

        void join(ServerPlayer p) {
            players.add(p.getUUID());
            bar.addPlayer(p);
        }

        List<ServerPlayer> online() {
            List<ServerPlayer> out = new ArrayList<>();
            for (UUID u : players) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
                if (p != null) {
                    out.add(p);
                }
            }
            return out;
        }

        void begin() {
            if (hordeNight) {
                // the air-raid siren, heard the same wherever each player stands
                for (ServerPlayer p : online()) {
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                            net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                                    com.tacztycoon.registry.ModSounds.HORDE_SIREN.get()),
                            SoundSource.HOSTILE, p.getX(), p.getEyeY(), p.getZ(), 1.0F, 1.0F, level.getRandom().nextLong()));
                }
            }
            say(Component.translatable(finale ? "message.tacztycoon.finale.waves" : hordeNight ? "message.tacztycoon.horde_night"
                    : "message.tacztycoon.wave_begin", maxWaves).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            next();
        }

        void next() {
            wave++;
            queue.clear();
            queue.addAll(plan(wave, tier, Math.max(1, players.size()), level.getRandom()));
            if (wave == maxWaves && maxWaves >= (hordeNight ? 4 : 3)) {
                queue.add(boss());
            }
            if (finale && wave == (maxWaves + 1) / 2) {
                queue.add(EnemyKind.WARLORD);
            }
            vehicleQueue.clear();
            vehicleQueue.addAll(vehiclePlan());
            vehicleDelay = 100;
            total = queue.size() + vehicleQueue.size();
            killed = 0;
            spawnDelay = 20;
            level.playSeededSound(null, center.getX(), center.getY(), center.getZ(), SoundEvents.RAID_HORN, SoundSource.HOSTILE,
                    64.0F, 1.0F, level.getRandom().nextLong());
            for (ServerPlayer p : online()) {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                        Component.translatable("message.tacztycoon.wave_title", wave, maxWaves).withStyle(ChatFormatting.DARK_RED)));
            }
            updateBar();
        }

        /**
         * Zombie vehicles on late horde nights: technicals from enemyVehiclesFromNight (wave 2+), utility trucks a week later
         * (wave 3+), APCs two weeks later (wave 4+) and a tank on the last wave three weeks later.
         */
        List<com.tacztycoon.vehicle.VehicleType> vehiclePlan() {
            List<com.tacztycoon.vehicle.VehicleType> out = new ArrayList<>();
            if (!hordeNight || !TycoonConfig.COMMON.enemyVehicles.get()) {
                return out;
            }
            if (finale) {
                if (wave >= 2) {
                    out.add(com.tacztycoon.vehicle.VehicleType.TECHNICAL);
                }
                if (wave >= 4) {
                    out.add(com.tacztycoon.vehicle.VehicleType.UTILITY_TRUCK);
                }
                if (wave >= 6) {
                    out.add(com.tacztycoon.vehicle.VehicleType.APC);
                }
                if (wave >= 8 && (wave % 2 == 0 || wave == maxWaves)) {
                    out.add(com.tacztycoon.vehicle.VehicleType.BATTLE_TANK);
                }
                return out;
            }
            long night = level.getDayTime() / 24000L + 1;
            int from = TycoonConfig.COMMON.enemyVehiclesFromNight.get();
            if (night >= from && wave >= 2) {
                out.add(com.tacztycoon.vehicle.VehicleType.TECHNICAL);
                if (wave >= 4 && players.size() > 1) {
                    out.add(com.tacztycoon.vehicle.VehicleType.TECHNICAL);
                }
            }
            if (night >= from + 7 && wave >= 3) {
                out.add(com.tacztycoon.vehicle.VehicleType.UTILITY_TRUCK);
            }
            if (night >= from + 14 && wave >= 4) {
                out.add(com.tacztycoon.vehicle.VehicleType.APC);
            }
            if (night >= from + 21 && wave == maxWaves) {
                out.add(com.tacztycoon.vehicle.VehicleType.BATTLE_TANK);
            }
            return out;
        }

        /** The last wave's boss: the Overlord on long hordes and on late horde nights, otherwise the Warlord. */
        EnemyKind boss() {
            long day = level.getDayTime() / 24000L;
            int from = TycoonConfig.COMMON.overlordFromDay.get();
            boolean overlord = finale || maxWaves >= 7 || (hordeNight && from >= 0 && day >= from);
            return overlord ? EnemyKind.OVERLORD : EnemyKind.WARLORD;
        }

        /**
         * How likely each enemy is in a wave: gunners early, elites and specialists in later waves, and the heavy kinds only once
         * a few horde nights have passed (shock troopers from the 2nd, juggernauts and soul reapers from the 3rd, blaze and frost
         * troopers from the 4th, demolishers from the 5th).
         */
        static int weight(EnemyKind k, int wave, int tier) {
            return switch (k) {
                case GUNNER -> Math.max(12, 60 - 8 * wave);
                case SOLDIER -> wave >= 2 || tier >= 2 ? 12 + 3 * wave : 0;
                case SHOCK_TROOPER -> tier >= 2 && wave >= 2 ? 2 + wave : 0;
                case JUGGERNAUT -> tier >= 3 && wave >= 3 ? 2 * wave - 2 : 0;
                case SOUL_REAPER -> tier >= 3 && wave >= 3 ? 1 + wave : 0;
                case BLAZE_TROOPER, FROST_RAIDER -> tier >= 4 && wave >= 3 ? 5 : 0;
                case DEMOLISHER -> tier >= 5 && wave >= 4 ? 1 + wave / 2 : 0;
                case RIOT_GUARD -> tier >= 2 && wave >= 2 ? 1 + wave : 0;
                case FIELD_MEDIC -> tier >= 2 && wave >= 2 ? 2 + wave / 2 : 0;
                case COMMISSAR -> tier >= 3 && wave >= 3 ? 2 : 0;
                case WARLORD, OVERLORD -> 0;
            };
        }

        /** What a wave is made of: more and tougher enemies as it goes on, on later horde nights, and with more players. */
        static List<EnemyKind> plan(int wave, int tier, int players, RandomSource random) {
            double size = TycoonConfig.COMMON.waveSizeMultiplier.get() * (1.0D + 0.5D * (players - 1)) * levelSize(tier);
            int count = Math.max(2, (int) Math.round((4 + wave * 2.0D) * size));
            int total = 0;
            for (EnemyKind k : EnemyKind.values()) {
                total += weight(k, wave, tier);
            }
            List<EnemyKind> out = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int r = random.nextInt(Math.max(1, total));
                EnemyKind pick = EnemyKind.GUNNER;
                for (EnemyKind k : EnemyKind.values()) {
                    r -= weight(k, wave, tier);
                    if (r < 0) {
                        pick = k;
                        break;
                    }
                }
                out.add(pick);
            }
            return out;
        }

        void tick() {
            List<ServerPlayer> online = online();
            // everyone gone, dead for long, or far away: the horde wins
            boolean anyone = false;
            int hold = finale ? 64 : 160; // the final siege must be fought at the landing zone
            for (ServerPlayer p : online) {
                if (p.isAlive() && p.level() == level && p.blockPosition().distSqr(center) < hold * hold) {
                    anyone = true;
                }
            }
            lonelyTicks = anyone ? 0 : lonelyTicks + 1;
            if (lonelyTicks > 20 * 30 && holdTicks <= 0) {
                end(false, Component.translatable("message.tacztycoon.wave_failed", wave, maxWaves));
                return;
            }
            // mobs that were unloaded or removed some other way stop counting after a while
            if (++checkTicks >= 100) {
                checkTicks = 0;
                alive.removeIf(u -> {
                    Entity e = level.getEntity(u);
                    if (e != null && e.isAlive()) {
                        missing.remove(u);
                        return false;
                    }
                    if (e != null) {
                        missing.remove(u);
                        return true; // dead or discarded
                    }
                    // not found: often a chunk loading its entities, or a lagging server catching up; give it 15 seconds
                    int n = missing.merge(u, 1, Integer::sum);
                    if (n >= 3) {
                        missing.remove(u);
                        return true;
                    }
                    return false;
                });
                retarget(online);
            }
            if (breakTicks > 0) {
                if (--breakTicks == 0) {
                    next();
                }
                return;
            }
            if (!queue.isEmpty() && --spawnDelay <= 0) {
                spawnDelay = 12 + level.getRandom().nextInt(10);
                ServerPlayer near = online.isEmpty() ? null : online.get(level.getRandom().nextInt(online.size()));
                BlockPos around = near != null && near.level() == level ? near.blockPosition() : center;
                for (int i = 0; i < 2 && !queue.isEmpty(); i++) {
                    EnemyKind k = queue.get(0);
                    if (spawnOne(k, around) != null) {
                        queue.remove(0);
                    } else if (level.getRandom().nextInt(8) == 0) {
                        queue.remove(0); // nowhere to stand: drop it rather than stall the wave
                        total--;
                    }
                }
            }
            if (!vehicleQueue.isEmpty() && --vehicleDelay <= 0) {
                vehicleDelay = 160 + level.getRandom().nextInt(80);
                ServerPlayer near = online.isEmpty() ? null : online.get(level.getRandom().nextInt(online.size()));
                BlockPos around = near != null && near.level() == level ? near.blockPosition() : center;
                if (spawnVehicle(vehicleQueue.get(0), around, 30, 46) != null) {
                    vehicleQueue.remove(0);
                } else if (level.getRandom().nextInt(6) == 0) {
                    vehicleQueue.remove(0); // no flat ground for it: drop it rather than stall the wave
                    total--;
                }
            }
            updateBar();
            if (holdTicks > 0) {
                holdTicks--;
                if (holdTicks == 0 && alive.isEmpty()) {
                    end(true, Component.translatable("message.tacztycoon.wave_victory", maxWaves));
                }
                return;
            }
            if (queue.isEmpty() && vehicleQueue.isEmpty() && alive.isEmpty()) {
                cleared(online);
            }
        }

        void retarget(List<ServerPlayer> online) {
            for (UUID u : alive) {
                UUID pinned = BREACH_TARGETS.get(u);
                if (pinned != null && level.getEntity(u) instanceof TycoonEnemy mob && level.getEntity(pinned) instanceof net.minecraft.world.entity.LivingEntity t
                        && t.isAlive()) {
                    mob.setTarget(t);
                    continue;
                }
                if (level.getEntity(u) instanceof TycoonEnemy mob && (mob.getTarget() == null || !mob.getTarget().isAlive())) {
                    ServerPlayer best = null;
                    for (ServerPlayer p : online) {
                        if (p.isAlive() && p.level() == level && fighting(p)
                                && (best == null || p.distanceToSqr(mob) < best.distanceToSqr(mob))) {
                            best = p;
                        }
                    }
                    if (best != null && best.distanceToSqr(mob) < 64 * 64) {
                        mob.setTarget(best);
                    } else if (best != null) {
                        mob.getNavigation().moveTo(best, 1.0D);
                    }
                }
            }
        }

        void cleared(List<ServerPlayer> online) {
            double perWave = TycoonConfig.COMMON.waveRewardCash.get();
            long cents = Money.toCents(perWave * wave * (finale ? 2.0D : com.tacztycoon.finale.FinaleManager.endlessMultiplier(level.getServer())));
            for (ServerPlayer p : online) {
                long paid = EconomyService.payForGoods(p.server, p.getUUID(), cents, 1.0D, com.tacztycoon.economy.IncomeLog.Source.BOUNTIES);
                p.sendSystemMessage(Component.translatable("message.tacztycoon.wave_cleared", wave, maxWaves, Money.format(paid))
                        .withStyle(ChatFormatting.GOLD));
                EconomyService.sync(p);
            }
            if (wave >= maxWaves) {
                for (ServerPlayer p : online) {
                    reward(p);
                }
                end(true, Component.translatable("message.tacztycoon.wave_victory", maxWaves));
                return;
            }
            breakTicks = 20 * (finale ? 8 : 12);
            bar.setName(Component.translatable("message.tacztycoon.wave_break", wave + 1, maxWaves));
            bar.setProgress(0.0F);
        }

        void reward(ServerPlayer p) {
            LootTable table = level.getServer().getLootData().getLootTable(REWARD_LOOT);
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, p.position())
                    .withParameter(LootContextParams.THIS_ENTITY, p)
                    .withLuck(p.getLuck() + maxWaves)
                    .create(LootContextParamSets.GIFT);
            for (int roll = 0; roll < Math.max(1, maxWaves / 2); roll++) {
                for (ItemStack stack : table.getRandomItems(params)) {
                    if (!p.getInventory().add(stack)) {
                        p.drop(stack, false);
                    }
                }
            }
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        /** Dawn ends the final siege: what is left of the horde crumbles and the helicopter comes. */
        public void endFinale() {
            if (!finished) {
                end(true, Component.translatable("message.tacztycoon.finale.dawn"));
            }
        }

        void end(boolean won, Component message) {
            if (finished) {
                return;
            }
            TaczTycoon.LOGGER.info("TaCZ Tycoon: wave {} of {} at {} ends ({}), {} of {} killed, {} left", wave, maxWaves, center.toShortString(),
                    message.getString(), killed, total, alive.size());
            say(message.copy().withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED));
            if (won) {
                for (ServerPlayer p : online()) {
                    com.tacztycoon.advancement.TycoonTrigger.fire(p, hordeNight ? "horde_night" : "horde", maxWaves);
                }
            }
            if (!won || finale) {
                // the leftover horde crumbles to dust instead of roaming the world forever
                for (UUID u : alive) {
                    Entity e = level.getEntity(u);
                    if (e != null) {
                        level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                        for (Entity crew : new ArrayList<>(e.getPassengers())) {
                            crew.discard();
                        }
                        e.discard();
                    }
                }
            }
            bar.removeAllPlayers();
            finished = true;
            WAVES.remove(id);
            if (finale) {
                if (won) {
                    com.tacztycoon.finale.FinaleManager.siegeWon(level.getServer());
                } else {
                    com.tacztycoon.finale.FinaleManager.siegeLost(level.getServer());
                }
            }
        }

        void say(Component c) {
            for (ServerPlayer p : online()) {
                p.sendSystemMessage(c);
            }
        }

        void updateBar() {
            if (breakTicks > 0) {
                return;
            }
            int left = remaining();
            bar.setName(Component.translatable("message.tacztycoon.wave_bar", wave, maxWaves, left));
            bar.setProgress(total <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, left / (float) total)));
        }

        /** A zombie-crewed vehicle rolls in from further out; light ones carry an armed undead gunner. */
        @Nullable
        com.tacztycoon.vehicle.VehicleEntity spawnVehicle(com.tacztycoon.vehicle.VehicleType t, BlockPos around, int rMin, int rMax) {
            for (int tries = 0; tries < 6; tries++) {
                BlockPos pos = findSpot(level, around, level.getRandom(), rMin, rMax);
                if (pos == null) {
                    continue;
                }
                com.tacztycoon.vehicle.VehicleEntity v = ModEntities.vehicle(t).create(level);
                if (v == null) {
                    return null;
                }
                float yaw = (float) (Math.atan2(around.getZ() - pos.getZ(), around.getX() - pos.getX()) * 180.0D / Math.PI) - 90.0F;
                v.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, 0.0F);
                if (!level.noCollision(v, v.getBoundingBox().deflate(0.05D))) {
                    continue;
                }
                v.setZombie(true);
                v.setWave(id);
                v.setHealth(t.maxHealth);
                if (!level.addFreshEntity(v)) {
                    return null;
                }
                if (t == com.tacztycoon.vehicle.VehicleType.TECHNICAL || t == com.tacztycoon.vehicle.VehicleType.UTILITY_TRUCK) {
                    TycoonEnemy crew = ModEntities.enemy(t == com.tacztycoon.vehicle.VehicleType.TECHNICAL ? EnemyKind.GUNNER : EnemyKind.SOLDIER)
                            .create(level);
                    if (crew != null) {
                        crew.moveTo(v.getX(), v.getY() + 1.0D, v.getZ(), yaw, 0.0F);
                        crew.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
                        crew.setWave(id);
                        crew.setPersistenceRequired();
                        level.addFreshEntity(crew);
                        v.board(crew, v.seatIndex("gunner"));
                    }
                }
                alive.add(v.getUUID());
                level.sendParticles(ParticleTypes.LARGE_SMOKE, v.getX(), v.getY() + 1, v.getZ(), 30, 1.2, 0.6, 1.2, 0.02);
                say(Component.translatable("message.tacztycoon.enemy_vehicle", Component.translatable("entity.tacztycoon." + t.id))
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
                TaczTycoon.LOGGER.info("TaCZ Tycoon: a zombie {} joins wave {} at {}", t.id, wave, v.blockPosition().toShortString());
                return v;
            }
            return null;
        }

        @Nullable
        TycoonEnemy spawnOne(EnemyKind kind, BlockPos around) {
            BlockPos pos = findSpot(level, around, level.getRandom(), kind.isBoss() ? 14 : 16, 30);
            if (pos == null) {
                return null;
            }
            EntityType<? extends TycoonEnemy> type = ModEntities.enemy(kind);
            TycoonEnemy mob = type.create(level);
            if (mob == null) {
                return null;
            }
            mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.getRandom().nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(mob)) {
                return null;
            }
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
            mob.setWave(id);
            mob.setPersistenceRequired();
            // later waves and later horde nights are a little tougher (bosses half as much: they are tough already)
            double boost = Math.min(0.6D, 0.05D * Math.max(0, wave - 1) + 0.04D * Math.max(0, tier - 1));
            if (kind.isBoss()) {
                boost *= 0.5D;
            }
            boost += 0.2D * Math.max(0, players.size() - 1);
            if (boost > 0 && mob.getAttribute(Attributes.MAX_HEALTH) != null) {
                mob.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(TycoonEnemy.WAVE_BOOST,
                        "Horde wave", boost, AttributeModifier.Operation.MULTIPLY_BASE));
                mob.setHealth(mob.getMaxHealth());
            }
            ServerPlayer target = null;
            for (ServerPlayer p : online()) {
                if (p.isAlive() && p.level() == level && fighting(p) && (target == null || p.distanceToSqr(mob) < target.distanceToSqr(mob))) {
                    target = p;
                }
            }
            if (target != null) {
                mob.setTarget(target);
            }
            if (!level.tryAddFreshEntityWithPassengers(mob)) {
                return null;
            }
            alive.add(mob.getUUID());
            level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1, mob.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
            if (kind.isBoss()) {
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), com.tacztycoon.registry.ModSounds.BOSS_ROAR.get(), SoundSource.HOSTILE, 3.0F,
                        kind == EnemyKind.OVERLORD ? 0.8F : 1.0F);
                say(Component.translatable("message.tacztycoon.boss_arrives", Component.translatable("entity.tacztycoon." + kind.id))
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
            }
            return mob;
        }
    }

    /** Somewhere to stand 16-30 blocks away: on the surface if the player is up there, else in the same cave layer. */
    @Nullable
    public static BlockPos findSpot(ServerLevel level, BlockPos around, RandomSource random, int rMin, int rMax) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = rMin + random.nextDouble() * (rMax - rMin);
            int x = around.getX() + (int) Math.round(Math.cos(a) * r);
            int z = around.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, around.getY(), z))) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - around.getY()) <= 10 && standable(level, new BlockPos(x, top, z))) {
                return new BlockPos(x, top, z);
            }
            for (int dy = 6; dy >= -8; dy--) {
                BlockPos p = new BlockPos(x, around.getY() + dy, z);
                if (standable(level, p)) {
                    return p;
                }
            }
        }
        return null;
    }

    static boolean standable(Level level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getFluidState(feet).isEmpty()
                && !level.getBlockState(feet.below()).is(net.minecraft.world.level.block.Blocks.BEDROCK);
    }
}
