package com.dusklegion.shadow;

/**
 * How a legion carries itself. Cycled with the bind key held and the mouse wheel, or set in the Legion screen.
 * <ul>
 *     <li>LURK: sunk into the caller's shadow; rises behind the enemy the moment a fight starts, sinks back after.</li>
 *     <li>ESCORT: walks with the caller and fights whatever comes near.</li>
 *     <li>HUNT: ranges wide and runs down every hostile within 32 blocks.</li>
 *     <li>GUARD: holds the spot where the caller set it and defends it.</li>
 *     <li>STAND_DOWN: walks with the caller and fights only when struck or ordered (Rallying Mark).</li>
 * </ul>
 */
public enum Stance {
    LURK("lurk", 0xFF9C8BFF),
    ESCORT("escort", 0xFFE9873A),
    HUNT("hunt", 0xFFE0503C),
    GUARD("guard", 0xFF7FB0E0),
    STAND_DOWN("stand_down", 0xFFB7AFC4);

    public final String id;
    public final int color;

    Stance(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public static Stance byIndex(int i) {
        Stance[] all = values();
        return all[Math.floorMod(i, all.length)];
    }

    public Stance step(int dir) {
        return byIndex(ordinal() + dir);
    }

    /** Does this stance pick fights by itself? */
    public boolean aggressive() {
        return this != STAND_DOWN;
    }
}
