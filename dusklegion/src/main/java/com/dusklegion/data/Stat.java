package com.dusklegion.data;

/** The five stats a player spends points on. */
public enum Stat {
    /** +1.5% damage per point, from fists, blades and guns alike. */
    MIGHT("might", 0xE0703A),
    /** +1 max health (half a heart) per point. */
    VIGOR("vigor", 0xD8434B),
    /** +0.5% movement speed per point. */
    SWIFTNESS("swiftness", 0x7CC6A4),
    /** +5 max Umbra and faster Umbra and binding per point. */
    FOCUS("focus", 0x8C7BE8),
    /** Stronger shadows, more of them, and the power to bind stronger echoes. */
    DOMINION("dominion", 0xE8B04A);

    public final String id;
    public final int color;

    Stat(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public static Stat byId(String id) {
        for (Stat s : values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }
}
