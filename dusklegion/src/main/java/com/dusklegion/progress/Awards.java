package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerPlayer;

/** The mod's advancements all have one "done" criterion that the code grants at the right moment. */
public final class Awards {
    private Awards() {
    }

    public static void award(ServerPlayer player, String path) {
        Advancement adv = player.server.getAdvancements().getAdvancement(DuskLegion.id("main/" + path));
        if (adv != null && !player.getAdvancements().getOrStartProgress(adv).isDone()) {
            player.getAdvancements().award(adv, "done");
        }
    }

    public static void level(ServerPlayer player, int level) {
        if (level >= 2) {
            award(player, "root");
        }
        if (level >= com.dusklegion.config.DLConfig.COMMON.bindUnlockLevel.get()) {
            award(player, "awaken");
        }
        if (level >= 25) {
            award(player, "level_25");
        }
        if (level >= 50) {
            award(player, "level_50");
        }
        if (level >= 100) {
            award(player, "level_100");
        }
        // the hunter ranks D..S (the quest book in TaCZ Tycoon follows these)
        String[] ranks = {"", "hunter_d", "hunter_c", "hunter_b", "hunter_a", "hunter_s"};
        int rank = com.dusklegion.data.HunterRank.of(level);
        for (int r = 1; r <= rank && r < ranks.length; r++) {
            award(player, ranks[r]);
        }
    }
}
