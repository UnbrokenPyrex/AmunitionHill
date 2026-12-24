package com.dusklegion.progress;

/**
 * One of the System's daily quests, as tools/quest_data.py writes it into {@link QuestBook}: what counts (the kind, a
 * filter on what, conditions), how many (base + per level, up to a cap), from which level, what it needs, how often it
 * comes and what makes it likelier, and its reward.
 */
public record QuestDef(String id, Cat cat, Kind kind, String filter, String cond, float base, float per, int cap, int minLevel,
                       String req, int weight, String bias, String reward, String arg) {

    /** A day's three quests come from three different categories. */
    public enum Cat { HUNT, LEGION, GATE, GATHER, EXPLORE, CRAFT, WAR, TRIAL }

    /** What a quest counts. */
    public enum Kind {
        KILL, RAISE, FEED, MEND, BOND, ABILITY, UMBRA, DASH, GATE_CLEAR, ABSORB, MINE, HARVEST, FISH, CRAFT, SMELT, BREED, TAME,
        TRADE, BREW, ANVIL, EAT, EAT_DISTINCT, XP, PLACE, SLEEP, TRAVEL, CHUNKS, BIOMES, DEPTH, HEIGHT, DIMENSION, EARN,
        DAMAGE_DEALT, DAMAGE_TAKEN
    }

    /** The slot's weight on the count and the reward: a Minor, a Standard and a Major quest each day. */
    public static final float[] STARS = {0.75F, 1.0F, 1.5F};

    /** How many, at a level, for a slot (1 to 3 stars). */
    public int count(int level, int stars) {
        if (cap <= 1) {
            return 1;
        }
        float n = Math.min(cap, base + per * level);
        return Math.max(1, Math.round(n * STARS[Math.max(0, Math.min(2, stars - 1))]));
    }

    public boolean has(String token) {
        for (String t : cond.split(",")) {
            if (t.equals(token)) {
                return true;
            }
        }
        return false;
    }

    /** A numeric condition (far:30, near:3, above:4, below:0), or null. */
    public Integer num(String key) {
        for (String t : cond.split(",")) {
            if (t.startsWith(key + ":")) {
                try {
                    return Integer.parseInt(t.substring(key.length() + 1));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }
}
