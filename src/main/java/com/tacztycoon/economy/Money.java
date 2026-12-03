package com.tacztycoon.economy;

import java.util.Locale;

/** Money is stored as whole cents in a long. */
public final class Money {
    private Money() {
    }

    public static long toCents(double dollars) {
        return Math.round(dollars * 100.0D);
    }

    public static String format(long cents) {
        boolean negative = cents < 0;
        long abs = Math.abs(cents);
        long dollars = abs / 100L;
        long rest = abs % 100L;
        String text = rest == 0
                ? String.format(Locale.ROOT, "$%,d", dollars)
                : String.format(Locale.ROOT, "$%,d.%02d", dollars, rest);
        return negative ? "-" + text : text;
    }

    /** Compact form for the HUD: $1.2k, $3.4M. */
    public static String compact(long cents) {
        double dollars = cents / 100.0D;
        if (Math.abs(dollars) < 100_000) {
            return format(cents);
        }
        if (Math.abs(dollars) < 100_000_000) {
            return String.format(Locale.ROOT, "$%.1fk", dollars / 1_000.0D);
        }
        return String.format(Locale.ROOT, "$%.2fM", dollars / 1_000_000.0D);
    }

    public static long safeAdd(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) {
            return b > 0 ? Long.MAX_VALUE / 2 : Long.MIN_VALUE / 2;
        }
        return r;
    }
}
