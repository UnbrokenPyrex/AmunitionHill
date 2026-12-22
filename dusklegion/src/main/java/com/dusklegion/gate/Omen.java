package com.dusklegion.gate;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * What hangs over a gate: most gates carry none or one, some two. Shown when the gate opens, on the HUD and in
 * {@code /dusk gates}, so you know what you are walking into.
 */
public enum Omen {
    /** Its dead move a quarter faster and hit a fifth harder. */
    FRENZIED("frenzied", 0xFF7A3A),
    /** Its dead wear the gate's stone: +8 armour, +3 toughness. */
    IRONCLAD("ironclad", 0xB8C4D0),
    /** Half as many again in every hall, each a quarter weaker. */
    SWARMING("swarming", 0xC6E05A),
    /** Its master is half as strong again and brings two more. */
    DREADFUL("dreadful", 0xD24AFF),
    /** Half as much experience again, and a second chest of spoils. */
    GILDED("gilded", 0xFFD24A);

    public final String id;
    public final int color;

    Omen(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public boolean in(int mask) {
        return (mask & bit()) != 0;
    }

    public static List<Omen> of(int mask) {
        List<Omen> out = new ArrayList<>();
        for (Omen o : values()) {
            if (o.in(mask)) {
                out.add(o);
            }
        }
        return out;
    }

    /** "Omens: Frenzied · Gilded", each in its own colour. */
    public static net.minecraft.network.chat.Component line(int mask) {
        net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.translatable("hud.dusklegion.omens")
                .withStyle(s -> s.withColor(0xB8AFA4));
        boolean first = true;
        for (Omen o : of(mask)) {
            out.append(net.minecraft.network.chat.Component.literal(first ? " " : " \u00B7 ").withStyle(s -> s.withColor(0x8A8078)));
            out.append(net.minecraft.network.chat.Component.translatable("omen.dusklegion." + o.id).withStyle(s -> s.withColor(o.color)));
            first = false;
        }
        return out;
    }

    /** None (40%), one (45%) or two (15%). */
    public static int roll(RandomSource r) {
        int n = r.nextFloat() < 0.4F ? 0 : r.nextFloat() < 0.75F ? 1 : 2;
        int mask = 0;
        for (int i = 0; i < n; i++) {
            mask |= values()[r.nextInt(values().length)].bit();
        }
        return mask;
    }
}
