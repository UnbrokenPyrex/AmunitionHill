package com.tacztycoon.worldevent;

import net.minecraft.ChatFormatting;

/** The kinds of world event: what they are, what they pay out and how they look on the HUD. */
public enum WorldEventType {
    /** A cargo plane drops a crate on a parachute; its red flare draws the dead. */
    SUPPLY_DROP("supply_drop", 200.0D, 0xFFB020, ChatFormatting.GOLD),
    /** A helicopter went down. No longer started (crashes are the rare tacztycoon:crash_site structure); kept for old saves. */
    CRASH_SITE("crash_site", 500.0D, 0xFF5A3A, ChatFormatting.RED),
    /** A zombie nest: it keeps sending armed undead until someone destroys it. */
    OUTBREAK("outbreak", 600.0D, 0xB45CFF, ChatFormatting.LIGHT_PURPLE),
    /** Zombie-crewed vehicles guarding a cargo crate. */
    CONVOY("convoy", 1000.0D, 0x5CC8FF, ChatFormatting.AQUA),
    /** A named commander of the armed undead camps with his guard: kill him for the bounty. */
    BOUNTY("bounty", 1500.0D, 0xFF5A48, ChatFormatting.RED),
    /** A downed radio relay: stand by it while it uplinks, against the dead its signal draws. */
    RELAY("relay", 800.0D, 0x5CFF9A, ChatFormatting.GREEN);

    public final String id;
    public final double reward;
    public final int color;
    public final ChatFormatting chat;

    WorldEventType(String id, double reward, int color, ChatFormatting chat) {
        this.id = id;
        this.reward = reward;
        this.color = color;
        this.chat = chat;
    }

    public static WorldEventType byId(String id) {
        for (WorldEventType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }
}
