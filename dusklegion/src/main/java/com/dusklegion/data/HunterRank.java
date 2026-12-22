package com.dusklegion.data;

/** Hunter ranks by level: E (1-9), D (10-19), C (20-34), B (35-49), A (50-69), S (70 and up). */
public final class HunterRank {
    public static final String[] LETTERS = {"E", "D", "C", "B", "A", "S"};
    public static final int[] FROM = {1, 10, 20, 35, 50, 70};
    public static final int[] COLORS = {0x9AA4B0, 0x7CC6A4, 0x6AB8FF, 0xB57BFF, 0xFFB04A, 0xFF5A5A};

    private HunterRank() {
    }

    public static int of(int level) {
        int r = 0;
        for (int i = 0; i < FROM.length; i++) {
            if (level >= FROM[i]) {
                r = i;
            }
        }
        return r;
    }

    public static String letter(int level) {
        return LETTERS[of(level)];
    }
}
