package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.network.GatesPacket;
import com.dusklegion.registry.DLEntities;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.shadow.Whispers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gates: they open now and then near players, stay open a while, and close quietly when their time is up. Nothing ever
 * comes out of a gate, cleared or not: what is inside stays inside. Walk in to enter its dungeon (your legion comes
 * with you); the way-out gate in the first room brings you back.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Gates {
    public static final ResourceKey<Level> DUNGEON = ResourceKey.create(Registries.DIMENSION, DuskLegion.id("dungeon"));
    /** Ticks a player waits after going through before a gate takes them again. */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static boolean warned;
    private static int logged;

    private Gates() {
    }

    @Nullable
    public static ServerLevel dungeonLevel(MinecraftServer server) {
        ServerLevel l = server.getLevel(DUNGEON);
        if (l == null && !warned) {
            warned = true;
            DuskLegion.LOGGER.warn("Dusk Legion: the dungeon dimension is missing; gates are off");
        }
        return l;
    }

    public static boolean isDungeon(Level level) {
        return level.dimension() == DUNGEON;
    }

    // --------------------------------------------------------------------------------------------- opening

    /** Open a gate at a spot (a gate's lower middle), facing a way. */
    @Nullable
    public static Dungeon open(ServerLevel level, BlockPos at, GateTier tier, float yaw) {
        return open(level, at, tier, yaw, -1);
    }

    /** As above with the omens given ({@code -1}: rolled). */
    @Nullable
    public static Dungeon open(ServerLevel level, BlockPos at, GateTier tier, float yaw, int omens) {
        return open(level, at, tier, null, yaw, omens);
    }

    /** As above, of a given kind ({@code null}: one of its rank's five at random). */
    @Nullable
    public static Dungeon open(ServerLevel level, BlockPos at, GateTier tier, @Nullable GateType type, float yaw, int omens) {
        if (dungeonLevel(level.getServer()) == null) {
            return null;
        }
        DungeonData data = DungeonData.get(level.getServer());
        Dungeon d = new Dungeon();
        d.id = data.nextId++;
        d.tier = tier;
        d.type = type != null && type.tier == tier ? type : GateType.roll(tier, level.random);
        d.seed = level.random.nextLong();
        d.gatePos = at;
        d.gateDim = level.dimension().location().toString();
        d.gateYaw = yaw;
        d.openUntil = level.getGameTime() + DLConfig.COMMON.gateMinutes.get() * 1200L;
        d.origin = new BlockPos(d.id * 1600, 64, 0);
        d.omens = omens < 0 ? Omen.roll(level.random) : omens;
        GateEntity g = DLEntities.GATE.get().create(level);
        if (g == null) {
            return null;
        }
        g.gateId = d.id;
        g.setTier(tier);
        g.setKind(d.type);
        g.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, yaw, 0.0F);
        level.addFreshEntity(g);
        d.gateEntity = g.getUUID();
        data.dungeons.put(d.id, d);
        data.setDirty();
        level.sendParticles(DLParticles.EMBER.get(), g.getX(), g.getY() + 2.0D, g.getZ(), 60, 1.0D, 2.0D, 1.0D, 0.08D);
        level.playSound(null, g.getX(), g.getY() + 2.0D, g.getZ(), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 0.6F, 0.6F + tier.ordinal() * 0.08F);
        for (ServerPlayer sp : level.players()) {
            double dist = Math.sqrt(sp.distanceToSqr(g));
            if (dist < 600.0D) {
                DLNetwork.sendTo(sp, new EventPacket(EventPacket.GATE_OPEN, tier.ordinal() | d.omens << 4, (int) dist,
                        DLConfig.COMMON.gateMinutes.get(), Whispers.direction(sp, g.getX(), g.getZ()).substring(1)));
            }
        }
        DuskLegion.LOGGER.info("Dusk Legion: a {} gate ({}, #{}) opens at {}, {}, {}{}", tier.id, d.type.id, d.id, at.getX(), at.getY(), at.getZ(),
                d.omens == 0 ? "" : " under the omens " + Omen.of(d.omens).stream().map(o -> o.id).toList());
        syncAll(level.getServer());
        return d;
    }

    /** A spot for a gate some way from a player: on open ground, not in water, room to stand. */
    @Nullable
    static BlockPos spotNear(ServerLevel level, Vec3 around, double min, double max) {
        for (int tries = 0; tries < 24; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2.0D;
            double r = min + level.random.nextDouble() * (max - min);
            int x = (int) Math.floor(around.x + Math.cos(a) * r), z = (int) Math.floor(around.z + Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            if (!level.getFluidState(at.below()).isEmpty() || level.getBlockState(at.below()).isAir()) {
                continue;
            }
            boolean clear = true;
            for (int dy = 0; dy < 5 && clear; dy++) {
                for (int dx = -1; dx <= 1 && clear; dx++) {
                    if (!level.getBlockState(at.offset(dx, dy, 0)).getCollisionShape(level, at.offset(dx, dy, 0)).isEmpty()
                            || !level.getFluidState(at.offset(dx, dy, 0)).isEmpty()) {
                        clear = false;
                    }
                }
            }
            if (clear) {
                return at;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------------------------- going through

    /** Each tick of a gate: closing when its time is up, and taking anyone who walks into it. */
    static void tickGate(GateEntity g, ServerLevel level) {
        Dungeon d = DungeonData.get(level.getServer()).byId(g.gateId);
        if (d == null || d.closed) {
            vanish(g);
            return;
        }
        if (!g.isExit() && level.getGameTime() > d.openUntil) {
            close(level.getServer(), d, "time");
            return;
        }
        if (g.isCleared() != d.cleared) {
            g.setCleared(d.cleared);
        }
        if (g.tickCount % 2 != 0) {
            return;
        }
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, g.getBoundingBox().deflate(0.3D, 0.0D, 0.3D))) {
            if (sp.isSpectator() || sp.isPassenger() || level.getGameTime() < COOLDOWN.getOrDefault(sp.getUUID(), 0L)) {
                continue;
            }
            COOLDOWN.put(sp.getUUID(), level.getGameTime() + 60L);
            if (g.isExit()) {
                leave(sp, d);
            } else {
                enter(sp, d);
            }
        }
    }

    private static void vanish(Entity g) {
        if (g.level() instanceof ServerLevel sl) {
            sl.sendParticles(DLParticles.ASH.get(), g.getX(), g.getY() + 2.0D, g.getZ(), 80, 0.8D, 1.8D, 0.8D, 0.04D);
        }
        g.discard();
    }

    /** Into the dungeon (built the first time), with the gate's banner. */
    public static void enter(ServerPlayer sp, Dungeon d) {
        ServerLevel dun = dungeonLevel(sp.server);
        if (dun == null || d.closed) {
            return;
        }
        if (!d.built) {
            long t0 = System.nanoTime();
            DungeonBuilder.build(dun, d);
            GateEntity exit = DLEntities.GATE.get().create(dun);
            if (exit != null) {
                BlockPos e = DungeonBuilder.exitSpot(d);
                exit.gateId = d.id;
                exit.setTier(d.tier);
                exit.setKind(d.type);
                exit.setExit(true);
                exit.moveTo(e.getX() + 0.5D, e.getY(), e.getZ() + 0.5D, d.entryYaw, 0.0F);
                dun.addFreshEntity(exit);
            }
            DungeonData.get(sp.server).setDirty();
            DuskLegion.LOGGER.info("Dusk Legion: built the {} dungeon #{} ({}, {} rooms) in {} ms", d.tier.id, d.id, d.type.id, d.rooms.size(),
                    (System.nanoTime() - t0) / 1000000L);
        }
        BlockPos e = d.entry;
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5F, 0.5F);
        sp.teleportTo(dun, e.getX() + 0.5D, e.getY() + 1.0D, e.getZ() + 0.5D, d.entryYaw, 0.0F);
        COOLDOWN.put(sp.getUUID(), dun.getGameTime() + 60L);
        DLNetwork.sendTo(sp, new EventPacket(EventPacket.GATE_ENTER, d.tier.ordinal() | d.omens << 4, d.halls(), 0.0F, d.type.masterName));
        // the System: what this gate is, what it is meant for, and (the first time) a way out
        int sides = 0;
        for (Dungeon.Room r : d.rooms) {
            sides += r.side ? 1 : 0;
        }
        int mine = com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID()).level;
        DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.GATE, d.tier.id,
                (d.halls() + 1) + "," + sides + "," + d.tier.level + "," + mine + "," + d.type.id, d.tier.ordinal()));
        com.dusklegion.progress.Awards.award(sp, "gate_entered");
        if (!sp.getPersistentData().getBoolean("dusklegion_first_shard")) {
            sp.getPersistentData().putBoolean("dusklegion_first_shard", true);
            net.minecraft.world.item.ItemStack shard = new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.RETURN_SHARD.get());
            net.minecraft.world.item.ItemStack draught = new net.minecraft.world.item.ItemStack(com.dusklegion.registry.DLItems.HUNTER_DRAUGHT.get(), 2);
            for (net.minecraft.world.item.ItemStack st : new net.minecraft.world.item.ItemStack[]{shard, draught}) {
                if (!sp.getInventory().add(st)) {
                    sp.drop(st, false);
                }
            }
            DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.GIFT, "", "", 0));
            DuskLegion.LOGGER.info("Dusk Legion: the System gives {} a Return Shard", sp.getScoreboardName());
        }
        if (logged++ < 30) {
            DuskLegion.LOGGER.info("Dusk Legion: {} enters the {} gate #{}", sp.getScoreboardName(), d.tier.id, d.id);
        }
        syncAll(sp.server);
    }

    /** Back out beside the gate (or, if it has gone, to where you would respawn). */
    public static void leave(ServerPlayer sp, Dungeon d) {
        ServerLevel to = sp.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(d.gateDim)));
        if (to == null) {
            to = sp.server.overworld();
        }
        double yaw = Math.toRadians(d.gateYaw);
        // out in front of the gate, a couple of blocks clear of it
        double fx = -Math.sin(yaw) * 2.5D, fz = Math.cos(yaw) * 2.5D;
        BlockPos at = d.gatePos;
        Vec3 spot = new Vec3(at.getX() + 0.5D + fx, at.getY(), at.getZ() + 0.5D + fz);
        BlockPos ground = BlockPos.containing(spot);
        if (to.hasChunkAt(ground)) {
            int y = to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ground.getX(), ground.getZ());
            if (Math.abs(y - at.getY()) < 6) {
                spot = new Vec3(spot.x, y, spot.z);
            }
        }
        sp.teleportTo(to, spot.x, spot.y, spot.z, d.gateYaw, 0.0F);
        COOLDOWN.put(sp.getUUID(), to.getGameTime() + 60L);
        if (logged++ < 30) {
            DuskLegion.LOGGER.info("Dusk Legion: {} comes back out of gate #{}", sp.getScoreboardName(), d.id);
        }
        syncAll(sp.server);
    }

    /** The gate closes, quietly: anyone still inside is brought out first, and nothing comes out with them. */
    public static void close(MinecraftServer server, Dungeon d, String why) {
        if (d.closed) {
            return;
        }
        ServerLevel dun = dungeonLevel(server);
        if (dun != null && d.built) {
            for (ServerPlayer sp : new ArrayList<>(dun.players())) {
                if (d.bounds().contains(sp.position())) {
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.gate_closing"), true);
                    leave(sp, d);
                }
            }
            DungeonRun.end(dun, d);
        }
        d.closed = true;
        d.openUntil = Math.min(d.openUntil, server.overworld().getGameTime());
        ServerLevel at = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(d.gateDim)));
        if (at != null && d.gateEntity != null) {
            Entity g = at.getEntity(d.gateEntity);
            if (g != null) {
                vanish(g);
                at.playSound(null, g.getX(), g.getY() + 2.0D, g.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 0.8F, 0.6F);
            }
        }
        DungeonData.get(server).setDirty();
        DuskLegion.LOGGER.info("Dusk Legion: gate #{} closes ({}); nothing comes out", d.id, why);
        syncAll(server);
    }

    // ------------------------------------------------------------------------------------------------ ticks

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        if (now % 10L == 0L) {
            ServerLevel dun = dungeonLevel(server);
            if (dun != null) {
                for (Dungeon d : DungeonData.get(server).dungeons.values()) {
                    if (d.built && !d.closed) {
                        DungeonRun.tick(dun, d, now);
                    }
                }
            }
        }
        if (now % 200L == 0L) {
            housekeeping(server, now);
            syncAll(server);
        }
        if (now % 6000L == 3000L && DLConfig.COMMON.gates.get()) {
            natural(server);
        }
        if (now % 20L == 7L && DLConfig.COMMON.sealForHorde.get()) {
            hordeSeal(server);
        }
    }

    /** The day the gates were last warned of a horde (so the warning comes once). */
    private static long hordeWarned = -1L;

    /**
     * With TaCZ Tycoon: on a horde day the gates seal at dusk. A minute before, everyone hears it (the System, and the
     * gate HUD); just before the horde comes every open gate closes, and whoever was inside is set down beside it.
     */
    private static void hordeSeal(MinecraftServer server) {
        long in = com.dusklegion.compat.TycoonBridge.hordeIn(server);
        if (in < 0L) {
            return;
        }
        DungeonData data = DungeonData.get(server);
        List<Dungeon> open = new ArrayList<>();
        for (Dungeon d : data.dungeons.values()) {
            if (!d.closed) {
                open.add(d);
            }
        }
        if (open.isEmpty()) {
            return;
        }
        // the gate HUD counts down to the seal, not to the gate's own time
        long now = server.overworld().getGameTime();
        for (Dungeon d : open) {
            d.openUntil = Math.min(d.openUntil, now + in - 60L);
        }
        long day = server.overworld().getDayTime() / 24000L;
        if (in <= 1200L && hordeWarned != day) {
            hordeWarned = day;
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.WARN,
                        "system.dusklegion.horde_seal", String.valueOf(Math.max(1L, in / 20L)), 0));
            }
            DuskLegion.LOGGER.info("Dusk Legion: a horde comes at dusk; {} open gates seal in {} s", open.size(), in / 20L);
        }
        if (in <= 120L) {
            for (Dungeon d : open) {
                close(server, d, "horde");
            }
        }
    }

    /** Gates past their time close (even where no one is about); long-closed ones are forgotten. */
    private static void housekeeping(MinecraftServer server, long now) {
        DungeonData data = DungeonData.get(server);
        Iterator<Map.Entry<Integer, Dungeon>> it = data.dungeons.entrySet().iterator();
        List<Dungeon> due = new ArrayList<>();
        while (it.hasNext()) {
            Dungeon d = it.next().getValue();
            if (!d.closed && now > d.openUntil) {
                due.add(d);
            } else if (d.closed && now - d.openUntil > 72000L) {
                it.remove();
            }
        }
        for (Dungeon d : due) {
            close(server, d, "time");
        }
    }

    /** Now and then a gate opens near someone who can bind (their level sets how strong it tends to be). */
    private static void natural(MinecraftServer server) {
        ServerLevel over = server.overworld();
        DungeonData data = DungeonData.get(server);
        // with TaCZ Tycoon, the gates keep still while its war is on, and all through a horde day
        if (DLConfig.COMMON.sealForHorde.get() && (com.dusklegion.compat.TycoonBridge.stormy(server)
                || com.dusklegion.compat.TycoonBridge.hordeIn(server) >= 0L)) {
            return;
        }
        for (ServerPlayer sp : over.players()) {
            Profile p = DuskData.profile(server, sp.getUUID());
            if (!p.canBind() || sp.isSpectator() || over.random.nextDouble() > DLConfig.COMMON.gateChance.get()) {
                continue;
            }
            int near = 0;
            for (Dungeon d : data.dungeons.values()) {
                if (!d.closed && d.gateDim.equals("minecraft:overworld") && d.gatePos.distSqr(sp.blockPosition()) < 1000.0D * 1000.0D) {
                    near++;
                }
            }
            if (near >= DLConfig.COMMON.maxGates.get()) {
                continue;
            }
            BlockPos at = spotNear(over, sp.position(), 48.0D, 140.0D);
            if (at != null) {
                open(over, at, GateTier.forLevel(p.level, over.random), over.random.nextFloat() * 360.0F);
            }
        }
    }

    /** Every player hears of the open gates in their dimension (the HUD shows the nearest, or the one they are in). */
    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sync(sp);
        }
    }

    public static void sync(ServerPlayer sp) {
        DungeonData data = DungeonData.get(sp.server);
        long now = sp.server.overworld().getGameTime();
        String dim = sp.level().dimension().location().toString();
        boolean inDungeon = isDungeon(sp.level());
        List<GatesPacket.Entry> list = new ArrayList<>();
        for (Dungeon d : data.dungeons.values()) {
            if (d.closed) {
                continue;
            }
            boolean here = inDungeon && d.built && d.bounds().contains(sp.position());
            if (!here && (inDungeon || !d.gateDim.equals(dim) || d.gatePos.distSqr(sp.blockPosition()) > 2000.0D * 2000.0D)) {
                continue;
            }
            int done = 0, total = 0;
            for (Dungeon.Room r : d.rooms) {
                if (!r.start && !r.side) {
                    total++;
                    if (r.state == 2) {
                        done++;
                    }
                }
            }
            list.add(new GatesPacket.Entry(d.id, d.gatePos.getX(), d.gatePos.getY(), d.gatePos.getZ(), d.tier.ordinal() | d.omens << 4,
                    (int) Math.max(0L, (d.openUntil - now) / 20L), d.cleared, done, d.built ? total : d.tier.rooms + 1, here, d.type.ordinal()));
        }
        DLNetwork.sendTo(sp, new GatesPacket(list));
    }

    /** The dungeon a player stands in, if any. */
    @Nullable
    public static Dungeon dungeonAt(ServerPlayer sp) {
        if (!isDungeon(sp.level())) {
            return null;
        }
        for (Dungeon d : DungeonData.get(sp.server).dungeons.values()) {
            if (d.built && d.bounds().contains(sp.position())) {
                return d;
            }
        }
        return null;
    }

    public static void forget(UUID player) {
        COOLDOWN.remove(player);
    }
}
