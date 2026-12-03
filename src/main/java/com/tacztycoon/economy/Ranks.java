package com.tacztycoon.economy;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Ranks are earned by lifetime sales. Keep THRESHOLD_DOLLARS in sync with tools/datagen.py (GUIDE.md). */
public final class Ranks {
    private static final long[] THRESHOLD_DOLLARS = {0L, 5_000L, 40_000L, 200_000L, 1_000_000L};

    private Ranks() {
    }

    public static int count() {
        return THRESHOLD_DOLLARS.length;
    }

    public static long thresholdCents(int rank) {
        double mult = TycoonConfig.COMMON.rankThresholdMultiplier.get();
        return Math.round(THRESHOLD_DOLLARS[Mth.clamp(rank, 0, count() - 1)] * 100.0D * mult);
    }

    public static int rankFor(long lifetimeCents) {
        int rank = 0;
        for (int i = 1; i < count(); i++) {
            if (lifetimeCents >= thresholdCents(i)) {
                rank = i;
            }
        }
        return rank;
    }

    /** @return cents needed for the next rank, or -1 at max rank. */
    public static long nextThresholdCents(int rank) {
        return rank + 1 < count() ? thresholdCents(rank + 1) : -1L;
    }

    public static Component name(int rank) {
        return Component.translatable("tacztycoon.rank." + Mth.clamp(rank, 0, count() - 1));
    }
}
