package com.dusklegion.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class DLConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        COMMON = new Common(b);
        COMMON_SPEC = b.build();
        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        CLIENT = new Client(c);
        CLIENT_SPEC = c.build();
    }

    private DLConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.DoubleValue xpRate;
        public final ForgeConfigSpec.IntValue levelCap;
        public final ForgeConfigSpec.IntValue pointsPerLevel;
        public final ForgeConfigSpec.IntValue bindUnlockLevel;
        public final ForgeConfigSpec.IntValue echoSeconds;
        public final ForgeConfigSpec.DoubleValue bindChanceScale;
        public final ForgeConfigSpec.IntValue restSeconds;
        public final ForgeConfigSpec.BooleanValue shadowsHurtPlayers;
        public final ForgeConfigSpec.BooleanValue shadowExplosionsBreakBlocks;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> unbindable;
        public final ForgeConfigSpec.IntValue bossMinLevel;
        public final ForgeConfigSpec.IntValue maxField;
        public final ForgeConfigSpec.BooleanValue undeadScent;
        public final ForgeConfigSpec.BooleanValue gates;
        public final ForgeConfigSpec.BooleanValue dailyQuest;
        public final ForgeConfigSpec.BooleanValue questPenalty;
        public final ForgeConfigSpec.DoubleValue gateChance;
        public final ForgeConfigSpec.IntValue gateMinutes;
        public final ForgeConfigSpec.IntValue maxGates;
        public final ForgeConfigSpec.BooleanValue sealForHorde;
        public final ForgeConfigSpec.IntValue questCash;

        Common(ForgeConfigSpec.Builder b) {
            b.push("ascension");
            xpRate = b.comment("Multiplies all experience earned toward Dusk Legion levels.").defineInRange("xpRate", 1.0D, 0.0D, 20.0D);
            levelCap = b.comment("The highest level a player can reach.").defineInRange("levelCap", 100, 10, 1000);
            pointsPerLevel = b.comment("Stat points gained each level.").defineInRange("pointsPerLevel", 3, 1, 10);
            b.pop();
            b.push("legion");
            bindUnlockLevel = b.comment("The level at which a player can first bind echoes.").defineInRange("bindUnlockLevel", 5, 1, 100);
            echoSeconds = b.comment("How long an echo lingers after a kill before it fades.").defineInRange("echoSeconds", 9, 3, 60);
            bindChanceScale = b.comment("Multiplies every bind chance (1 = as designed).").defineInRange("bindChanceScale", 1.0D, 0.1D, 3.0D);
            restSeconds = b.comment("A destroyed shadow re-forms in the legion after this long.").defineInRange("restSeconds", 60, 0, 3600);
            shadowsHurtPlayers = b.comment("Shadows may hurt other players (PvP). Never their own caller.").define("shadowsHurtPlayers", false);
            shadowExplosionsBreakBlocks = b.comment("A bound creeper's (or any shadow's) explosions break blocks.")
                    .define("shadowExplosionsBreakBlocks", false);
            unbindable = b.comment("Entity ids that can never be bound.").defineListAllowEmpty("unbindable", List.of(),
                    o -> o instanceof String);
            bossMinLevel = b.comment("The level a player needs before any boss (the Wither, the Warden, the Ender Dragon, Tycoon bosses) answers.")
                    .defineInRange("bossMinLevel", 40, 1, 1000);
            maxField = b.comment("The most shadows one caller can have in the field at once, however high their level (Arise goes past it for a while).")
                    .defineInRange("maxField", 30, 1, 200);
            undeadScent = b.comment("The zombie's gift (One of Us): the dead do not notice its caller from beyond 8 blocks. Off makes it 16.")
                    .define("undeadScent", true);
            b.pop();
            b.push("system");
            dailyQuest = b.comment("The System's daily quest: a short list of tasks every in-game day, for experience and a stat point.")
                    .define("dailyQuest", true);
            questPenalty = b.comment("Letting a daily quest run out brings the Hunter's Fatigue (five minutes of slowness and weakness).")
                    .define("questPenalty", true);
            b.pop();
            b.push("gates");
            gates = b.comment("Gates open on their own near players who can bind. Off: only /dusk admin gate opens them.").define("gates", true);
            gateChance = b.comment("Every five minutes, the chance a gate opens near each player who can bind (if fewer than maxGates are open near them).")
                    .defineInRange("gateChance", 0.25D, 0.0D, 1.0D);
            gateMinutes = b.comment("How long a gate stays open. When its time is up it closes quietly: nothing ever comes out of a gate.")
                    .defineInRange("gateMinutes", 30, 3, 600);
            maxGates = b.comment("At most this many open gates within 1000 blocks of a player.").defineInRange("maxGates", 3, 1, 20);
            sealForHorde = b.comment("With TaCZ Tycoon: no gate opens on its own on a horde day, during a wave or the final siege, and on a horde day",
                            "every open gate seals at dusk (a minute's warning first), so nobody sits out a horde in a dungeon.")
                    .define("sealForHorde", true);
            questCash = b.comment("With TaCZ Tycoon: dollars the daily quest pays at hunter rank E; each rank above adds twice as much again (0: none).")
                    .defineInRange("questCash", 100, 0, 100000);
            b.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue hud;
        public final ForgeConfigSpec.BooleanValue shadowEyes;
        public final ForgeConfigSpec.BooleanValue shadowAuras;
        public final ForgeConfigSpec.BooleanValue callingMarks;
        public final ForgeConfigSpec.EnumValue<Corner> hudCorner;
        public final ForgeConfigSpec.IntValue hudX;
        public final ForgeConfigSpec.IntValue hudY;
        public final ForgeConfigSpec.BooleanValue whispers;
        public final ForgeConfigSpec.BooleanValue gateAmbience;

        Client(ForgeConfigSpec.Builder b) {
            hud = b.comment("Show the level, experience and Umbra bars.").define("hud", true);
            hudCorner = b.comment("Which corner of the screen the level and Umbra bars sit in.").defineEnum("hudCorner", Corner.BOTTOM_LEFT);
            hudX = b.comment("Move the bars this many pixels in from the side (to clear another mod's display).").defineInRange("hudX", 0, 0, 2000);
            hudY = b.comment("Move the bars this many pixels in from the top or bottom.").defineInRange("hudY", 0, 0, 2000);
            shadowEyes = b.comment("Shadows' ember eyes and ash (turn off on slow machines with a big legion).").define("shadowEyes", true);
            shadowAuras = b.comment("Smoke trailing moving shadows, and the smoulder and pale fire round Revenants and Dreads.")
                    .define("shadowAuras", true);
            callingMarks = b.comment("A small letter in its calling's colour over each of your own shadows (B Bulwark, R Reaver, D Deadeye, ...).")
                    .define("callingMarks", true);
            whispers = b.comment("Your shadows speak up now and then (what they sense, when they move to shield you).").define("whispers", true);
            gateAmbience = b.comment("Inside a gate: its own fog and what drifts in its air (dust, embers, snow, spores...).").define("gateAmbience", true);
        }
    }

    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }
}
