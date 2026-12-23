package com.dusklegion.boss;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Gorrask the Sunscarred: a hulk with a burning maul, slow and crushing. He smashes where the circle shows, sweeps a wide
 * arc (step back, out of it), hurls a boulder at where you stand, and pounds the floor into three shockwaves (jump each).
 * In his rage he splits the floor into burning fissures along lines (stand between them) and charges straight through.
 */
public class Sunscarred extends GateBoss {
    public static final int SMASH = 1, SWEEP = 2, HURL = 3, QUAKE = 4, FISSURES = 5, CHARGE = 6, SEIZE = 7, METEORS = 8;
    private static final List<BossAttack> MOVES = List.of(
            new BossAttack(SMASH, 26, 4, 24, 60, 0.0F, 6.0F, 0, 6),
            new BossAttack(SWEEP, 22, 4, 18, 70, 0.0F, 5.5F, 0, 5),
            new BossAttack(HURL, 30, 12, 16, 120, 6.0F, 20.0F, 0, 5),
            new BossAttack(QUAKE, 24, 44, 14, 200, 0.0F, 12.0F, 0, 3),
            new BossAttack(FISSURES, 30, 6, 20, 180, 0.0F, 16.0F, 1, 4),
            new BossAttack(CHARGE, 20, 16, 22, 160, 6.0F, 18.0F, 1, 4),
            // a quick grab with his free hand (shorter wind-up than anything else he does): caught, you are flung
            new BossAttack(SEIZE, 13, 4, 22, 150, 0.0F, 4.0F, 0, 4),
            // the maul raised to the sky: burning rocks come down where you stand and all about, one after another
            new BossAttack(METEORS, 24, 44, 16, 260, 0.0F, 24.0F, 1, 3));
    private static final UUID RAGE_SPEED = UUID.fromString("c6b9f2a3-1d4e-4f6a-8b7c-8d9e0f1a2b3c");

    private Vec3 spot = Vec3.ZERO;
    private final List<Float> lines = new ArrayList<>();
    private final Set<Integer> struck = new HashSet<>();

    public Sunscarred(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240.0D).add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D).add(Attributes.ARMOR, 6.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected List<BossAttack> moves() {
        return MOVES;
    }

    @Override
    public int color() {
        return Telegraph.ORANGE;
    }

    @Override
    protected float reach() {
        return 3.8F;
    }

    @Override
    protected float poiseMax() {
        return 60.0F;
    }

    @Override
    protected void perform(BossAttack a, int t, @Nullable LivingEntity target) {
        Vec3 pos = position();
        switch (a.id()) {
            case SEIZE -> {
                track(target, t, 4);
                if (t == 4) {
                    warnCone(pos, this.aimYaw, 3.8F, 45.0F, a.windup() - 4);
                    sound(SoundEvents.RAVAGER_ROAR, 0.8F, 1.4F);
                } else if (t == a.windup()) {
                    double fy = Math.toRadians(this.aimYaw);
                    for (LivingEntity e : victims(getBoundingBox().inflate(4.0D, 1.0D, 4.0D))) {
                        double dx = e.getX() - pos.x, dz = e.getZ() - pos.z, d = Math.sqrt(dx * dx + dz * dz);
                        if (d <= 3.8D + e.getBbWidth() * 0.5D && (d < 0.8D || (dx * -Math.sin(fy) + dz * Math.cos(fy)) / d >= Math.cos(Math.toRadians(45.0D)))) {
                            hurtOne(e, 1.3F, 0.0D);
                            // flung up and away over his shoulder
                            e.setDeltaMovement(-Math.sin(fy) * 1.6D, 1.1D, Math.cos(fy) * 1.6D);
                            e.hurtMarked = true;
                            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                        }
                    }
                    sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6F, 0.5F);
                }
            }
            case METEORS -> {
                if (t == 0) {
                    this.rocks.clear();
                    for (net.minecraft.world.entity.player.Player pl : level().getEntitiesOfClass(net.minecraft.world.entity.player.Player.class,
                            getBoundingBox().inflate(24.0D), p -> !p.isSpectator() && !p.isCreative())) {
                        this.rocks.add(pl.position());
                    }
                    for (int k = 0; k < 5; k++) {
                        double ang = this.random.nextDouble() * Math.PI * 2.0D, r = 3.0D + this.random.nextDouble() * 9.0D;
                        this.rocks.add(pos.add(Math.cos(ang) * r, 0.0D, Math.sin(ang) * r));
                    }
                    for (int k = 0; k < this.rocks.size(); k++) {
                        warnCircle(this.rocks.get(k), 2.4F, a.windup() + k * 5);
                    }
                    sound(SoundEvents.BLAZE_SHOOT, 1.6F, 0.5F);
                }
                for (int k = 0; k < this.rocks.size(); k++) {
                    if (t == a.windup() + k * 5) {
                        Vec3 at = this.rocks.get(k);
                        hitCircle(at, 2.4F, 1.4F, 0.8D);
                        quake(at, 2.4F);
                        burst(ParticleTypes.LAVA, at, 10, 1.0D, 0.1D);
                    }
                }
            }
            case SMASH -> {
                if (t == 0) {
                    this.spot = pos.add(forward().scale(3.2D));
                    warnCircle(this.spot, 3.0F, a.windup());
                    sound(SoundEvents.RAVAGER_STEP, 1.2F, 0.6F);
                } else if (t == a.windup()) {
                    hitCircle(this.spot, 3.0F, 1.6F, 1.0D);
                    quake(this.spot, 3.0F);
                }
            }
            case SWEEP -> {
                if (t == 0) {
                    warnCone(pos, this.aimYaw, 5.5F, 80.0F, a.windup());
                } else if (t == a.windup()) {
                    hitCone(pos, this.aimYaw, 5.5F, 80.0F, 1.2F, 1.6D);
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.4F);
                    burst(ParticleTypes.SWEEP_ATTACK, pos.add(forward().scale(2.5D)).add(0.0D, 1.4D, 0.0D), 4, 1.5D, 0.0D);
                    burst(ParticleTypes.FLAME, pos.add(forward().scale(3.0D)).add(0.0D, 1.0D, 0.0D), 20, 2.0D, 0.02D);
                }
            }
            case HURL -> {
                if (t == 0) {
                    this.spot = target == null ? pos.add(forward().scale(10.0D)) : target.position();
                    warnCircle(this.spot, 2.8F, a.windup() + a.active());
                } else if (t > a.windup() && t <= a.windup() + a.active()) {
                    // the boulder's flight: a burning stone arcing to the circle
                    float f = (t - a.windup()) / (float) a.active();
                    Vec3 hand = pos.add(0.0D, 3.6D, 0.0D);
                    Vec3 p = hand.lerp(this.spot, f).add(0.0D, Math.sin(f * Math.PI) * 4.0D, 0.0D);
                    burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), p, 10, 0.4D, 0.0D);
                    burst(ParticleTypes.FLAME, p, 4, 0.3D, 0.01D);
                    if (t == a.windup() + a.active()) {
                        hitCircle(this.spot, 2.8F, 1.3F, 0.8D);
                        quake(this.spot, 2.8F);
                    }
                } else if (t == a.windup()) {
                    sound(SoundEvents.SNOWBALL_THROW, 1.5F, 0.3F);
                }
            }
            case QUAKE -> {
                if (t == 0) {
                    this.struck.clear();
                    warnCircle(pos, 2.5F, a.windup());
                } else if (t == a.windup()) {
                    quake(pos, 2.5F);
                }
                // three waves, ten ticks apart: jump each as it reaches you
                for (int w = 0; w < 3; w++) {
                    int start = a.windup() + w * 10;
                    if (t == start) {
                        warnRing(pos, 1.0F, 12.0F, 24);
                        sound(SoundEvents.GENERIC_EXPLODE, 0.7F, 0.5F);
                    }
                    if (t > start && t <= start + 24) {
                        float r = 1.0F + 11.0F * (t - start) / 24.0F;
                        for (LivingEntity e : victims(getBoundingBox().inflate(13.0D, 2.0D, 13.0D))) {
                            double d = Math.sqrt(e.distanceToSqr(pos.x, e.getY(), pos.z));
                            if (Math.abs(d - r) < 0.8D && (e.onGround() || e.getY() - pos.y < 0.5D) && this.struck.add(e.getId() * 3 + w)) {
                                hurtOne(e, 0.9F, 0.6D);
                            }
                        }
                        if (t % 2 == 0) {
                            for (int i = 0; i < 18; i++) {
                                double ang = i * Math.PI / 9.0D;
                                burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BASALT.defaultBlockState()),
                                        pos.add(Math.cos(ang) * r, 0.0D, Math.sin(ang) * r), 1, 0.1D, 0.0D);
                            }
                        }
                    }
                }
            }
            case FISSURES -> {
                if (t == 0) {
                    this.lines.clear();
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16.0D), this::canHit)) {
                        this.lines.add((float) (Math.atan2(sp.getZ() - getZ(), sp.getX() - getX()) * 180.0D / Math.PI) - 90.0F);
                    }
                    while (this.lines.size() < 5) {
                        this.lines.add(this.aimYaw + 72.0F * this.lines.size() + this.random.nextFloat() * 20.0F);
                    }
                    for (float yaw : this.lines) {
                        warnLine(pos, yaw, 15.0F, 2.2F, a.windup());
                    }
                    sound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.7F);
                } else if (t == a.windup()) {
                    quake(pos, 2.0F);
                    for (float yaw : this.lines) {
                        hitLine(pos, yaw, 15.0F, 2.2F, 1.4F, 0.8D);
                        double r = Math.toRadians(yaw);
                        Vec3 dir = new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
                        for (int i = 1; i <= 15; i += 2) {
                            burst(ParticleTypes.LAVA, pos.add(dir.scale(i)), 2, 0.4D, 0.0D);
                            burst(ParticleTypes.FLAME, pos.add(dir.scale(i)), 6, 0.4D, 0.06D);
                        }
                    }
                    for (LivingEntity e : victims(getBoundingBox().inflate(16.0D, 2.0D, 16.0D))) {
                        if (e.hurtTime > 0) {
                            e.setSecondsOnFire(4);
                        }
                    }
                }
            }
            case CHARGE -> {
                if (t == 0) {
                    this.struck.clear();
                    warnLine(pos, this.aimYaw, 18.0F, 3.0F, a.windup());
                    sound(SoundEvents.RAVAGER_ROAR, 1.2F, 0.9F);
                } else if (t >= a.windup() && t < a.windup() + a.active()) {
                    move(MoverType.SELF, forward().scale(1.1D));
                    for (LivingEntity e : victims(getBoundingBox().inflate(0.6D, 0.2D, 0.6D))) {
                        if (this.struck.add(e.getId())) {
                            hurtOne(e, 1.3F, 1.8D);
                        }
                    }
                    if (t % 2 == 0) {
                        sound(SoundEvents.RAVAGER_STEP, 1.2F, 0.7F);
                    }
                    burst(ParticleTypes.FLAME, position(), 3, 0.6D, 0.01D);
                }
            }
            default -> {
            }
        }
    }

    private final List<Vec3> rocks = new ArrayList<>();

    private void quake(Vec3 at, float r) {
        sound(SoundEvents.GENERIC_EXPLODE, 1.0F, 0.6F);
        burst(ParticleTypes.EXPLOSION, at, 3, r * 0.3D, 0.0D);
        burst(ParticleTypes.FLAME, at, 30, r * 0.5D, 0.08D);
        burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), at, 40, r * 0.5D, 0.2D);
    }

    @Override
    protected void onRage(int phase) {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(RAGE_SPEED) == null) {
            speed.addPermanentModifier(new AttributeModifier(RAGE_SPEED, "Rage", 0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @Override
    protected void clientTick() {
        if (this.random.nextInt(phase() >= 1 ? 2 : 6) == 0) {
            level().addParticle(ParticleTypes.FLAME, getX() + (this.random.nextDouble() - 0.5D) * 1.6D, getY() + 1.5D + this.random.nextDouble() * 2.0D,
                    getZ() + (this.random.nextDouble() - 0.5D) * 1.6D, 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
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
    public float getVoicePitch() {
        return 0.7F;
    }
}
