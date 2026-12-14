package com.tacztycoon.finale;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.entity.enemy.EnemyKind;
import com.tacztycoon.network.FinalePacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModItems;
import com.tacztycoon.wave.WaveManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Operation Last Stand, the pack's end goal. An Evac Beacon (built from intel the armed undead carry and the best of every
 * production line) calls the final siege: night falls, ten waves come for the landing zone, and whoever holds it until dawn
 * (or clears every wave) is flown out by helicopter: credits, a medal, and endless mode with richer horde rewards.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class FinaleManager {
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static UUID heliId;
    private static int heliMissing;
    private static int orphanTicks;

    private record Pending(BlockPos pos, long time) {
    }

    private FinaleManager() {
    }

    public static FinaleData data(MinecraftServer server) {
        return FinaleData.get(server);
    }

    /** Extra on horde bounties once someone has been evacuated (endless mode). */
    public static double endlessMultiplier(MinecraftServer server) {
        return data(server).evacuated ? TycoonConfig.COMMON.endlessRewardMultiplier.get() : 1.0D;
    }

    // ---------------------------------------------------------------------------------------------- the beacon
    /** A player used an Evac Beacon: explain, ask to confirm (use again), then pay and start the siege. */
    public static InteractionResult useBeacon(ServerPlayer player, BlockPos pos) {
        MinecraftServer server = player.server;
        FinaleData d = data(server);
        if (!TycoonConfig.COMMON.finaleEnabled.get()) {
            return tell(player, "message.tacztycoon.finale.disabled");
        }
        if (player.level().dimension() != Level.OVERWORLD) {
            return tell(player, "message.tacztycoon.finale.overworld");
        }
        if (d.phase == FinaleData.SIEGE) {
            return tell(player, "message.tacztycoon.finale.running");
        }
        if (d.phase == FinaleData.EVAC) {
            return tell(player, "message.tacztycoon.finale.inbound");
        }
        ServerLevel level = player.serverLevel();
        if (!level.canSeeSky(pos.above())) {
            return tell(player, "message.tacztycoon.finale.sky");
        }
        long cost = Money.toCents(TycoonConfig.COMMON.evacCost.get());
        Pending p = PENDING.get(player.getUUID());
        long now = level.getGameTime();
        if (p == null || !p.pos().equals(pos) || now - p.time() > 200L) {
            PENDING.put(player.getUUID(), new Pending(pos.immutable(), now));
            player.sendSystemMessage(Component.translatable("message.tacztycoon.finale.confirm", Money.format(cost),
                    TycoonConfig.COMMON.siegeWaves.get()).withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }
        PENDING.remove(player.getUUID());
        if (cost > 0 && !Bank.get(server).withdraw(player.getUUID(), cost)) {
            return tell(player, "message.tacztycoon.finale.money", Money.format(cost));
        }
        EconomyService.sync(player);
        start(player, pos, cost);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
        return InteractionResult.SUCCESS;
    }

    /** Starts the final siege at a landing zone (the beacon). Night falls if it is day. */
    public static boolean start(ServerPlayer leader, BlockPos lz, long paid) {
        MinecraftServer server = leader.server;
        FinaleData d = data(server);
        if (d.phase != FinaleData.NONE) {
            return false;
        }
        ServerLevel level = server.overworld();
        long t = level.getDayTime();
        long tod = t % 24000L;
        if (tod < 12500L || tod >= 21000L) {
            level.setDayTime(t - tod + (tod >= 21000L ? 24000L : 0L) + 13000L);
        }
        WaveManager.Wave w = WaveManager.startFinale(leader, lz, TycoonConfig.COMMON.siegeWaves.get());
        if (w == null) {
            return false;
        }
        d.phase = FinaleData.SIEGE;
        d.lz = lz.immutable();
        d.payer = leader.getUUID();
        d.paid = paid;
        d.setDirty();
        orphanTicks = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.tacztycoon.finale.title")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.tacztycoon.finale.subtitle")));
            p.sendSystemMessage(Component.translatable("message.tacztycoon.finale.started", leader.getDisplayName(),
                    lz.getX(), lz.getY(), lz.getZ()).withStyle(ChatFormatting.DARK_RED));
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon: final siege started by {} at {}", leader.getGameProfile().getName(), lz.toShortString());
        syncAll(server);
        return true;
    }

    /** The landing zone held (dawn came, or every wave was cleared): the helicopter is on its way. */
    public static void siegeWon(MinecraftServer server) {
        FinaleData d = data(server);
        if (d.phase != FinaleData.SIEGE || d.lz == null) {
            return;
        }
        d.phase = FinaleData.EVAC;
        d.setDirty();
        spawnHeli(server, d.lz, 90.0D);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.tacztycoon.finale.evac_title")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.tacztycoon.finale.evac_subtitle")));
            p.sendSystemMessage(Component.translatable("message.tacztycoon.finale.held").withStyle(ChatFormatting.GOLD));
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon: the landing zone held; evac helicopter inbound to {}", d.lz.toShortString());
        syncAll(server);
    }

    /** The landing zone fell: the beacon burns out. */
    public static void siegeLost(MinecraftServer server) {
        FinaleData d = data(server);
        if (d.phase != FinaleData.SIEGE) {
            return;
        }
        ServerLevel level = server.overworld();
        if (d.lz != null && level.getBlockState(d.lz).is(com.tacztycoon.registry.ModBlocks.EVAC_BEACON.get())) {
            level.removeBlock(d.lz, false);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, d.lz.getX() + 0.5, d.lz.getY() + 0.5, d.lz.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.03);
            level.playSound(null, d.lz, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.0F, 0.8F);
        }
        d.phase = FinaleData.NONE;
        d.lz = null;
        d.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("message.tacztycoon.finale.lost").withStyle(ChatFormatting.RED));
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon: the final siege was lost");
        syncAll(server);
    }

    /** The helicopter starts out of sight but inside the area that ticks (simulation distance), so it can fly in. */
    public static void spawnHeli(MinecraftServer server, BlockPos lz, double maxDist) {
        ServerLevel level = server.overworld();
        EvacHelicopter heli = ModEntities.EVAC_HELICOPTER.get().create(level);
        if (heli == null) {
            return;
        }
        double dist = Math.max(Math.min(24.0D, maxDist), Math.min(maxDist, server.getPlayerList().getSimulationDistance() * 16.0D - 24.0D));
        double a = level.getRandom().nextDouble() * Math.PI * 2;
        double x = lz.getX() + 0.5 + Math.cos(a) * dist;
        double z = lz.getZ() + 0.5 + Math.sin(a) * dist;
        double y = Math.max(lz.getY() + 40.0D, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z) + 25.0D);
        heli.setup(lz, x, y, z);
        level.addFreshEntity(heli);
        heliId = heli.getUUID();
        heliMissing = 0;
    }

    @Nullable
    static EvacHelicopter heli(MinecraftServer server) {
        if (heliId == null) {
            return null;
        }
        Entity e = server.overworld().getEntity(heliId);
        return e instanceof EvacHelicopter h && h.isAlive() ? h : null;
    }

    /** A player rode the helicopter out: back to the landing zone, the credits, a medal, and endless mode for the world. */
    public static void evacuate(ServerPlayer p, BlockPos lz) {
        MinecraftServer server = p.server;
        FinaleData d = data(server);
        boolean first = !d.evacuated;
        d.evacuated = true;
        d.evacuees.add(p.getUUID());
        d.setDirty();
        ServerLevel level = server.overworld();
        BlockPos safe = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lz.offset(3, 0, 0));
        p.teleportTo(level, safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D, p.getYRot(), p.getXRot());
        p.fallDistance = 0.0F;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
        ItemStack medal = new ItemStack(ModItems.LAST_STAND_MEDAL.get());
        if (!p.getInventory().add(medal)) {
            p.drop(medal, false);
        }
        com.tacztycoon.advancement.TycoonTrigger.fire(p, "evacuated");
        TycoonNetwork.sendTo(p, FinalePacket.credits(stats(p), first));
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            o.sendSystemMessage(Component.translatable("message.tacztycoon.finale.evacuated", p.getDisplayName())
                    .withStyle(ChatFormatting.GOLD));
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon: {} was evacuated - Operation Last Stand complete", p.getGameProfile().getName());
    }

    /** The helicopter has left: the operation is over, endless mode begins. */
    public static void heliGone(MinecraftServer server, boolean anyoneAboard) {
        FinaleData d = data(server);
        ServerLevel level = server.overworld();
        if (d.lz != null && level.getBlockState(d.lz).is(com.tacztycoon.registry.ModBlocks.EVAC_BEACON.get())) {
            level.removeBlock(d.lz, false);
            level.sendParticles(ParticleTypes.FIREWORK, d.lz.getX() + 0.5, d.lz.getY() + 1, d.lz.getZ() + 0.5, 60, 0.5, 1.0, 0.5, 0.15);
        }
        d.phase = FinaleData.NONE;
        d.lz = null;
        d.setDirty();
        heliId = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable(anyoneAboard ? "message.tacztycoon.finale.endless" : "message.tacztycoon.finale.missed",
                    String.format("%.0f", TycoonConfig.COMMON.endlessRewardMultiplier.get() * 100 - 100)).withStyle(ChatFormatting.GOLD));
        }
        syncAll(server);
    }

    /** Numbers for the credits: how long, how many, how much. */
    static long[] stats(ServerPlayer p) {
        MinecraftServer server = p.server;
        long day = server.overworld().getDayTime() / 24000L;
        long kills = 0;
        long bosses = 0;
        for (EnemyKind k : EnemyKind.values()) {
            int n = p.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.enemy(k)));
            kills += n;
            if (k.isBoss()) {
                bosses += n;
            }
        }
        long lifetime = Bank.get(server).account(p.getUUID()).lifetime;
        long playTicks = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        long vehicles = 0;
        for (var t : com.tacztycoon.vehicle.VehicleType.values()) {
            vehicles += p.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.vehicle(t)));
        }
        return new long[]{day + 1, WaveManager.hordesPassed(day + 1), kills, bosses, lifetime, playTicks, vehicles};
    }

    // ---------------------------------------------------------------------------------------------- ticking
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        FinaleData d = data(server);
        if (server.getTickCount() % 40 == 0) {
            syncAll(server);
        }
        if (d.phase == FinaleData.SIEGE) {
            WaveManager.Wave w = WaveManager.finaleWave();
            if (w == null) {
                // the siege's waves ended some other way (a command, a crash of the wave): count it as lost
                if (++orphanTicks > 100) {
                    siegeLost(server);
                }
                return;
            }
            orphanTicks = 0;
            long tod = server.overworld().getDayTime() % 24000L;
            if (tod >= 23300L || tod < 12000L) {
                w.endFinale(); // dawn: the dead pull back, the helicopter comes
            }
        } else if (d.phase == FinaleData.EVAC && d.lz != null) {
            if (heli(server) == null) {
                if (++heliMissing > 200) {
                    spawnHeli(server, d.lz, 90.0D);
                }
            } else {
                heliMissing = 0;
            }
        }
    }

    /** A restart drops the running waves: give the money back and let the beacon be used again. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        FinaleData d = data(server);
        if (d.phase != FinaleData.NONE) {
            if (d.payer != null && d.paid > 0) {
                Bank.get(server).deposit(d.payer, d.paid, false);
            }
            TaczTycoon.LOGGER.info("TaCZ Tycoon: an unfinished final siege was called off by the restart (refunded)");
            d.phase = FinaleData.NONE;
            d.lz = null;
            d.paid = 0;
            d.setDirty();
        }
        heliId = null;
    }

    /** Nobody sleeps through the final siege. */
    @SubscribeEvent
    public static void onSleep(PlayerSleepInBedEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && data(p.server).phase != FinaleData.NONE) {
            event.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
            p.displayClientMessage(Component.translatable("message.tacztycoon.finale.no_sleep").withStyle(ChatFormatting.RED), true);
        }
    }

    /** Passengers stay aboard while the helicopter climbs away. */
    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof EvacHelicopter h && !h.mayLeave()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            sync(p);
        }
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sync(p);
        }
    }

    public static void sync(ServerPlayer p) {
        FinaleData d = data(p.server);
        TycoonNetwork.sendTo(p, FinalePacket.state(d.phase, d.lz, d.evacuated));
    }

    // ---------------------------------------------------------------------------------------------- testing
    /** For tests: start a siege without the beacon's cost or confirmation. */
    public static boolean testStart(ServerPlayer leader, BlockPos lz) {
        return start(leader, lz, 0L);
    }

    /** For tests: the helicopter comes to a spot with no siege (logs its landing). */
    public static void testHeli(MinecraftServer server, BlockPos lz) {
        FinaleData d = data(server);
        d.phase = FinaleData.EVAC;
        d.lz = lz.immutable();
        d.setDirty();
        spawnHeli(server, lz, 12.0D);
        EvacHelicopter h = heli(server);
        if (h != null) {
            h.fastForTest();
        }
    }

    /** For tests: everyone within 64 blocks of the landing zone boards now. */
    public static int testBoard(MinecraftServer server) {
        EvacHelicopter h = heli(server);
        if (h == null) {
            return 0;
        }
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : server.overworld().players()) {
            if (h.distanceToSqr(p) < 64 * 64) {
                near.add(p);
            }
        }
        for (ServerPlayer p : near) {
            h.board(p);
        }
        return near.size();
    }
}
