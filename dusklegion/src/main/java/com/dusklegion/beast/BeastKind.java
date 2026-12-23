package com.dusklegion.beast;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * The gates' own beasts: twenty-two kinds, each drawn from a free (CC0) model and rigged with its own motion, each with
 * its own way of fighting. Most fight close; some shoot, breathe, leap, slip behind you or call others up.
 */
public enum BeastKind {
    GRAVE_WRAITH("grave_wraith", 0.7F, 1.7F, 20, 4, 0.28, 0, Move.FLY, Skill.DRAIN, "ectoplasm", true,
            SoundEvents.VEX_AMBIENT, SoundEvents.VEX_HURT, SoundEvents.VEX_DEATH, 0xD8E6EE, 0x6E8AA8),
    CRYPT_WARDEN("crypt_warden", 0.6F, 1.9F, 34, 4, 0.24, 4, Move.GROUND, Skill.GRAVE_BOLT, "warden_lantern", false,
            SoundEvents.WITCH_AMBIENT, SoundEvents.WITCH_HURT, SoundEvents.WITCH_DEATH, 0x3A3044, 0xC8B070),
    BONE_THRALL("bone_thrall", 0.6F, 1.9F, 18, 3, 0.26, 2, Move.GROUND, Skill.NONE, "", false,
            SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH, 0xE6E0CC, 0x8A8270),
    BLOOD_NOBLE("blood_noble", 0.6F, 1.95F, 40, 6, 0.30, 4, Move.GROUND, Skill.BLINK, "blood_vial", false,
            SoundEvents.EVOKER_AMBIENT, SoundEvents.EVOKER_HURT, SoundEvents.EVOKER_DEATH, 0x5A0E1A, 0xE8D0C0),
    ROTTING_DEAD("rotting_dead", 0.6F, 1.9F, 22, 3, 0.23, 2, Move.GROUND, Skill.NONE, "", false,
            SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH, 0x5E7A48, 0x3A4A30),
    GATE_KNIGHT("gate_knight", 0.6F, 2.0F, 36, 6, 0.25, 10, Move.GROUND, Skill.SHIELD_BASH, "knight_crest", false,
            SoundEvents.IRON_GOLEM_STEP, SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH, 0x8A94A0, 0x3A4A6A),
    HOLLOW_CULTIST("hollow_cultist", 0.6F, 1.95F, 24, 3, 0.27, 0, Move.GROUND, Skill.CURSE_BOLT, "hollow_idol", false,
            SoundEvents.ILLUSIONER_AMBIENT, SoundEvents.ILLUSIONER_HURT, SoundEvents.ILLUSIONER_DEATH, 0x3A2A5A, 0xB070FF),
    MARAUDER("marauder", 0.6F, 1.95F, 26, 4, 0.29, 3, Move.GROUND, Skill.VOLLEY, "marauder_coin", false,
            SoundEvents.PILLAGER_AMBIENT, SoundEvents.PILLAGER_HURT, SoundEvents.PILLAGER_DEATH, 0x8A5A3A, 0xD8B070),
    GATE_ORC("gate_orc", 0.8F, 2.2F, 42, 7, 0.27, 6, Move.GROUND, Skill.LEAP, "orc_tusk", false,
            SoundEvents.PIGLIN_BRUTE_AMBIENT, SoundEvents.PIGLIN_BRUTE_HURT, SoundEvents.PIGLIN_BRUTE_DEATH, 0x5E8A3A, 0x3A2A1A),
    EMBER_FIEND("ember_fiend", 0.8F, 2.1F, 38, 6, 0.27, 4, Move.GROUND, Skill.FIRE_BOLT, "ember_heart", false,
            SoundEvents.BLAZE_AMBIENT, SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH, 0xC0301A, 0xFFB040),
    SHADE_STALKER("shade_stalker", 0.6F, 1.85F, 30, 6, 0.33, 2, Move.GROUND, Skill.BLINK, "shadow_silk", false,
            SoundEvents.ENDERMAN_AMBIENT, SoundEvents.ENDERMAN_HURT, SoundEvents.ENDERMAN_DEATH, 0x1A1A24, 0xC03040),
    FROST_YETI("frost_yeti", 1.1F, 2.6F, 60, 8, 0.24, 6, Move.GROUND, Skill.FROST_ROAR, "frost_core", false,
            SoundEvents.POLAR_BEAR_WARNING, SoundEvents.POLAR_BEAR_HURT, SoundEvents.POLAR_BEAR_DEATH, 0xE6F0F8, 0x7AAED8),
    STAR_SPAWN("star_spawn", 0.7F, 2.0F, 40, 6, 0.28, 4, Move.GROUND, Skill.VOID_BEAM, "void_shard", false,
            SoundEvents.ENDERMITE_AMBIENT, SoundEvents.ENDERMITE_HURT, SoundEvents.ENDERMITE_DEATH, 0x6A3AA8, 0x40F0C0),
    GATE_OOZE("gate_ooze", 0.9F, 1.0F, 26, 4, 0.22, 0, Move.GROUND, Skill.ACID_CLOUD, "ooze_gel", false,
            SoundEvents.SLIME_SQUISH, SoundEvents.SLIME_HURT, SoundEvents.SLIME_DEATH, 0x6AB04A, 0x2A6A2A),
    WATCHER_DRONE("watcher_drone", 0.8F, 0.9F, 20, 3, 0.30, 4, Move.FLY, Skill.LASER, "drone_lens", false,
            SoundEvents.BEACON_AMBIENT, SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH, 0x4A5260, 0xF03030),
    IRON_STRIDER("iron_strider", 1.2F, 1.3F, 48, 7, 0.26, 12, Move.GROUND, Skill.CHARGE, "strider_plating", false,
            SoundEvents.IRON_GOLEM_STEP, SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH, 0x5A6068, 0xF0C040),
    DEEP_CRAWLER("deep_crawler", 0.9F, 0.8F, 16, 3, 0.32, 6, Move.GROUND, Skill.LEAP, "crawler_carapace", false,
            SoundEvents.SILVERFISH_AMBIENT, SoundEvents.SILVERFISH_HURT, SoundEvents.SILVERFISH_DEATH, 0x3A5A6A, 0x40D0F0),
    GATE_BAT("gate_bat", 0.6F, 0.7F, 8, 2, 0.34, 0, Move.FLY, Skill.DRAIN, "", false,
            SoundEvents.BAT_AMBIENT, SoundEvents.BAT_HURT, SoundEvents.BAT_DEATH, 0x3A2A2A, 0xC04040),
    CINDER_DRAKE("cinder_drake", 1.4F, 1.6F, 56, 8, 0.30, 6, Move.FLY, Skill.FIRE_BREATH, "drake_scale", false,
            SoundEvents.ENDER_DRAGON_GROWL, SoundEvents.ENDER_DRAGON_HURT, SoundEvents.BLAZE_DEATH, 0x7A2A1A, 0xFF8030),
    HIVE_WASP("hive_wasp", 0.6F, 0.6F, 10, 2, 0.34, 0, Move.FLY, Skill.STING, "venom_sac", false,
            SoundEvents.BEE_LOOP_AGGRESSIVE, SoundEvents.BEE_HURT, SoundEvents.BEE_DEATH, 0xE8B030, 0x2A2A1A),
    MARSH_FROG("marsh_frog", 0.9F, 0.6F, 14, 3, 0.26, 0, Move.GROUND, Skill.LEAP, "", false,
            SoundEvents.FROG_AMBIENT, SoundEvents.FROG_HURT, SoundEvents.FROG_DEATH, 0x5A8A3A, 0xD0B040),
    PLAGUE_RAT("plague_rat", 0.5F, 0.45F, 6, 2, 0.33, 0, Move.GROUND, Skill.STING, "", false,
            SoundEvents.SILVERFISH_AMBIENT, SoundEvents.SILVERFISH_HURT, SoundEvents.SILVERFISH_DEATH, 0x6A5A4A, 0x9AB040);

    /** How it gets about. */
    public enum Move { GROUND, FLY }

    /** Its trick, besides the bite or blow everyone has. */
    public enum Skill {
        NONE, DRAIN, GRAVE_BOLT, CURSE_BOLT, FIRE_BOLT, VOID_BEAM, LASER, BLINK, LEAP, VOLLEY, SHIELD_BASH, FROST_ROAR, FIRE_BREATH,
        ACID_CLOUD, CHARGE, STING;

        /** A bolt or beam: it stops, aims for a moment (a thin line shows where) and lets go along that line. */
        public boolean bolt() {
            return this == GRAVE_BOLT || this == CURSE_BOLT || this == FIRE_BOLT || this == VOID_BEAM || this == LASER;
        }

        /** Fights from range. */
        public boolean ranged() {
            return bolt() || this == VOLLEY;
        }
    }

    public final String id;
    public final float width;
    public final float height;
    public final double health;
    public final double damage;
    public final double speed;
    public final double armor;
    public final Move move;
    public final Skill skill;
    /** The trophy it drops ("" for none of its own). */
    public final String trophy;
    /** See-through (drawn translucent). */
    public final boolean ghost;
    public final SoundEvent ambient;
    public final SoundEvent hurt;
    public final SoundEvent death;
    public final int eggBack;
    public final int eggSpots;

    BeastKind(String id, float width, float height, double health, double damage, double speed, double armor, Move move, Skill skill, String trophy,
              boolean ghost, SoundEvent ambient, SoundEvent hurt, SoundEvent death, int eggBack, int eggSpots) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.armor = armor;
        this.move = move;
        this.skill = skill;
        this.trophy = trophy;
        this.ghost = ghost;
        this.ambient = ambient;
        this.hurt = hurt;
        this.death = death;
        this.eggBack = eggBack;
        this.eggSpots = eggSpots;
    }

    /** It has a head that follows what it looks at (the humanoid ones). */
    public boolean turnsHead() {
        return switch (this) {
            case BLOOD_NOBLE, BONE_THRALL, CRYPT_WARDEN, EMBER_FIEND, FROST_YETI, GATE_KNIGHT, GATE_ORC, HOLLOW_CULTIST, MARAUDER, ROTTING_DEAD,
                 SHADE_STALKER, STAR_SPAWN -> true;
            default -> false;
        };
    }

    /** Has an "attack" and a "cast" motion of its own (the rest use their attack for both). */
    public boolean hasCast() {
        return switch (this) {
            case DEEP_CRAWLER, GATE_BAT, GATE_OOZE, HIVE_WASP, MARSH_FROG, PLAGUE_RAT -> false;
            default -> true;
        };
    }

    public String key() {
        return "dusklegion:" + id;
    }

    public static BeastKind byId(String id) {
        for (BeastKind k : values()) {
            if (k.id.equals(id) || k.key().equals(id)) {
                return k;
            }
        }
        return null;
    }
}
