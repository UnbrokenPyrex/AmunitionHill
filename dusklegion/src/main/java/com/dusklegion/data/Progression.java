package com.dusklegion.data;

import com.dusklegion.config.DLConfig;
import net.minecraft.util.Mth;

/**
 * Every number of the climb in one place, so the curve can be read (and balanced) at a glance.
 * <p>
 * Levels: the experience for the next level grows as 30 * L^1.55 + 20 (50 for level 2, about 1,100 for level 11,
 * 13,000 for level 51). A common zombie is worth about 7; bosses far more. Binding opens at level 5 (a few nights in).
 */
public final class Progression {
    public static final String[] TITLES = {"survivor", "warden", "gravecaller", "ashlord", "sovereign"};
    public static final int[] TITLE_LEVELS = {1, 10, 25, 50, 80};
    /** Kills a shadow needs for each rank: Wisp, Shade, Wraith, Revenant, Dread. */
    public static final int[] RANK_KILLS = {0, 10, 40, 120, 300};
    public static final String[] RANKS = {"wisp", "shade", "wraith", "revenant", "dread"};

    private Progression() {
    }

    public static long xpToNext(int level) {
        return Math.round(30.0D * Math.pow(level, 1.55D) + 20.0D);
    }

    public static int titleIndex(int level) {
        int t = 0;
        for (int i = 0; i < TITLE_LEVELS.length; i++) {
            if (level >= TITLE_LEVELS[i]) {
                t = i;
            }
        }
        return t;
    }

    public static float maxUmbra(Profile p) {
        return 50.0F + p.stat(Stat.FOCUS) * 5.0F + (p.level - 1) * 2.0F;
    }

    /** Umbra regained per second. */
    public static float umbraRegen(Profile p) {
        return 1.0F + p.stat(Stat.FOCUS) * 0.06F + p.level * 0.01F;
    }

    /** How many shadows can be in the world at once (all of them can be kept in the legion). */
    public static int capacity(Profile p) {
        if (!p.canBind()) {
            return 0;
        }
        int unlock = DLConfig.COMMON.bindUnlockLevel.get();
        // two from the start, one more every three levels and every four points of Dominion (12 at level 35, 22 at 65)
        int n = 2 + Math.max(0, p.level - unlock) / 3 + p.stat(Stat.DOMINION) / 4;
        return Math.min(n, DLConfig.COMMON.maxField.get());
    }

    /** How strong an echo this player can bind: an echo's power must stay under 1.25x of it. */
    public static float bindPower(Profile p) {
        return 18.0F + p.level * 4.0F + p.stat(Stat.DOMINION) * 3.0F;
    }

    /** Chance (0..1) to bind an echo of the given power; 0 when it is too strong for the caller. */
    public static float bindChance(Profile p, float power) {
        float ratio = power / Math.max(1.0F, bindPower(p));
        if (ratio > 1.25F) {
            return 0.0F;
        }
        float c = ratio <= 0.5F ? 0.95F : Mth.lerp((ratio - 0.5F) / 0.75F, 0.95F, 0.15F);
        c += p.stat(Stat.FOCUS) * 0.003F;
        return Mth.clamp((float) (c * DLConfig.COMMON.bindChanceScale.get()), 0.0F, 0.98F);
    }

    public static float bindCost(float power) {
        return Mth.clamp(8.0F + power / 6.0F, 8.0F, 90.0F);
    }

    /** Ticks to hold the bind: stronger echoes take longer; Focus shortens it. */
    public static int bindTicks(Profile p, float power) {
        float base = 28.0F + Math.min(power, 400.0F) / 4.0F;
        float f = Math.max(0.5F, 1.0F - p.stat(Stat.FOCUS) * 0.015F);
        return Math.round(base * f);
    }

    public static int rankFor(int kills) {
        int r = 0;
        for (int i = 0; i < RANK_KILLS.length; i++) {
            if (kills >= RANK_KILLS[i]) {
                r = i;
            }
        }
        return r;
    }

    /** A shadow's health and damage multiplier: its rank and its caller's Dominion. */
    public static float shadowMultiplier(int rank, int dominion) {
        return 1.0F + rank * 0.15F + dominion * 0.015F;
    }

    public static float mightMultiplier(Profile p) {
        return 1.0F + p.stat(Stat.MIGHT) * 0.015F;
    }
}
