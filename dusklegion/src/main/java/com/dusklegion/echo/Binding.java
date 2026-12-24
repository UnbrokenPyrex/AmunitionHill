package com.dusklegion.echo;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.registry.DLSounds;
import com.dusklegion.shadow.Legion;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Binding an echo: the caller holds the Bind key on it for a second or more (longer for stronger echoes), paying Umbra;
 * then it either rises as a shadow of their legion or breaks apart. Strong echoes need a strong caller.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Binding {
    private record Channel(int echo, long end, float chance, float cost) {
    }

    private static final Map<UUID, Channel> CHANNELS = new HashMap<>();
    private static int logged;

    private Binding() {
    }

    public static void start(ServerPlayer player, int echoId) {
        if (CHANNELS.containsKey(player.getUUID())) {
            Channel c = CHANNELS.get(player.getUUID());
            Entity was = player.level().getEntity(c.echo());
            if (was instanceof EchoEntity w && w.isAlive() && w.channelling()) {
                return;
            }
            // a channel left over from an echo that is gone: let it go
            CHANNELS.remove(player.getUUID());
        }
        Entity e = player.level().getEntity(echoId);
        if (!(e instanceof EchoEntity echo) || !echo.isAlive() || echo.channelling()) {
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion: {} reached for echo {}, which is gone or taken", player.getScoreboardName(), echoId);
            return;
        }
        Profile p = DuskData.profile(player.server, player.getUUID());
        String denied = check(player, p, echo);
        if (denied != null) {
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion: {} cannot bind {} ({})", player.getScoreboardName(), echo.typeId(), denied);
            DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, echoId, 0, 0.0F, denied));
            return;
        }
        float chance = Progression.bindChance(p, echo.power());
        float cost = Progression.bindCost(echo.power());
        int ticks = Progression.bindTicks(p, echo.power());
        CHANNELS.put(player.getUUID(), new Channel(echoId, player.serverLevel().getGameTime() + ticks, chance, cost));
        echo.setChannelling(true);
        player.serverLevel().playSound(null, echo.getX(), echo.getY(), echo.getZ(), DLSounds.BIND_CHANNEL.get(), SoundSource.PLAYERS,
                1.0F, 1.0F);
        DLNetwork.sendTo(player, new EventPacket(EventPacket.BIND_START, echoId, ticks, chance, echo.displayName()));
    }

    /** Null when this player may start binding this echo; otherwise the reason, as a translation key suffix. */
    static String check(ServerPlayer player, Profile p, EchoEntity echo) {
        if (!p.canBind()) {
            return "locked";
        }
        if (echo.owner() != null && !echo.owner().equals(player.getUUID())) {
            return "not_yours";
        }
        if (player.distanceToSqr(echo) > 7.0D * 7.0D) {
            return "too_far";
        }
        if (echo.boss && p.level < DLConfig.COMMON.bossMinLevel.get()) {
            return "boss";
        }
        if (Progression.bindChance(p, echo.power()) <= 0.0F) {
            return "too_strong";
        }
        if (p.legion.size() >= Legion.maxKept(p)) {
            return "legion_full";
        }
        if (p.umbra < Progression.bindCost(echo.power())) {
            return "no_umbra";
        }
        return null;
    }

    public static void cancel(ServerPlayer player) {
        Channel c = CHANNELS.remove(player.getUUID());
        if (c != null) {
            Entity e = player.level().getEntity(c.echo);
            if (e instanceof EchoEntity echo) {
                echo.setChannelling(false);
            }
            DLNetwork.sendTo(player, new EventPacket(EventPacket.BIND_FAIL, c.echo, 1, 0.0F, ""));
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CHANNELS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Channel>> it = CHANNELS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Channel> entry = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            Channel c = entry.getValue();
            if (player == null) {
                it.remove();
                continue;
            }
            Entity e = player.level().getEntity(c.echo);
            if (!(e instanceof EchoEntity echo) || !echo.isAlive() || player.distanceToSqr(echo) > 8.0D * 8.0D || !player.isAlive()) {
                it.remove();
                if (e instanceof EchoEntity echo) {
                    echo.setChannelling(false);
                }
                DLNetwork.sendTo(player, new EventPacket(EventPacket.BIND_FAIL, c.echo, 1, 0.0F, ""));
                continue;
            }
            ServerLevel level = player.serverLevel();
            if (level.getGameTime() % 4 == 0) {
                level.sendParticles(DLParticles.EMBER.get(), echo.getX(), echo.getY() + 0.2D, echo.getZ(), 4, 0.5D, 0.1D, 0.5D, 0.06D);
            }
            if (level.getGameTime() < c.end) {
                continue;
            }
            it.remove();
            echo.setChannelling(false);
            Profile p = DuskData.profile(player.server, player.getUUID());
            p.umbra = Math.max(0.0F, p.umbra - c.cost);
            com.dusklegion.progress.DailyQuest.count(player, com.dusklegion.progress.QuestDef.Kind.UMBRA, null, Math.round(c.cost));
            if (level.random.nextFloat() < c.chance) {
                net.minecraft.world.entity.EntityType<?> raisedType = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                        .getValue(net.minecraft.resources.ResourceLocation.tryParse(echo.typeId()));
                String name = Legion.bind(player, echo);
                com.dusklegion.progress.DailyQuest.count(player, com.dusklegion.progress.QuestDef.Kind.RAISE, raisedType, 1);
                DLNetwork.sendTo(player, new EventPacket(EventPacket.BIND_DONE, c.echo, 0, c.chance, name));
                if (logged++ < 12) {
                    DuskLegion.LOGGER.info("Dusk Legion: {} bound {} into their legion ({}% chance)", player.getName().getString(),
                            echo.typeId(), Math.round(c.chance * 100));
                }
            } else {
                DLNetwork.sendTo(player, new EventPacket(EventPacket.BIND_FAIL, c.echo, 0, c.chance, echo.displayName()));
                if (logged++ < 12) {
                    DuskLegion.LOGGER.info("Dusk Legion: {} failed to bind {} ({}% chance)", player.getName().getString(), echo.typeId(),
                            Math.round(c.chance * 100));
                }
                fadeOut(echo, true);
            }
            Ascension.sync(player);
        }
    }

    /** The echo goes: faded with time, or broken by a failed bind. */
    public static void fadeOut(EchoEntity echo, boolean broken) {
        if (echo.level() instanceof ServerLevel level) {
            level.sendParticles(broken ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, echo.getX(), echo.getY() + 0.9D, echo.getZ(),
                    broken ? 30 : 14, 0.3D, 0.6D, 0.3D, 0.03D);
            if (broken) {
                level.sendParticles(DLParticles.EMBER.get(), echo.getX(), echo.getY() + 0.9D, echo.getZ(), 24, 0.3D, 0.6D, 0.3D, 0.12D);
                level.playSound(null, echo.getX(), echo.getY(), echo.getZ(), DLSounds.BIND_FAIL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        echo.discard();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CHANNELS.remove(event.getEntity().getUUID());
    }
}
