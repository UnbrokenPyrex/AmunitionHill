package com.dusklegion.gate;

import java.util.List;

/**
 * The five kinds of gate, weakest to strongest: what waits inside, who rules it, how it is built, what it pays.
 * Ids of creatures from other mods (TaCZ Tycoon's armed undead, Mowzie's bosses) are used when those mods are there.
 */
public enum GateTier {
    PALE("pale", 0xD8E2EE, 5, 4,
            List.of("minecraft:zombie", "minecraft:skeleton", "minecraft:spider", "minecraft:husk"),
            List.of("tacztycoon:gunner_zombie"),
            "minecraft:vindicator", List.of(), "Ser Hollowmere", 140.0F, 300L),
    AMBER("amber", 0xF0B04A, 15, 5,
            List.of("minecraft:husk", "minecraft:stray", "minecraft:cave_spider", "minecraft:pillager", "minecraft:witch"),
            List.of("tacztycoon:gunner_zombie", "tacztycoon:soldier_zombie"),
            "minecraft:piglin_brute", List.of(), "Gorrask the Sunscarred", 240.0F, 900L),
    CRIMSON("crimson", 0xE0443A, 30, 6,
            List.of("minecraft:wither_skeleton", "minecraft:blaze", "minecraft:piglin_brute", "minecraft:vindicator", "minecraft:husk"),
            List.of("tacztycoon:soldier_zombie", "tacztycoon:blaze_trooper"),
            "minecraft:ravager", List.of("mowziesmobs:ferrous_wroughtnaut"), "Varkath the Red Maw", 340.0F, 2500L),
    VIOLET("violet", 0xB070FF, 50, 7,
            List.of("minecraft:enderman", "minecraft:evoker", "minecraft:vindicator", "minecraft:witch", "minecraft:wither_skeleton"),
            List.of("tacztycoon:shock_trooper", "tacztycoon:frost_raider", "tacztycoon:juggernaut"),
            "minecraft:evoker", List.of("mowziesmobs:frostmaw"), "Ilsyne of the Hollow Choir", 480.0F, 6000L),
    BLACK("black", 0x8A5CFF, 70, 8,
            List.of("minecraft:wither_skeleton", "minecraft:enderman", "minecraft:evoker", "minecraft:piglin_brute", "minecraft:ravager"),
            List.of("tacztycoon:juggernaut", "tacztycoon:soul_reaper", "tacztycoon:demolisher"),
            "minecraft:wither", List.of("tacztycoon:overlord"), "Nhaal, Who Waits Below", 720.0F, 15000L);

    public final String id;
    /** The colour of its ring (RGB). */
    public final int color;
    /** The level it is meant for. */
    public final int level;
    /** Rooms before the master's hall. */
    public final int rooms;
    public final List<String> mobs;
    /** Creatures from other mods mixed in when present. */
    public final List<String> extraMobs;
    public final String boss;
    /** Other masters it may have when their mods are there. */
    public final List<String> altBosses;
    public final String bossName;
    public final float bossHealth;
    /** Dusk Legion experience for every player inside when its master falls. */
    public final long xp;

    GateTier(String id, int color, int level, int rooms, List<String> mobs, List<String> extraMobs, String boss, List<String> altBosses,
             String bossName, float bossHealth, long xp) {
        this.id = id;
        this.color = color;
        this.level = level;
        this.rooms = rooms;
        this.mobs = mobs;
        this.extraMobs = extraMobs;
        this.boss = boss;
        this.altBosses = altBosses;
        this.bossName = bossName;
        this.bossHealth = bossHealth;
        this.xp = xp;
    }

    public static GateTier byIndex(int i) {
        GateTier[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }

    /** The tier a gate near a player of this level tends to be: mostly their own, sometimes one up or down. */
    public static GateTier forLevel(int level, net.minecraft.util.RandomSource r) {
        int t = 0;
        for (GateTier g : values()) {
            if (level >= g.level) {
                t = g.ordinal();
            }
        }
        float roll = r.nextFloat();
        if (roll < 0.15F) {
            t++;
        } else if (roll < 0.35F) {
            t--;
        }
        return byIndex(t);
    }
}
