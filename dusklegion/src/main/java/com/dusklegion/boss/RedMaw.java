package com.dusklegion.boss;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Varkath, the Red Maw: the Crimson gate's master, a hound the size of a cart with a back of bone. It is quick and it
 * reads you: a snapping bite in front, a pounce that crosses the room in a breath, a tail that sweeps all round it, a
 * charge down a long line. Bloodied, it howls up geysers of blood under you and everywhere, and chains three pounces
 * together, each one aimed afresh.
 */
public class RedMaw extends GateBoss {
    public static final int BITE = 1, POUNCE = 2, TAIL = 3, CHARGE = 4, HOWL = 5, FRENZY = 6, FEINT = 7, ZIGZAG = 8;
    private static final List<BossAttack> MOVES = List.of(
            new BossAttack(BITE, 14, 3, 14, 40, 0.0F, 5.0F, 0, 6),
            new BossAttack(POUNCE, 18, 12, 18, 90, 5.0F, 15.0F, 0, 5),
            new BossAttack(TAIL, 16, 6, 16, 70, 0.0F, 4.5F, 0, 4),
            new BossAttack(CHARGE, 22, 18, 22, 140, 7.0F, 20.0F, 0, 3),
            new BossAttack(HOWL, 24, 36, 14, 260, 0.0F, 20.0F, 1, 3),
            new BossAttack(FRENZY, 12, 78, 20, 200, 3.0F, 16.0F, 1, 4),
            // it shows you a pounce and does not make it: it rears back and the tail sweeps everything round it
            new BossAttack(FEINT, 16, 16, 16, 170, 0.0F, 9.0F, 0, 3),
            // three quick dashes, zig and zag, each one shown down its line a breath before
            new BossAttack(ZIGZAG, 12, 44, 18, 200, 4.0F, 18.0F, 1, 3));
    private static final UUID RAGE_SPEED = UUID.fromString("6f1d2c3b-4a5e-4f60-8b71-92a3b4c5d6e7");
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.04F, 0.03F), 1.4F);
    /** A frenzy is three pounces, thirty ticks each: crouch (12), in the air (12), land (6). */
    private static final int LEAP_SEG = 30;

    private Vec3 from = Vec3.ZERO;
    private Vec3 spot = Vec3.ZERO;
    private final List<Vec3> geysers = new ArrayList<>();
    private final Set<Integer> struck = new HashSet<>();

    public RedMaw(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 340.0D).add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D).add(Attributes.ARMOR, 8.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected List<BossAttack> moves() {
        return MOVES;
    }

    @Override
    public int color() {
        return Telegraph.RED;
    }

    @Override
    protected float reach() {
        return 3.6F;
    }

    @Override
    protected float poiseMax() {
        return 48.0F;
    }

    @Override
    protected void perform(BossAttack a, int t, @Nullable LivingEntity target) {
        Vec3 pos = position();
        switch (a.id()) {
            case FEINT -> {
                track(target, t, 8);
                if (t == 8) {
                    // the pounce it shows you...
                    warnLine(pos, this.aimYaw, 10.0F, 2.6F, a.windup() - 8);
                    sound(SoundEvents.WOLF_GROWL, 1.4F, 0.5F);
                } else if (t == a.windup()) {
                    // ...is not the one it makes: it hops back and the tail comes round
                    move(MoverType.SELF, forward().scale(-1.4D));
                    warnCircle(position(), 5.0F, 12);
                } else if (t == a.windup() + 12) {
                    hitCircle(position(), 5.0F, 1.2F, 1.4D);
                    burst(ParticleTypes.SWEEP_ATTACK, position().add(0.0D, 0.8D, 0.0D), 8, 2.5D, 0.0D);
                    burst(BLOOD, position(), 20, 2.5D, 0.02D);
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
                }
            }
            case ZIGZAG -> {
                for (int k = 0; k < 3; k++) {
                    int go = a.windup() + k * 14;
                    if (t == go - 10) {
                        Vec3 at = target != null ? target.position() : position().add(forward().scale(8.0D));
                        faceTo(at);
                        this.aimYaw += (k % 2 == 0 ? 30.0F : -30.0F);
                        setYRot(this.aimYaw);
                        this.yBodyRot = this.aimYaw;
                        this.struck.clear();
                        warnLine(position(), this.aimYaw, 7.5F, 2.4F, 10);
                        sound(SoundEvents.WOLF_GROWL, 1.0F, 0.8F);
                    } else if (t >= go && t < go + 5) {
                        move(MoverType.SELF, forward().scale(1.5D));
                        for (LivingEntity e : victims(getBoundingBox().inflate(0.6D, 0.2D, 0.6D))) {
                            if (this.struck.add(e.getId())) {
                                hurtOne(e, 1.0F, 1.2D);
                            }
                        }
                        burst(BLOOD, position(), 4, 0.6D, 0.01D);
                    }
                }
            }
            case BITE -> {
                track(target, t, 6);
                if (t == 0) {
                    sound(SoundEvents.WOLF_GROWL, 1.4F, 0.5F);
                } else if (t == 6) {
                    warnCone(pos, this.aimYaw, 5.0F, 50.0F, a.windup() - 6);
                } else if (t == a.windup()) {
                    hitCone(pos, this.aimYaw, 5.0F, 50.0F, 1.0F, 0.5D);
                    sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.4F, 0.6F);
                    burst(BLOOD, pos.add(forward().scale(3.0D)).add(0.0D, 1.0D, 0.0D), 16, 0.8D, 0.05D);
                }
            }
            case POUNCE -> pounce(a.windup(), a.active(), t, 0, target, 1.2F);
            case TAIL -> {
                if (t == 0) {
                    warnCircle(pos, 5.2F, a.windup());
                    sound(SoundEvents.RAVAGER_STUNNED, 1.0F, 0.7F);
                } else if (t == a.windup() + 2) {
                    hitCircle(pos, 5.2F, 1.0F, 1.4D);
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
                    for (int i = 0; i < 16; i++) {
                        double ang = i * Math.PI / 8.0D;
                        burst(ParticleTypes.SWEEP_ATTACK, pos.add(Math.cos(ang) * 3.5D, 0.6D, Math.sin(ang) * 3.5D), 1, 0.1D, 0.0D);
                    }
                }
            }
            case CHARGE -> {
                track(target, t, 10);
                if (t == 10) {
                    this.struck.clear();
                    warnLine(pos, this.aimYaw, 20.0F, 3.0F, a.windup() - 10);
                    sound(SoundEvents.RAVAGER_ROAR, 1.3F, 0.7F);
                } else if (t >= a.windup() && t < a.windup() + a.active()) {
                    move(MoverType.SELF, forward().scale(1.15D));
                    for (LivingEntity e : victims(getBoundingBox().inflate(0.6D, 0.2D, 0.6D))) {
                        if (this.struck.add(e.getId())) {
                            hurtOne(e, 1.3F, 2.0D);
                        }
                    }
                    if (t % 3 == 0) {
                        sound(SoundEvents.RAVAGER_STEP, 1.3F, 0.6F);
                    }
                    burst(BLOOD, position(), 4, 0.8D, 0.01D);
                }
            }
            case HOWL -> {
                if (t == 0) {
                    sound(SoundEvents.WOLF_HOWL, 2.0F, 0.45F);
                } else if (t == a.windup()) {
                    // geysers under every foe in reach, and all over the floor besides
                    this.geysers.clear();
                    this.struck.clear();
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(24.0D), this::canHit)) {
                        this.geysers.add(sp.position());
                    }
                    if (target != null && !(target instanceof ServerPlayer)) {
                        this.geysers.add(target.position());
                    }
                    for (int i = 0; i < 8 + phase() * 2; i++) {
                        double ang = this.random.nextDouble() * Math.PI * 2.0D, d = 3.0D + this.random.nextDouble() * 11.0D;
                        this.geysers.add(new Vec3(pos.x + Math.cos(ang) * d, pos.y, pos.z + Math.sin(ang) * d));
                    }
                    for (Vec3 g : this.geysers) {
                        warnCircle(g, 2.2F, 20);
                    }
                } else if (t == a.windup() + 20) {
                    for (Vec3 g : this.geysers) {
                        for (LivingEntity e : victims(new net.minecraft.world.phys.AABB(g, g).inflate(2.2D, 2.0D, 2.2D))) {
                            if (e.distanceToSqr(g.x, e.getY(), g.z) <= 2.2D * 2.2D && this.struck.add(e.getId())) {
                                hurtOne(e, 0.9F, 0.2D);
                                e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.9D, 0.0D));
                                e.hurtMarked = true;
                                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                            }
                        }
                        burst(BLOOD, g.add(0.0D, 0.5D, 0.0D), 30, 0.5D, 0.2D);
                        burst(ParticleTypes.FALLING_LAVA, g.add(0.0D, 2.0D, 0.0D), 6, 0.6D, 0.0D);
                    }
                    sound(SoundEvents.GENERIC_SPLASH, 1.6F, 0.5F);
                }
            }
            case FRENZY -> {
                // three pounces, each aimed afresh where you are now
                int k = Math.min(2, t / LEAP_SEG), s = t - k * LEAP_SEG;
                if (k < 3 && t < 3 * LEAP_SEG) {
                    pounce(12, 12, s, k, target, 1.0F);
                }
            }
            default -> {
            }
        }
    }

    /** One pounce: aim (and mark the path and the landing) while it crouches, then a low arc onto the mark. */
    private void pounce(int windup, int air, int s, int k, @Nullable LivingEntity target, float mult) {
        Vec3 pos = position();
        track(target, s, Math.max(0, windup - 8));
        if (s == Math.max(0, windup - 8)) {
            this.struck.clear();
            this.from = pos;
            double reach = target == null ? 9.0D : Math.max(4.0D, Math.min(15.0D, target.distanceTo(this)));
            this.spot = pos.add(forward().scale(reach));
            warnLine(pos, this.aimYaw, (float) reach, 2.6F, 8);
            warnCircle(this.spot, 3.0F, 8 + air);
            sound(SoundEvents.WOLF_GROWL, 1.2F, 0.6F + k * 0.1F);
        } else if (s > windup && s <= windup + air) {
            float f = (s - windup) / (float) air;
            Vec3 p = this.from.lerp(this.spot, f).add(0.0D, Math.sin(f * Math.PI) * 2.5D, 0.0D);
            setNoGravity(true);
            setPos(p.x, p.y, p.z);
            setDeltaMovement(Vec3.ZERO);
            for (LivingEntity e : victims(getBoundingBox().inflate(0.4D, 0.0D, 0.4D))) {
                if (this.struck.add(e.getId())) {
                    hurtOne(e, 0.8F * mult, 1.0D);
                }
            }
            if (s == windup + air) {
                setNoGravity(false);
                setPos(this.spot.x, this.spot.y, this.spot.z);
                hitCircle(this.spot, 3.0F, mult, 1.0D);
                sound(SoundEvents.RAVAGER_ATTACK, 1.4F, 0.6F);
                sound(SoundEvents.GENERIC_EXPLODE, 0.5F, 0.9F);
                burst(ParticleTypes.EXPLOSION, this.spot, 2, 0.8D, 0.0D);
                burst(BLOOD, this.spot.add(0.0D, 0.3D, 0.0D), 24, 1.2D, 0.1D);
            }
        }
    }

    @Override
    protected void onInterrupt() {
        setNoGravity(false);
    }

    @Override
    protected void onRage(int phase) {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(RAGE_SPEED) == null) {
            speed.addPermanentModifier(new AttributeModifier(RAGE_SPEED, "Bloodlust", 0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @Override
    protected void clientTick() {
        if (this.random.nextInt(phase() >= 1 ? 2 : 6) == 0) {
            // blood dripping from the maw (more once it is bloodied)
            double yaw = Math.toRadians(this.yBodyRot);
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            level().addParticle(BLOOD, getX() + fx * 3.6D, getY() + 1.0D, getZ() + fz * 3.6D, 0.0D, -0.05D, 0.0D);
        }
    }

    @Override
    protected SoundEvent rageSound() {
        return SoundEvents.WOLF_HOWL;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WOLF_GROWL;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.5F;
    }
}
