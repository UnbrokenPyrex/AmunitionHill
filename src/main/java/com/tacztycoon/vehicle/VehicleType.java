package com.tacztycoon.vehicle;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The drivable armoured vehicles. Geometry (parts, seats, muzzles) comes from {@link VehicleGeometry}, generated with the
 * models; the numbers here are the handling and toughness.
 */
public enum VehicleType {
    //            id               width height  hp   bullets expl.  speed  accel   turn tracked step  fuel  burn   turret  amphib
    BATTLE_TANK("battle_tank", 3.4F, 2.7F, 900.0F, 0.04F, 0.55F, 0.4D, 0.015D, 2.6F, true, 1.6F, 4000, 0.45D, 2.4F, false),
    APC("apc", 3.0F, 2.4F, 480.0F, 0.12F, 0.8F, 0.55D, 0.021D, 3.0F, false, 1.25F, 3500, 0.3D, 4.0F, true),
    UTILITY_TRUCK("utility_truck", 2.3F, 2.0F, 240.0F, 0.3F, 1.0F, 0.68D, 0.03D, 4.2F, false, 1.1F, 3000, 0.22D, 6.0F, false),
    TECHNICAL("technical", 2.1F, 1.9F, 150.0F, 0.7F, 1.2F, 0.78D, 0.036D, 4.8F, false, 1.05F, 2000, 0.18D, 7.0F, false);

    public final String id;
    public final float width;
    public final float height;
    public final float maxHealth;
    /** Damage taken from bullets, arrows and other projectiles, as a fraction. */
    public final float bulletMult;
    /** Damage taken from explosions, as a fraction. */
    public final float explosionMult;
    /** Top speed forward, blocks per tick. */
    public final double maxSpeed;
    public final double accel;
    /** Turn rate, degrees per tick. */
    public final float turnRate;
    /** Tracks: turns on the spot and steers the same way in reverse. */
    public final boolean tracked;
    public final float step;
    public final int fuelCapacity;
    /** Fuel used per tick at full throttle. */
    public final double fuelPerTick;
    /** Turret traverse, degrees per tick. */
    public final float turretSpeed;
    /** Floats and swims slowly instead of stalling in deep water. */
    public final boolean amphibious;

    VehicleType(String id, float width, float height, float maxHealth, float bulletMult, float explosionMult, double maxSpeed,
                double accel, float turnRate, boolean tracked, float step, int fuelCapacity, double fuelPerTick, float turretSpeed,
                boolean amphibious) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.maxHealth = maxHealth;
        this.bulletMult = bulletMult;
        this.explosionMult = explosionMult;
        this.maxSpeed = maxSpeed;
        this.accel = accel;
        this.turnRate = turnRate;
        this.tracked = tracked;
        this.step = step;
        this.fuelCapacity = fuelCapacity;
        this.fuelPerTick = fuelPerTick;
        this.turretSpeed = turretSpeed;
        this.amphibious = amphibious;
    }

    public List<VehicleGeometry.Seat> seats() {
        return VehicleGeometry.SEATS.get(id);
    }

    public List<VehicleGeometry.Weapon> weapons() {
        return VehicleGeometry.WEAPONS.get(id);
    }

    public List<VehicleGeometry.Part> parts() {
        return VehicleGeometry.PARTS.get(id);
    }

    @Nullable
    public VehicleGeometry.Part part(String name) {
        for (VehicleGeometry.Part p : parts()) {
            if (p.name().equals(name)) {
                return p;
            }
        }
        return null;
    }

    /** Highest the guns go (negative = up, Minecraft pitch) and how far they dip. */
    public float maxElevation() {
        return this == BATTLE_TANK ? -20.0F : (this == APC ? -45.0F : -60.0F);
    }

    public float maxDepression() {
        return this == BATTLE_TANK ? 9.0F : 12.0F;
    }

    public String kitItem() {
        return id + "_kit";
    }

    @Nullable
    public static VehicleType byId(String id) {
        for (VehicleType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }

    /** How each kind of vehicle weapon behaves. */
    public enum Gun {
        //      ammo item          rounds/item cooldown damage explosion speed  spread
        CANNON("tank_shell", 1, 90, 30.0F, 3.0F, 4.5D, 0.15F),
        AUTOCANNON("autocannon_rounds", 10, 6, 8.0F, 1.0F, 5.0D, 0.5F),
        HMG("hmg_belt", 50, 3, 7.0F, 0.0F, 0.0D, 0.7F),
        MG("hmg_belt", 50, 2, 5.0F, 0.0F, 0.0D, 0.9F);

        public final String ammo;
        public final int roundsPerItem;
        public final int cooldown;
        public final float damage;
        public final float explosion;
        public final double speed;
        public final float spread;

        Gun(String ammo, int roundsPerItem, int cooldown, float damage, float explosion, double speed, float spread) {
            this.ammo = ammo;
            this.roundsPerItem = roundsPerItem;
            this.cooldown = cooldown;
            this.damage = damage;
            this.explosion = explosion;
            this.speed = speed;
            this.spread = spread;
        }

        public boolean hitscan() {
            return speed <= 0.0D;
        }

        public static Gun of(String kind) {
            return switch (kind) {
                case "cannon" -> CANNON;
                case "autocannon" -> AUTOCANNON;
                case "mg" -> MG;
                default -> HMG;
            };
        }
    }
}
