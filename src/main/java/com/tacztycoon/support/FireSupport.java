package com.tacztycoon.support;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.item.GrenadeItem;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModSounds;
import com.tacztycoon.worldevent.ParachuteCrate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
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
 * Fire support, bought from the Shopkeeper: throw a smoke marker and an attack jet bombs a line through it, an
 * artillery battery shells the area, or a supply crate parachutes in; the UAV Uplink marks every hostile around you.
 * Bombs and shells spare players (unless the config says otherwise), villagers, the Tycoon NPCs, pets and dropped loot.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class FireSupport {
    public static final ResourceLocation SUPPLY_LOOT = TaczTycoon.id("gameplay/supply_flare");
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Long> LAST_STRIKE = new HashMap<>();
    private static int logged;

    private record Pending(ServerLevel level, long due, Runnable action) {
    }

    private FireSupport() {
    }

    private static long now(MinecraftServer server) {
        return server.getTickCount();
    }

    private static void later(ServerLevel level, int ticks, Runnable action) {
        PENDING.add(new Pending(level, now(level.getServer()) + ticks, action));
    }

    /** Seconds this player still has to wait before calling another strike, or 0. */
    public static int cooldownLeft(ServerPlayer player) {
        Long last = LAST_STRIKE.get(player.getUUID());
        if (last == null || player.getAbilities().instabuild) {
            return 0;
        }
        long left = last + TycoonConfig.COMMON.supportCooldownSeconds.get() * 20L - now(player.getServer());
        return left > 0 ? (int) Math.ceil(left / 20.0D) : 0;
    }

    /** Checked when a marker is thrown: false (and the player is told why) when the strike cannot be called now. */
    public static boolean mayCall(ServerPlayer player, GrenadeItem.Kind kind) {
        if (!TycoonConfig.COMMON.supportEnabled.get()) {
            player.displayClientMessage(Component.translatable("support.tacztycoon.disabled").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (kind == GrenadeItem.Kind.SUPPLY) {
            return true;
        }
        int left = cooldownLeft(player);
        if (left > 0) {
            player.displayClientMessage(Component.translatable("support.tacztycoon.cooldown", left).withStyle(ChatFormatting.RED), true);
            return false;
        }
        LAST_STRIKE.put(player.getUUID(), now(player.getServer()));
        return true;
    }

    private static void radio(ServerLevel level, @Nullable Entity caller, Vec3 at, String key, Object... args) {
        Component msg = Component.translatable(key, args).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p == caller || p.position().distanceToSqr(at) < 160.0D * 160.0D) {
                p.displayClientMessage(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.translatable("support.tacztycoon.callsign").withStyle(ChatFormatting.GREEN))
                        .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY)).append(msg), false);
                p.playNotifySound(ModSounds.RADIO.get(), SoundSource.PLAYERS, 0.6F, 1.0F);
            }
        }
    }

    /** A marker popped at `at`: the support it asked for is on its way. */
    public static void call(ServerLevel level, GrenadeItem.Kind kind, Vec3 at, @Nullable Entity caller) {
        if (!TycoonConfig.COMMON.supportEnabled.get()) {
            return;
        }
        if (logged++ < 12) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon fire support: {} called at {} by {}", kind.id(), fmt(at),
                    caller == null ? "nobody" : caller.getName().getString());
        }
        if (caller instanceof ServerPlayer sp) {
            TycoonTrigger.fire(sp, "support_" + kind.id());
        }
        switch (kind) {
            case AIRSTRIKE -> {
                radio(level, caller, at, "support.tacztycoon.airstrike_inbound");
                // the jet comes in over the caller's shoulder; called from the console it comes in from the west
                Vec3 from = caller != null ? caller.position() : at.add(-10.0D, 0.0D, 0.0D);
                later(level, 70, () -> launchJet(level, at, from, caller));
            }
            case ARTILLERY -> {
                radio(level, caller, at, "support.tacztycoon.artillery_inbound");
                int n = TycoonConfig.COMMON.artilleryShells.get();
                double heading = level.random.nextDouble() * Math.PI * 2.0D;
                for (int i = 0; i < n; i++) {
                    double r = 9.0D * Math.sqrt(level.random.nextDouble());
                    double a = level.random.nextDouble() * Math.PI * 2.0D;
                    Vec3 hit = at.add(Math.cos(a) * r, 0.0D, Math.sin(a) * r);
                    later(level, 90 + i * 9 + level.random.nextInt(7), () -> shell(level, hit, heading, caller));
                }
            }
            case SUPPLY -> {
                radio(level, caller, at, "support.tacztycoon.supply_inbound");
                later(level, 40, () -> {
                    ParachuteCrate crate = ModEntities.PARACHUTE_CRATE.get().create(level);
                    if (crate != null) {
                        double y = Math.min(at.y + 52.0D, level.getMaxBuildHeight() - 4);
                        crate.moveTo(Mth.floor(at.x) + 0.5D, y, Mth.floor(at.z) + 0.5D, 0.0F, 0.0F);
                        crate.setCargo(null, SUPPLY_LOOT);
                        level.addFreshEntity(crate);
                    }
                });
            }
            default -> {
            }
        }
    }

    private static void launchJet(ServerLevel level, Vec3 target, Vec3 from, @Nullable Entity caller) {
        Vec3 d = new Vec3(target.x - from.x, 0.0D, target.z - from.z);
        if (d.lengthSqr() < 4.0D && caller != null) {
            // the marker is at the caller's feet: come in from behind them, the way they face
            Vec3 look = caller.getLookAngle();
            d = new Vec3(look.x, 0.0D, look.z);
        }
        if (d.lengthSqr() < 1.0E-4D) {
            double a = level.random.nextDouble() * Math.PI * 2.0D;
            d = new Vec3(Math.cos(a), 0.0D, Math.sin(a));
        }
        d = d.normalize();
        double alt = Math.min(target.y + 38.0D, level.getMaxBuildHeight() - 6);
        // start inside loaded, ticking chunks (the caller's simulation distance), so the jet flies from its first tick
        double back = 110.0D;
        while (back > 40.0D && !ticking(level, new Vec3(target.x - d.x * back, alt, target.z - d.z * back))) {
            back -= 10.0D;
        }
        Vec3 start = new Vec3(target.x - d.x * back, alt, target.z - d.z * back);
        StrikeJet jet = ModEntities.STRIKE_JET.get().create(level);
        if (jet == null) {
            return;
        }
        jet.setup(start, d, target, TycoonConfig.COMMON.airstrikeBombs.get(), caller);
        level.addFreshEntity(jet);
        radio(level, caller, target, "support.tacztycoon.airstrike_run");
        if (logged++ < 12) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon fire support: attack jet launched from {} toward {}", fmt(start), fmt(target));
        }
    }

    private static void shell(ServerLevel level, Vec3 hit, double heading, @Nullable Entity caller) {
        StrikeBomb s = ModEntities.STRIKE_BOMB.get().create(level);
        if (s == null) {
            return;
        }
        int flight = 24;
        Vec3 start = hit.add(-Math.cos(heading) * 30.0D, 75.0D, -Math.sin(heading) * 30.0D);
        if (!ticking(level, start)) {
            start = hit.add(0.0D, 75.0D, 0.0D); // the battery's side is not loaded: bring it straight down
        }
        s.setup(start, hit.subtract(start).scale(1.0D / flight), true, caller);
        level.addFreshEntity(s);
        level.playSound(null, hit.x, hit.y + 2.0D, hit.z, ModSounds.ARTILLERY_INCOMING.get(), SoundSource.HOSTILE, 4.0F,
                0.9F + level.random.nextFloat() * 0.2F);
    }

    /** Coloured signal smoke at `at`, sent to every player within 320 blocks (vanilla only sends particles 32 blocks). */
    public static void signalSmoke(ServerLevel level, Vec3 at, int rgb, int puffs) {
        float r = ((rgb >> 16) & 255) / 255.0F, g = ((rgb >> 8) & 255) / 255.0F, b = (rgb & 255) / 255.0F;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) > 320.0D * 320.0D) {
                continue;
            }
            for (int i = 0; i < puffs; i++) {
                level.sendParticles(p, com.tacztycoon.registry.ModParticles.MARKER_SMOKE.get(), true,
                        at.x + (level.random.nextDouble() - 0.5D) * 0.5D, at.y, at.z + (level.random.nextDouble() - 0.5D) * 0.5D,
                        0, r, g, b, 1.0D);
            }
        }
    }

    /** UAV recon: every hostile within the radius glows (through walls) for a while. Returns how many. */
    public static int uav(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int r = TycoonConfig.COMMON.uavRadius.get();
        int ticks = TycoonConfig.COMMON.uavSeconds.get() * 20;
        List<Mob> found = level.getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(r, 64, r),
                m -> m.isAlive() && com.tacztycoon.compat.DuskShadows.hostile(m) && m.distanceToSqr(player) <= (double) r * r);
        for (Mob m : found) {
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.UAV_PING.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        radio(level, player, player.position(), "support.tacztycoon.uav_online", found.size(), r);
        TycoonTrigger.fire(player, "support_uav", found.size());
        TaczTycoon.LOGGER.info("TaCZ Tycoon fire support: UAV for {} marked {} hostiles", player.getName().getString(), found.size());
        return found.size();
    }

    /** Bombs and shells spare players (by default), villagers, Tycoon NPCs, pets, vehicles and loot on the ground. */
    public static boolean spared(Entity e) {
        if (e instanceof Player) {
            return !TycoonConfig.COMMON.supportHitsPlayers.get();
        }
        return e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof AbstractVillager || com.tacztycoon.compat.DuskShadows.is(e)
                || e instanceof com.tacztycoon.entity.ArmsDealerEntity || e instanceof com.tacztycoon.entity.ShopkeeperEntity
                || (e instanceof TamableAnimal pet && pet.isTame()) || e instanceof com.tacztycoon.vehicle.VehicleEntity
                || e instanceof com.tacztycoon.world.WreckEntity || e instanceof ParachuteCrate || e instanceof StrikeBomb;
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getExploder() instanceof StrikeBomb) {
            event.getAffectedEntities().removeIf(FireSupport::spared);
        } else if (com.tacztycoon.defence.LandmineBlock.BLAST.get()) {
            // a mine's blast spares the player's own shadows (Dusk Legion), as its trigger does
            event.getAffectedEntities().removeIf(com.tacztycoon.compat.DuskShadows::is);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        long t = now(event.getServer());
        List<Pending> due = new ArrayList<>();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.due() <= t) {
                due.add(p);
                it.remove();
            }
        }
        for (Pending p : due) {
            try {
                p.action().run();
            } catch (RuntimeException e) {
                TaczTycoon.LOGGER.warn("TaCZ Tycoon fire support: {}", e.toString());
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
        LAST_STRIKE.clear();
    }

    /** True when entities at `v` are ticking (an entity added anywhere else would hang in the air until a player came). */
    static boolean ticking(ServerLevel level, Vec3 v) {
        return level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(v.x, 64.0D, v.z));
    }

    static String fmt(Vec3 v) {
        return String.format(java.util.Locale.ROOT, "%.0f, %.0f, %.0f", v.x, v.y, v.z);
    }

    static boolean log() {
        return logged++ < 30;
    }
}
