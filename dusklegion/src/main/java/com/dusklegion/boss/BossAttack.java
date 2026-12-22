package com.dusklegion.boss;

/**
 * One of a boss's moves: a wind-up (telegraphed, the time to read it), an active part (where it hurts), a recovery (the
 * opening: hits then break its poise), and a cooldown before it is used again.
 *
 * @param id       the move's id (also its animation's index)
 * @param windup   ticks from the start to the blow
 * @param active   ticks the move is live after the wind-up
 * @param recovery ticks it stands open afterwards
 * @param cooldown ticks before this move can be chosen again
 * @param min      the nearest the target may be for this move
 * @param max      the farthest
 * @param phase    the first phase that knows it (0: from the start)
 * @param weight   how often it is picked among those that fit
 */
public record BossAttack(int id, int windup, int active, int recovery, int cooldown, float min, float max, int phase, int weight) {
    public int total() {
        return windup + active + recovery;
    }

    public boolean recovering(int tick) {
        return tick >= windup + active;
    }
}
