package com.dusklegion.boss;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Ser Hollowmere, the Pale Knight: the first master most callers meet, and a teacher. His greatsword's swings are slow
 * and plain to read: a wide cleave, an overhead slam where the circle shows, a lunge down a line. At half his health his
 * blade takes soul-fire, and he adds a three-blow chain, a leap that lands where you stood, and a ring of fire that races
 * out from his sword (jump it).
 */
public class PaleKnight extends GateBoss {
    public static final int CLEAVE = 1, SLAM = 2, LUNGE = 3, LEAP = 4, SOUL_RING = 5, COMBO = 6, RIPOSTE = 7, CROSS = 8;
    private static final List<BossAttack> MOVES = List.of(
            new BossAttack(CLEAVE, 16, 4, 14, 50, 0.0F, 4.8F, 0, 6),
            new BossAttack(SLAM, 24, 4, 22, 90, 1.5F, 7.0F, 0, 4),
            new BossAttack(LUNGE, 18, 10, 16, 120, 5.0F, 14.0F, 0, 5),
            new BossAttack(LEAP, 20, 14, 20, 170, 4.0F, 16.0F, 1, 4),
            new BossAttack(SOUL_RING, 20, 34, 14, 220, 0.0F, 9.0F, 1, 3),
            new BossAttack(COMBO, 40, 4, 18, 150, 0.0F, 4.5F, 1, 5),
            // he sets his blade in guard: strike him in it and he answers at once (wait it out, or hit him from range)
            new BossAttack(RIPOSTE, 8, 34, 12, 220, 0.0F, 6.0F, 0, 3),
            // the sword driven into the floor: a cross of soul-fire along four lines, then the diagonals
            new BossAttack(CROSS, 22, 20, 16, 220, 0.0F, 12.0F, 1, 3));
    private static final UUID RAGE_SPEED = UUID.fromString("b5a8e1f2-0c3d-4e5f-9a6b-7c8d9e0f1a2b");

    private Vec3 spot = Vec3.ZERO;
    private Vec3 from = Vec3.ZERO;
    private final Set<Integer> struck = new HashSet<>();

    public PaleKnight(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 140.0D).add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D).add(Attributes.ARMOR, 10.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected List<BossAttack> moves() {
        return MOVES;
    }

    @Override
    public int color() {
        return phase() >= 1 ? Telegraph.SOUL : Telegraph.RED;
    }

    @Override
    protected float reach() {
        return 3.2F;
    }

    @Override
    protected void perform(BossAttack a, int t, @Nullable LivingEntity target) {
        Vec3 pos = position();
        switch (a.id()) {
            case RIPOSTE -> {
                if (t == 0) {
                    this.countered = false;
                    this.riposteFrom = null;
                    sound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1.4F, 0.6F);
                }
                boolean open = t >= a.windup() && t < a.windup() + a.active() && !this.countered;
                this.guarding = open;
                if (open) {
                    if (t % 4 == 0) {
                        burst(ParticleTypes.END_ROD, position().add(forward().scale(0.6D)).add(0.0D, 1.8D, 0.0D), 2, 0.2D, 0.01D);
                    }
                    if (this.riposteFrom != null && this.riposteFrom.isAlive()) {
                        // the answer: a cleave at whoever struck him, quicker than any he swings on his own
                        this.countered = true;
                        this.guarding = false;
                        faceTo(this.riposteFrom.position());
                        warnCone(position(), this.aimYaw, 5.2F, 80.0F, 4);
                        swing(5.2F, 80.0F, 1.7F);
                        sound(SoundEvents.SHIELD_BLOCK, 1.4F, 0.6F);
                        com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion boss: {} ripostes", getName().getString());
                    }
                }
            }
            case CROSS -> {
                if (t == 0) {
                    for (int k = 0; k < 4; k++) {
                        warnLine(pos, this.aimYaw + k * 90.0F, 13.0F, 2.2F, a.windup());
                    }
                    sound(SoundEvents.ARMOR_EQUIP_IRON, 1.2F, 0.5F);
                } else if (t == a.windup()) {
                    impact(pos, 1.5F);
                    for (int k = 0; k < 4; k++) {
                        float yaw = this.aimYaw + k * 90.0F;
                        hitLine(pos, yaw, 13.0F, 2.2F, 1.3F, 0.7D);
                        flameLine(pos, yaw, 13);
                        warnLine(pos, yaw + 45.0F, 13.0F, 2.2F, 14);
                    }
                } else if (t == a.windup() + 14) {
                    for (int k = 0; k < 4; k++) {
                        float yaw = this.aimYaw + 45.0F + k * 90.0F;
                        hitLine(pos, yaw, 13.0F, 2.2F, 1.3F, 0.7D);
                        flameLine(pos, yaw, 13);
                    }
                    sound(SoundEvents.GENERIC_EXPLODE, 0.8F, 0.7F);
                }
            }
            case CLEAVE -> {
                if (t == 0) {
                    warnCone(pos, this.aimYaw, 4.8F, 65.0F, a.windup());
                    sound(SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.6F);
                } else if (t == a.windup()) {
                    swing(4.8F, 65.0F, 1.0F);
                }
            }
            case SLAM -> {
                if (t == 0) {
                    double reach = target == null ? 4.0D : Math.min(5.5D, Math.max(1.5D, target.distanceTo(this)));
                    this.spot = pos.add(forward().scale(reach));
                    warnCircle(this.spot, 2.6F, a.windup());
                } else if (t == a.windup()) {
                    hitCircle(this.spot, 2.6F, 1.5F, 0.9D);
                    impact(this.spot, 2.6F);
                }
            }
            case LUNGE -> {
                if (t == 0) {
                    this.struck.clear();
                    warnLine(pos, this.aimYaw, 12.0F, 2.4F, a.windup());
                    sound(SoundEvents.IRON_GOLEM_STEP, 1.2F, 0.6F);
                } else if (t >= a.windup() && t < a.windup() + a.active()) {
                    move(MoverType.SELF, forward().scale(1.2D));
                    for (LivingEntity e : victims(getBoundingBox().inflate(0.8D, 0.2D, 0.8D))) {
                        if (this.struck.add(e.getId())) {
                            hurtOne(e, 1.1F, 1.3D);
                        }
                    }
                    burst(ParticleTypes.CLOUD, position(), 2, 0.3D, 0.01D);
                }
            }
            case LEAP -> {
                if (t == 0) {
                    this.from = pos;
                    double reach = target == null ? 8.0D : Math.min(14.0D, target.distanceTo(this));
                    this.spot = pos.add(forward().scale(reach));
                    warnCircle(this.spot, 3.2F, a.windup() + a.active());
                } else if (t > a.windup() && t <= a.windup() + a.active()) {
                    // a high arc from where he stood to the circle
                    float f = (t - a.windup()) / (float) a.active();
                    Vec3 p = this.from.lerp(this.spot, f).add(0.0D, Math.sin(f * Math.PI) * 5.0D, 0.0D);
                    setNoGravity(true);
                    setPos(p.x, p.y, p.z);
                    setDeltaMovement(Vec3.ZERO);
                    if (t == a.windup() + a.active()) {
                        setNoGravity(false);
                        setPos(this.spot.x, this.spot.y, this.spot.z);
                        hitCircle(this.spot, 3.2F, 1.6F, 1.1D);
                        impact(this.spot, 3.2F);
                    }
                }
            }
            case SOUL_RING -> {
                if (t == 0) {
                    this.struck.clear();
                    warnCircle(pos, 1.5F, a.windup());
                } else if (t == a.windup()) {
                    impact(pos, 1.5F);
                    warnRing(pos, 0.5F, 11.0F, 24);
                } else if (t == a.windup() + 10) {
                    warnRing(pos, 0.5F, 11.0F, 24);
                }
                // two waves of soul-fire, a band each, racing out: on the ground when one passes, you burn
                for (int w = 0; w < 2; w++) {
                    int start = a.windup() + w * 10;
                    if (t > start && t <= start + 24) {
                        float r = 0.5F + 10.5F * (t - start) / 24.0F;
                        for (LivingEntity e : victims(getBoundingBox().inflate(12.0D, 2.0D, 12.0D))) {
                            double d = Math.sqrt(e.distanceToSqr(pos.x, e.getY(), pos.z));
                            if (Math.abs(d - r) < 0.8D && (e.onGround() || e.getY() - pos.y < 0.5D) && this.struck.add(e.getId() * 2 + w)) {
                                hurtOne(e, 0.8F, 0.5D);
                                e.setSecondsOnFire(3);
                            }
                        }
                        if (t % 2 == 0) {
                            for (int i = 0; i < 16; i++) {
                                double ang = i * Math.PI / 8.0D + t * 0.05D;
                                burst(ParticleTypes.SOUL_FIRE_FLAME, pos.add(Math.cos(ang) * r, 0.0D, Math.sin(ang) * r), 1, 0.05D, 0.01D);
                            }
                        }
                    }
                }
            }
            case COMBO -> {
                // three blows: a cleave, a backhand, an overhead
                if (t == 0) {
                    warnCone(pos, this.aimYaw, 4.5F, 65.0F, 12);
                } else if (t == 12) {
                    swing(4.5F, 65.0F, 0.9F);
                    if (target != null) {
                        faceTo(target.position());
                    }
                    warnCone(position(), this.aimYaw, 4.5F, 65.0F, 12);
                } else if (t == 24) {
                    swing(4.5F, 65.0F, 0.9F);
                    double reach = target == null ? 3.5D : Math.min(5.0D, Math.max(1.5D, target.distanceTo(this)));
                    if (target != null) {
                        faceTo(target.position());
                    }
                    this.spot = position().add(forward().scale(reach));
                    warnCircle(this.spot, 2.6F, 16);
                } else if (t == 40) {
                    hitCircle(this.spot, 2.6F, 1.5F, 1.0D);
                    impact(this.spot, 2.6F);
                }
            }
            default -> {
            }
        }
    }

    private LivingEntity riposteFrom;
    private boolean guarding;
    private boolean countered;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // in guard: the blow mostly glances off, and whoever struck close gets the answer
        if (this.guarding && !level().isClientSide && source.getEntity() instanceof LivingEntity le && le.distanceTo(this) < 7.0D) {
            if (this.riposteFrom == null) {
                this.riposteFrom = le;
            }
            amount *= 0.3F;
        }
        return super.hurt(source, amount);
    }

    private void flameLine(Vec3 from, float yaw, int length) {
        double r = Math.toRadians(yaw);
        Vec3 dir = new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
        for (int i = 1; i <= length; i++) {
            burst(phase() >= 1 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, from.add(dir.scale(i)), 3, 0.4D, 0.04D);
        }
    }

    private void swing(float r, float half, float mult) {
        hitCone(position(), this.aimYaw, r, half, mult, 0.6D);
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.6F);
        Vec3 f = forward();
        burst(ParticleTypes.SWEEP_ATTACK, position().add(f.scale(2.0D)).add(0.0D, 1.2D, 0.0D), 3, 1.0D, 0.0D);
        if (phase() >= 1) {
            burst(ParticleTypes.SOUL_FIRE_FLAME, position().add(f.scale(2.5D)).add(0.0D, 1.0D, 0.0D), 14, 1.2D, 0.02D);
        }
    }

    private void impact(Vec3 at, float r) {
        sound(SoundEvents.ANVIL_LAND, 1.0F, 0.5F);
        sound(SoundEvents.GENERIC_EXPLODE, 0.6F, 0.8F);
        burst(ParticleTypes.EXPLOSION, at, 2, r * 0.3D, 0.0D);
        burst(phase() >= 1 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.CRIT, at, 30, r * 0.5D, 0.15D);
    }

    @Override
    protected void onInterrupt() {
        setNoGravity(false);
        this.guarding = false;
    }

    @Override
    protected void onRage(int phase) {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(RAGE_SPEED) == null) {
            speed.addPermanentModifier(new AttributeModifier(RAGE_SPEED, "Soul-fire", 0.15D, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @Override
    protected void clientTick() {
        if (phase() >= 1 && this.random.nextInt(2) == 0) {
            // soul-fire licking along the blade (about where his sword hand is)
            double yaw = Math.toRadians(this.yBodyRot);
            double side = -1.0D;
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double rx = Math.cos(yaw) * side, rz = Math.sin(yaw) * side;
            double along = this.random.nextDouble() * 2.2D;
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + rx * 0.9D + fx * along, getY() + 1.1D + this.random.nextDouble() * 0.3D,
                    getZ() + rz * 0.9D + fz * along, 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.4F;
    }

    @Override
    protected float poiseMax() {
        return 36.0F;
    }
}
