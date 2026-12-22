package com.dusklegion.ability;

import com.dusklegion.data.Profile;
import com.dusklegion.data.Stat;

import javax.annotation.Nullable;

/**
 * The legion's arts: active abilities that unlock with level, cost Umbra and recover over a cooldown (shorter with Focus).
 * Four can be set into the ability bar; hold the bind key and press 1-4 to use one.
 */
public enum Ability {
    /** Blink up to 12 blocks the way you look, through the gap between the mobs; no fall damage for a moment after. */
    SHADOW_STEP("shadow_step", 10, 20, 120, 0xFF9C8BFF),
    /** Mark the creature in your sights: every shadow you have out turns on it, and it glows. */
    RALLYING_MARK("rallying_mark", 15, 10, 80, 0xFFE9873A),
    /** Six seconds unseen: the dead lose you, and the first blow you strike from the veil lands half again as hard. */
    ASHEN_VEIL("ashen_veil", 20, 30, 600, 0xFFB7AFC4),
    /** Change places with the shadow nearest your crosshair. */
    EXCHANGE("exchange", 25, 15, 160, 0xFF7E6BFF),
    /** A cry from the grave: hostiles near you are thrown back, slowed and weakened. */
    DREAD_CRY("dread_cry", 30, 35, 400, 0xFFE0503C),
    /** Your shadows near you mend half their wounds and fight stronger and faster for ten seconds. */
    UMBRAL_SURGE("umbral_surge", 40, 45, 900, 0xFFFFB45A),
    /** Every shadow of the legion that is not re-forming rises round its caller for thirty seconds, past the field limit. */
    ARISE("arise", 35, 60, 3600, 0xFFB57BFF),
    /** Hands of ash break the ground in a line the way you look: they hurt and hold every hostile they reach. */
    GRAVE_TIDE("grave_tide", 45, 50, 600, 0xFF7FE0C0),
    /** Twelve seconds of a dead sun round you: your shadows fight harder and mend; hostiles near you weaken and are shown. */
    ECLIPSE("eclipse", 55, 70, 2400, 0xFFFF8A4A);

    public static final int SLOTS = 4;
    /** Where the icons start in the GUI atlas (GuiDraw.icon index). */
    public static final int ICON_BASE = 32;

    public final String id;
    public final int level;
    public final int cost;
    /** Base cooldown in ticks. */
    public final int cooldown;
    public final int color;

    Ability(String id, int level, int cost, int cooldown, int color) {
        this.id = id;
        this.level = level;
        this.cost = cost;
        this.cooldown = cooldown;
        this.color = color;
    }

    /** The cooldown for this player: Focus takes off up to 40%. */
    public int cooldown(Profile p) {
        return cooldown(p.stat(Stat.FOCUS));
    }

    public int cooldown(int focus) {
        return Math.round(cooldown * (float) Math.max(0.6D, 1.0D - 0.008D * focus));
    }

    public boolean unlocked(int playerLevel) {
        return playerLevel >= level;
    }

    @Nullable
    public static Ability byId(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (Ability a : values()) {
            if (a.id.equals(id)) {
                return a;
            }
        }
        return null;
    }

    @Nullable
    public static Ability byIndex(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
