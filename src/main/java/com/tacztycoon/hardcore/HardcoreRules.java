package com.tacztycoon.hardcore;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hardcore-only play (config hardcore.forceHardcore). A real Hardcore world needs nothing from us; any other world plays
 * by Hardcore's rules: Hard difficulty, locked, and death is final (the player comes back as a spectator).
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
}
