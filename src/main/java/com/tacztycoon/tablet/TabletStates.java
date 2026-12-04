package com.tacztycoon.tablet;

/** What the Tycoon Tablet shows for each machine (sent to the client as numbers). */
public final class TabletStates {
    public static final int WORKING = 0;
    public static final int IDLE = 1;
    public static final int NO_POWER = 2;
    public static final int BLOCKED = 3;
    public static final int CHOOSE = 4;
    public static final int REDSTONE = 5;
    public static final int UNLOADED = 6;
    public static final int NO_AMMO = 7;
    public static final int NO_GUN = 8;
    public static final int ENGAGING = 9;
    public static final int RELOADING = 10;
    public static final int NO_FUEL = 11;
    public static final int NEEDS_INPUT = 12;
    public static final int COUNT = 13;

    private TabletStates() {
    }

    /** Needs the player's attention. */
    public static boolean problem(int state) {
        return state == NO_POWER || state == BLOCKED || state == NO_AMMO || state == NO_GUN || state == NO_FUEL || state == CHOOSE;
    }

    /** Doing its job right now. */
    public static boolean busy(int state) {
        return state == WORKING || state == ENGAGING || state == RELOADING;
    }

    public static int color(int state) {
        return switch (state) {
            case WORKING, ENGAGING -> 0xFF5BD46A;
            case RELOADING -> 0xFF9FD45B;
            case NO_POWER, NO_AMMO, NO_FUEL -> 0xFFE85A50;
            case BLOCKED, CHOOSE, NO_GUN -> 0xFFE8A040;
            case NEEDS_INPUT -> 0xFFE8D060;
            case UNLOADED -> 0xFF707880;
            default -> 0xFFA8B0B8;
        };
    }
}
