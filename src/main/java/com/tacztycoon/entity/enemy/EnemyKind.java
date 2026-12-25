package com.tacztycoon.entity.enemy;

import java.util.List;

/**
 * The armed undead. Each kind has its own stats, guns, aim and spawning rules. Gun lists name TaCZ default-pack guns
 * and this mod's own; ids missing from the installed TaCZ version are skipped at spawn time.
 */
public enum EnemyKind {
    GUNNER("gunner_zombie", 26, 2, 0.24, 3, 0.0, 1.0F, 5.0F, 2, 4, 30, 60, 4.0, 18.0, 15, 0, false,
            List.of("tacz:glock_17", "tacz:m1911", "tacz:cz75", "tacz:p320", "tacz:m9a4", "tacz:uzi", "tacz:tec_9", "tacz:ump45",
                    "tacz:hk_mp5a5", "tacz:m1897", "tacz:db_short", "tacztycoon:rustbucket", "tacztycoon:marshal",
                    "tacztycoon:hornet", "tacztycoon:bulldog"),
            0x4E6B3A, 0x8A7A55),
    SOLDIER("soldier_zombie", 34, 6, 0.25, 4, 0.1, 1.0F, 3.2F, 3, 6, 25, 50, 6.0, 26.0, 25, 3, false,
            List.of("tacz:ak47", "tacz:m4a1", "tacz:hk416d", "tacz:m16a4", "tacz:scar_l", "tacz:g36k", "tacz:ak74m",
                    "tacz:sks_tactical", "tacz:type_81", "tacz:qbz_95", "tacz:fn_fal", "tacz:mk18", "tacz:aug", "tacz:m870",
                    "tacztycoon:vanguard", "tacztycoon:viper", "tacztycoon:homesteader"),
            0x3F5232, 0x2B2F24),
    JUGGERNAUT("juggernaut", 70, 4, 0.19, 7, 0.85, 1.3F, 4.5F, 6, 14, 30, 60, 4.0, 20.0, 60, 8, false,
            List.of("tacz:m249", "tacz:rpk", "tacz:pkm", "tacz:aa12", "tacz:m1014", "tacz:spas_12", "tacz:hcar",
                    "tacz:fn_evolys", "tacztycoon:warden", "tacztycoon:goliath", "tacztycoon:ironwall"),
            0x2A2D33, 0xB0302A),
    BLAZE_TROOPER("blaze_trooper", 36, 6, 0.26, 5, 0.2, 1.0F, 3.8F, 2, 5, 30, 55, 5.0, 20.0, 35, 0, true,
            List.of("tacztycoon:ember", "tacztycoon:hellhound", "tacztycoon:blaze_thrower", "tacztycoon:dragonbreath"),
            0x5A1E0E, 0xFF8A1A),
    FROST_RAIDER("frost_raider", 32, 5, 0.25, 4, 0.1, 1.0F, 2.6F, 1, 3, 35, 70, 8.0, 30.0, 35, 3, false,
            List.of("tacztycoon:glacier", "tacztycoon:avalanche", "tacz:hk_g3", "tacz:svd", "tacz:mk14"),
            0x9AC8DA, 0x2E5A7A),
    WARLORD("warlord", 200, 6, 0.22, 10, 1.0, 1.45F, 2.4F, 8, 18, 25, 45, 5.0, 28.0, 500, 0, true,
            List.of("tacz:minigun", "tacztycoon:thunderclap", "tacztycoon:tempest", "tacztycoon:nightfall", "tacz:m249", "tacz:pkm"),
            0x1A1A1E, 0xE0B040),
    /** Storm guns; its hits stun (slowness, weakness) and every few seconds it discharges an arc into everyone near its target. */
    SHOCK_TROOPER("shock_trooper", 44, 8, 0.27, 5, 0.2, 1.0F, 3.0F, 3, 7, 20, 45, 5.0, 22.0, 45, 10, false,
            List.of("tacztycoon:stormcaller", "tacztycoon:tempest", "tacz:vector45", "tacz:hk416d"),
            0x1E2A4A, 0x7FE6FF),
    /** Soul marksman: long range, hits wither and heal it, fades out of sight when hurt. */
    SOUL_REAPER("soul_reaper", 50, 6, 0.28, 5, 0.2, 1.0F, 1.6F, 1, 2, 25, 50, 10.0, 34.0, 50, 12, false,
            List.of("tacztycoon:soulreaver", "tacz:svd", "tacz:m700", "tacz:deagle"),
            0x0E1A1A, 0x4AE0D0),
    /** Mini-boss grenadier: auto shotguns at close range and a grenade every few seconds. */
    DEMOLISHER("demolisher", 95, 4, 0.22, 9, 0.9, 1.25F, 3.5F, 2, 5, 30, 60, 4.0, 14.0, 120, 15, false,
            List.of("tacz:aa12", "tacz:m1014", "tacz:spas_12", "tacztycoon:dragonbreath", "tacztycoon:hellhound"),
            0x3A2A10, 0xFF6A1A),
    /** Advances behind a riot shield: shots from the front mostly glance off. Flank it, or use explosives. */
    RIOT_GUARD("riot_guard", 52, 10, 0.21, 6, 0.7, 1.1F, 4.2F, 3, 6, 25, 50, 3.0, 12.0, 55, 8, false,
            List.of("tacz:glock_17", "tacz:uzi", "tacz:ump45", "tacz:m870", "tacz:m1014", "tacztycoon:bulldog", "tacztycoon:hornet",
                    "tacztycoon:arclight"),
            0x1C2430, 0xC8D0D8),
    /** Keeps out of the fight and patches up the wounded dead around it. Shoot it first. */
    FIELD_MEDIC("field_medic", 28, 2, 0.27, 3, 0.0, 1.0F, 5.0F, 1, 3, 40, 80, 9.0, 20.0, 40, 6, false,
            List.of("tacz:glock_17", "tacz:m1911", "tacz:p320", "tacztycoon:marshal", "tacztycoon:mongoose"),
            0xD8D4C4, 0xB02020),
    /** An officer: the dead around it move faster and hit harder while it stands, and falter when it falls. */
    COMMISSAR("commissar", 80, 6, 0.24, 7, 0.5, 1.15F, 2.8F, 2, 5, 25, 50, 6.0, 24.0, 150, 12, false,
            List.of("tacz:deagle", "tacztycoon:judge", "tacztycoon:ranger", "tacztycoon:vanguard", "tacztycoon:firebrand", "tacz:scar_h"),
            0x2A1414, 0xD0A030),
    /** The big boss of late horde nights: heavy guns, grenade barrages, elite reinforcements, a shield when wounded. */
    OVERLORD("overlord", 360, 8, 0.23, 14, 1.0, 1.75F, 2.0F, 10, 24, 20, 40, 5.0, 30.0, 1500, 0, true,
            List.of("tacz:minigun", "tacztycoon:ironwall", "tacztycoon:thunderclap", "tacz:m249", "tacz:pkm"),
            0x0A0A0C, 0xB01818);

    public final String id;
    public final double health;
    public final double armor;
    public final double speed;
    public final double meleeDamage;
    public final double knockbackResist;
    public final float scale;
    /** Extra random aim error in degrees, on top of TaCZ's own spread. */
    public final float spread;
    public final int burstMin;
    public final int burstMax;
    public final int pauseMin;
    public final int pauseMax;
    /** Preferred distance band to the target. */
    public final double minRange;
    public final double maxRange;
    /** Dollars paid to the player who kills one. */
    public final double bounty;
    /** Natural spawns only from this in-game day on (0 = always). */
    public final int minDay;
    public final boolean fireImmune;
    public final List<String> guns;
    public final int eggBase;
    public final int eggSpots;

    EnemyKind(String id, double health, double armor, double speed, double meleeDamage, double knockbackResist, float scale,
              float spread, int burstMin, int burstMax, int pauseMin, int pauseMax, double minRange, double maxRange,
              double bounty, int minDay, boolean fireImmune, List<String> guns, int eggBase, int eggSpots) {
        this.id = id;
        this.health = health;
        this.armor = armor;
        this.speed = speed;
        this.meleeDamage = meleeDamage;
        this.knockbackResist = knockbackResist;
        this.scale = scale;
        this.spread = spread;
        this.burstMin = burstMin;
        this.burstMax = burstMax;
        this.pauseMin = pauseMin;
        this.pauseMax = pauseMax;
        this.minRange = minRange;
        this.maxRange = maxRange;
        this.bounty = bounty;
        this.minDay = minDay;
        this.fireImmune = fireImmune;
        this.guns = guns;
        this.eggBase = eggBase;
        this.eggSpots = eggSpots;
    }

    /** Ticks this kind aims before each burst (times enemies.aimTimeScale); the aim locks for the last part of it. */
    public int windup() {
        return switch (this) {
            case SOUL_REAPER -> 34;
            case FROST_RAIDER -> 28;
            case JUGGERNAUT, OVERLORD -> 24;
            case WARLORD, DEMOLISHER, COMMISSAR -> 20;
            case RIOT_GUARD -> 22;
            default -> 18;
        };
    }

    public boolean isBoss() {
        return this == WARLORD || this == OVERLORD;
    }

    /** How readily it ducks behind cover between bursts (times enemies.coverChance): heavies and bosses stand their ground. */
    public double coverFactor() {
        return switch (this) {
            case SOLDIER, FROST_RAIDER -> 1.0D;
            case SOUL_REAPER, FIELD_MEDIC -> 0.9D;
            case GUNNER -> 0.75D;
            case SHOCK_TROOPER -> 0.6D;
            case BLAZE_TROOPER -> 0.4D;
            default -> 0.0D;
        };
    }

    /** Light, quick kinds go round the side when their squad is big enough. */
    public boolean canFlank() {
        return this == GUNNER || this == SOLDIER || this == BLAZE_TROOPER || this == SHOCK_TROOPER;
    }

    /** Throws grenades at its target. */
    public boolean grenadier() {
        return this == DEMOLISHER || this == OVERLORD;
    }
}
