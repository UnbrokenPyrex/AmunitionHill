package com.dusklegion.shadow;

import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import net.minecraft.util.RandomSource;

import java.util.HashSet;
import java.util.Set;

/** Every shadow gets a name of its own when it rises: two or three dark syllables, never one its caller already uses. */
public final class Names {
    private static final String[] START = {"Ash", "Vor", "Mor", "Kael", "Thren", "Um", "Sil", "Dra", "Ny", "Grav", "Ves", "Ul", "Zer",
            "Hal", "Cin", "Mal", "Ery", "Sab", "Nox", "Riv", "Tal", "Bryn", "Og", "Fen", "Wyr", "Sor", "Ix", "Cal", "Del", "Hex", "Lur",
            "Ren", "Skar", "Tor", "Val", "Yrr", "Zal", "Quill", "Brae", "Gael", "Iren", "Kor", "Mire", "Orr", "Pyre", "Shen"};
    private static final String[] MID = {"a", "e", "i", "o", "u", "ae", "y", "", "", "ar", "en", "or"};
    private static final String[] END = {"n", "th", "rn", "ss", "x", "l", "mir", "dra", "vek", "ros", "ith", "on", "ek", "yr", "ash",
            "ul", "ine", "mor", "is", "ka", "ven", "zar", "gul", "rath", "wen", "dis", "kesh", "thas"};

    private Names() {
    }

    public static String fresh(Profile p, RandomSource random) {
        Set<String> used = new HashSet<>();
        for (LegionRecord r : p.legion) {
            if (r.given != null) {
                used.add(r.given.toLowerCase());
            }
        }
        for (int tries = 0; tries < 60; tries++) {
            String n = START[random.nextInt(START.length)] + MID[random.nextInt(MID.length)] + END[random.nextInt(END.length)];
            if (n.length() >= 4 && n.length() <= 10 && !used.contains(n.toLowerCase())) {
                return n;
            }
        }
        return START[random.nextInt(START.length)] + (p.legion.size() + 1);
    }

    /** Give names to records from before names (and to any that lack one). */
    public static boolean fill(Profile p, RandomSource random) {
        boolean changed = false;
        for (LegionRecord r : p.legion) {
            if (r.given == null || r.given.isEmpty()) {
                r.given = fresh(p, random);
                changed = true;
            }
        }
        return changed;
    }
}
