package com.tacztycoon.hardcore;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Hardcore or not, for modpacks.
 *
 * <p>Hardcore-only play (config hardcore.forceHardcore). A real Hardcore world needs nothing from us; any other world
 * plays by Hardcore's rules: Hard difficulty, locked, and death is final (the player comes back as a spectator).
 *
 * <p>Leaving Hardcore (config hardcore.leaveHardcore, for packs that were hardcore once): a world made in Hardcore becomes
 * an ordinary Survival world when it starts, and a player a Hardcore death left a spectator comes back in Survival at the
 * world spawn, once.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class HardcoreRules {

    private HardcoreRules() {}

    public static boolean enabled() {
        return TycoonConfig.COMMON.forceHardcore.get();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!enabled()) {
            if (TycoonConfig.COMMON.leaveHardcore.get()) {
                leave(event.getServer());
            }
            return;
        }
        MinecraftServer server = event.getServer();
        server.setDifficulty(Difficulty.HARD, true);
        server.setDifficultyLocked(true);
        TaczTycoon.LOGGER.info("[Last Stand] Hardcore rules are on: difficulty Hard (locked), death is final{}",
                server.isHardcore() ? "" : " (world is not Hardcore, rules are enforced by TaCZ Tycoon)");
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (leaving() && !event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) {
            // a server still marked Hardcore makes a player who died a spectator right after this event: undo it
            MinecraftServer server = player.server;
            if (server.isHardcore()) {
                server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
                    if (player.isAlive() && player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
                        player.setGameMode(GameType.SURVIVAL);
                        TaczTycoon.LOGGER.info("[Last Stand] {} died on a server marked Hardcore: back in Survival", player.getGameProfile().getName());
                    }
                }));
            }
            return;
        }
        if (!enabled() || event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.server.isHardcore() || player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
            return;
        }
        player.setGameMode(GameType.SPECTATOR);
        player.sendSystemMessage(Component.translatable("message.tacztycoon.hardcore.dead").withStyle(ChatFormatting.RED));
        TaczTycoon.LOGGER.info("[Last Stand] {} died and is now a spectator", player.getGameProfile().getName());
    }

    private static boolean leaving() {
        return !enabled() && TycoonConfig.COMMON.leaveHardcore.get();
    }

    /** Turns a Hardcore world into a Survival one (the hardcore flag lives in the world's settings, nowhere else). */
    private static void leave(MinecraftServer server) {
        Left data = Left.of(server);
        WorldData wd = server.getWorldData();
        if (wd.isHardcore()) {
            boolean done = false;
            try {
                if (wd instanceof PrimaryLevelData pld) {
                    for (Field f : PrimaryLevelData.class.getDeclaredFields()) {
                        if (f.getType() == LevelSettings.class) {
                            f.setAccessible(true);
                            LevelSettings ls = (LevelSettings) f.get(pld);
                            f.set(pld, new LevelSettings(ls.levelName(), ls.gameType() == GameType.SPECTATOR ? GameType.SURVIVAL : ls.gameType(),
                                    false, ls.difficulty(), ls.allowCommands(), ls.gameRules(), ls.getDataConfiguration()));
                            done = !wd.isHardcore();
                            break;
                        }
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                TaczTycoon.LOGGER.error("[Last Stand] this world is Hardcore and could not be made a Survival world: {}", e.getMessage());
            }
            if (done) {
                data.converted = true;
                data.setDirty();
                // a Hardcore death turns this off for everyone; Survival worlds have it on
                server.getGameRules().getRule(GameRules.RULE_SPECTATORSGENERATECHUNKS).set(true, server);
                TaczTycoon.LOGGER.info("[Last Stand] this world was Hardcore: it is a Survival world now, death is not final");
            } else {
                TaczTycoon.LOGGER.warn("[Last Stand] this world is still Hardcore");
                return;
            }
        }
        if (server.isHardcore()) {
            // only a dedicated server whose server.properties still says hardcore=true gets here
            TaczTycoon.LOGGER.warn("[Last Stand] server.properties says hardcore=true: set it to false (TaCZ Tycoon puts players who die back in Survival anyway)");
        } else {
            TaczTycoon.LOGGER.info("[Last Stand] Survival on {}: death is not final", wd.getDifficulty().getKey());
        }
    }

    /** A player a Hardcore death left a spectator comes back in Survival at the world spawn, the first time they join after. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!leaving() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Left data = Left.of(player.server);
        if (!data.converted || !data.seen.add(player.getUUID())) {
            return;
        }
        data.setDirty();
        if (player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        int y = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(overworld, spawn.getX() + 0.5, y, spawn.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.sendSystemMessage(Component.translatable("message.tacztycoon.hardcore.back").withStyle(ChatFormatting.GREEN));
        TaczTycoon.LOGGER.info("[Last Stand] {} was a spectator after a Hardcore death: back in Survival at the world spawn",
                player.getGameProfile().getName());
    }

    /** Whether this world was taken out of Hardcore, and who has joined since. */
    private static final class Left extends SavedData {
        private static final String NAME = "tacztycoon_left_hardcore";
        boolean converted;
        final Set<UUID> seen = new HashSet<>();

        static Left of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(Left::load, Left::new, NAME);
        }

        static Left load(CompoundTag tag) {
            Left l = new Left();
            l.converted = tag.getBoolean("Converted");
            for (Tag t : tag.getList("Seen", Tag.TAG_INT_ARRAY)) {
                l.seen.add(NbtUtils.loadUUID(t));
            }
            return l;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("Converted", converted);
            ListTag list = new ListTag();
            for (UUID u : seen) {
                list.add(NbtUtils.createUUID(u));
            }
            tag.put("Seen", list);
            return tag;
        }
    }
}
