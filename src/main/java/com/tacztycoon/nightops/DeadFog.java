package com.tacztycoon.nightops;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.FogPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.registry.ModSounds;
import com.tacztycoon.wave.WaveManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * Dead Fog nights: on some nights (not horde nights) a thick fog rolls in at dusk and lifts at dawn. Nobody can see 20
 * blocks, and extra dead walk around every player in it.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class DeadFog {
    public static final String TAG = "tacztycoon_fog";
    @Nullable
    private static Boolean forced;
    private static boolean active;

    private DeadFog() {
    }

    public static final class Data extends SavedData {
        long fogDay = -1L;
        long decidedDay = -1L;

        static Data load(CompoundTag tag) {
            Data d = new Data();
            d.fogDay = tag.getLong("FogDay");
            d.decidedDay = tag.getLong("DecidedDay");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLong("FogDay", fogDay);
            tag.putLong("DecidedDay", decidedDay);
            return tag;
        }
    }

    private static Data data(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(Data::load, Data::new, "tacztycoon_dead_fog");
    }

    public static boolean active() {
        return active;
    }

    /** /tycoon admin fog on|off|auto */
    public static void force(MinecraftServer server, @Nullable Boolean on) {
        forced = on;
        update(server);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer().getTickCount() % 20 == 0) {
            update(event.getServer());
        }
    }

    private static void update(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long time = level.getDayTime();
        long day = time / 24000L;
        long tod = time % 24000L;
        Data d = data(level);
        if (tod >= 12500L && tod < 13500L && d.decidedDay != day) {
            d.decidedDay = day;
            if (TycoonConfig.COMMON.fogNights.get() && day >= TycoonConfig.COMMON.fogFromDay.get()
                    && WaveManager.hordeNumber(day) <= 0 && level.random.nextDouble() < TycoonConfig.COMMON.fogChance.get()) {
                d.fogDay = day;
            }
            d.setDirty();
        }
        boolean now = forced != null ? forced : d.fogDay == day && tod >= 12500L && tod < 23400L;
        if (now != active) {
            active = now;
            TaczTycoon.LOGGER.info("TaCZ Tycoon: Dead Fog {}", now ? "rolls in" : "lifts");
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                TycoonNetwork.sendTo(p, new FogPacket(now));
                p.displayClientMessage(Component.translatable(now ? "nightops.tacztycoon.fog_start" : "nightops.tacztycoon.fog_end")
                        .withStyle(now ? ChatFormatting.GRAY : ChatFormatting.DARK_AQUA), false);
                p.playNotifySound(ModSounds.RADIO.get(), SoundSource.PLAYERS, 0.6F, 0.8F);
                if (!now && p.isAlive() && p.level() == level && forced == null) {
                    TycoonTrigger.fire(p, "fog_survived");
                }
            }
        }
        if (active && server.getTickCount() % 200 == 0) {
            walkers(level);
        }
    }

    /** Keeps a few extra zombies walking around each player in the fog. */
    private static void walkers(ServerLevel level) {
        int max = TycoonConfig.COMMON.fogWalkers.get();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) {
                continue;
            }
            int near = level.getEntitiesOfClass(Zombie.class, new AABB(p.blockPosition()).inflate(48.0D),
                    z -> z.getTags().contains(TAG)).size();
            for (int i = 0; i < Math.min(2, max - near); i++) {
                double a = level.random.nextDouble() * Math.PI * 2.0D;
                double r = 22.0D + level.random.nextDouble() * 18.0D;
                int x = (int) Math.floor(p.getX() + Math.cos(a) * r);
                int z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                if (!level.getBlockState(top.below()).isFaceSturdy(level, top.below(), net.minecraft.core.Direction.UP)
                        || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, top) > 7) {
                    continue;
                }
                Zombie zombie = EntityType.ZOMBIE.create(level);
                if (zombie == null) {
                    continue;
                }
                zombie.moveTo(x + 0.5D, top.getY(), z + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
                zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(top), MobSpawnType.EVENT, null, null);
                zombie.addTag(TAG);
                level.addFreshEntity(zombie);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        active = false;
        forced = null;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            TycoonNetwork.sendTo(p, new FogPacket(active));
        }
    }
}
