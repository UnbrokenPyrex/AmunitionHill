package com.dusklegion.boss;

import com.dusklegion.registry.DLEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Ilsyne of the Hollow Choir: she floats out of reach and sings the room into a killing field. Slow orbs drift down the
 * lines she shows (step aside, or shoot them down); three beams fan out from her; she vanishes and reappears where the
 * small circle shows; her hymn rains circles all over the floor (find a gap). In her second phase her Silence fills
 * everything but the ring right around her (close in to live), and she calls wraiths to her side.
 */
public class HollowChoir extends GateBoss {
    public static final int BOLTS = 1, BEAMS = 2, BLINK = 3, HYMN = 4, SILENCE = 5, WRAITHS = 6, CANON = 7, DIRGE = 8;
    private static final List<BossAttack> MOVES = List.of(
            new BossAttack(BOLTS, 16, 10, 14, 40, 0.0F, 18.0F, 0, 6),
            new BossAttack(BEAMS, 30, 6, 16, 90, 0.0F, 18.0F, 0, 5),
            new BossAttack(BLINK, 14, 2, 10, 100, 0.0F, 6.0F, 0, 4),
            new BossAttack(HYMN, 34, 4, 18, 160, 0.0F, 20.0F, 0, 4),
            new BossAttack(SILENCE, 40, 4, 24, 240, 0.0F, 20.0F, 1, 4),
            new BossAttack(WRAITHS, 24, 2, 12, 400, 0.0F, 20.0F, 1, 3),
            // two beams from her, back to back, sweeping slowly round the room: keep ahead of them
            new BossAttack(CANON, 20, 60, 16, 240, 0.0F, 18.0F, 0, 3),
            // a dirge sung over each of you: a circle follows you and bursts; stand clear of your own side when it does
            new BossAttack(DIRGE, 20, 50, 16, 300, 0.0F, 20.0F, 1, 3));

    private double homeY = Double.NaN;
    private Vec3 spot = Vec3.ZERO;
    private final List<Vec3> spots = new ArrayList<>();
    private final List<Float> yaws = new ArrayList<>();

    public HollowChoir(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 480.0D).add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D).add(Attributes.ARMOR, 4.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected List<BossAttack> moves() {
        return MOVES;
    }

    @Override
    public int color() {
        return Telegraph.VIOLET;
    }

    @Override
    protected float reach() {
        return 9.0F;
    }

    @Override
    protected float poiseMax() {
        return 30.0F;
    }

    @Override
    protected SoundEvent rageSound() {
        return SoundEvents.EVOKER_PREPARE_SUMMON;
    }

    /** She keeps her distance, floating a block or so above the floor. */
    @Override
    protected boolean drift(LivingEntity target, double dist) {
        Vec3 away = position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D);
        if (away.lengthSqr() < 1.0E-3D) {
            away = new Vec3(1.0D, 0.0D, 0.0D);
        }
        away = away.normalize();
        Vec3 side = new Vec3(-away.z, 0.0D, away.x).scale(this.tickCount % 160 < 80 ? 0.05D : -0.05D);
        double want = dist < 7.0D ? 0.12D : dist > 11.0D ? -0.12D : 0.0D;
        Vec3 v = away.scale(want).add(side);
        setDeltaMovement(getDeltaMovement().multiply(0.6D, 1.0D, 0.6D).add(v.x, 0.0D, v.z));
        return true;
    }

    @Override
    protected void customServerAiStep() {
        if (Double.isNaN(this.homeY)) {
            this.homeY = getY();
        }
        super.customServerAiStep();
        double want = this.homeY + 1.0D + Math.sin(this.tickCount * 0.08D) * 0.3D;
        setDeltaMovement(getDeltaMovement().x, (want - getY()) * 0.15D, getDeltaMovement().z);
    }

    @Override
    protected void perform(BossAttack a, int t, @Nullable LivingEntity target) {
        Vec3 pos = position();
        Vec3 floor = new Vec3(pos.x, Double.isNaN(this.homeY) ? pos.y : this.homeY, pos.z);
        switch (a.id()) {
            case CANON -> {
                if (t == 0) {
                    this.canonYaw = this.aimYaw;
                    warnLine(floor, this.canonYaw, 17.0F, 1.4F, a.windup());
                    warnLine(floor, this.canonYaw + 180.0F, 17.0F, 1.4F, a.windup());
                    sound(SoundEvents.BEACON_POWER_SELECT, 1.4F, 0.5F);
                } else if (t >= a.windup() && t < a.windup() + a.active()) {
                    float yaw = this.canonYaw + (t - a.windup()) * 3.0F;
                    if (t % 2 == 0) {
                        for (int k = 0; k < 2; k++) {
                            float y = yaw + k * 180.0F;
                            hitLine(floor, y, 17.0F, 1.4F, 0.45F, 0.3D);
                            double r = Math.toRadians(y);
                            Vec3 dir = new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
                            for (int i = 1; i <= 17; i += 2) {
                                burst(ParticleTypes.END_ROD, floor.add(dir.scale(i)).add(0.0D, 0.8D, 0.0D), 1, 0.1D, 0.0D);
                            }
                        }
                    }
                    if (t % 6 == 0) {
                        // where the beams are going next
                        warnLine(floor, yaw + 18.0F, 17.0F, 1.4F, 6);
                        warnLine(floor, yaw + 198.0F, 17.0F, 1.4F, 6);
                    }
                    if (t % 10 == 0) {
                        sound(SoundEvents.BEACON_AMBIENT, 1.6F, 1.6F);
                    }
                }
            }
            case DIRGE -> {
                if (t == 0) {
                    this.marked.clear();
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(20.0D), this::canHit)) {
                        this.marked.add(sp);
                    }
                    sound(SoundEvents.BELL_BLOCK, 2.0F, 0.5F);
                } else if (t > 0 && t < a.windup() + a.active()) {
                    for (ServerPlayer sp : this.marked) {
                        if (sp.isAlive() && t % 2 == 0) {
                            warnCircle(sp.position(), 2.8F, 2);
                        }
                        if (t % 5 == 0) {
                            burst(ParticleTypes.SCULK_SOUL, sp.position().add(0.0D, 2.4D, 0.0D), 1, 0.2D, 0.01D);
                        }
                    }
                    if (t % 20 == 0) {
                        sound(SoundEvents.BELL_BLOCK, 1.6F, 0.5F + t * 0.01F);
                    }
                }
                if (t == a.windup() + a.active() - 1) {
                    for (ServerPlayer sp : this.marked) {
                        if (sp.isAlive()) {
                            Vec3 at = sp.position();
                            hitCircle(at, 2.8F, 1.2F, 0.6D);
                            burst(ParticleTypes.SONIC_BOOM, at.add(0.0D, 1.0D, 0.0D), 1, 0.0D, 0.0D);
                            burst(ParticleTypes.SCULK_SOUL, at, 30, 1.4D, 0.05D);
                        }
                    }
                    sound(SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 1.2F);
                }
            }
            case BOLTS -> {
                if (t == 0) {
                    this.yaws.clear();
                    for (int i = -2; i <= 2; i++) {
                        float yaw = this.aimYaw + i * 14.0F;
                        this.yaws.add(yaw);
                        warnLine(floor, yaw, 16.0F, 1.0F, a.windup());
                    }
                    sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.6F);
                } else if (t >= a.windup() && t < a.windup() + 10 && (t - a.windup()) % 2 == 0) {
                    int k = (t - a.windup()) / 2;
                    if (k < this.yaws.size()) {
                        double r = Math.toRadians(this.yaws.get(k));
                        Vec3 dir = new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
                        ChoirOrb orb = new ChoirOrb(DLEntities.CHOIR_ORB.get(), level());
                        orb.setOwner(this);
                        orb.damage = damage(0.7F);
                        orb.setPos(getX() + dir.x, floor.y + 1.1D, getZ() + dir.z);
                        orb.setDeltaMovement(dir.scale(0.42D));
                        level().addFreshEntity(orb);
                        sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.4F + k * 0.1F);
                    }
                }
            }
            case BEAMS -> {
                if (t == 0) {
                    this.yaws.clear();
                    for (int i = -1; i <= 1; i++) {
                        float yaw = this.aimYaw + i * 32.0F;
                        this.yaws.add(yaw);
                        warnLine(floor, yaw, 20.0F, 2.0F, a.windup());
                    }
                    sound(SoundEvents.BEACON_POWER_SELECT, 1.4F, 0.6F);
                } else if (t == a.windup()) {
                    for (float yaw : this.yaws) {
                        hitLine(floor, yaw, 20.0F, 2.0F, 1.3F, 0.5D);
                        double r = Math.toRadians(yaw);
                        Vec3 dir = new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
                        for (int i = 1; i <= 20; i++) {
                            burst(ParticleTypes.END_ROD, floor.add(dir.scale(i)).add(0.0D, 1.0D, 0.0D), 2, 0.2D, 0.02D);
                        }
                    }
                    sound(SoundEvents.BEACON_DEACTIVATE, 1.6F, 1.4F);
                }
            }
            case BLINK -> {
                if (t == 0) {
                    this.spot = blinkSpot(target, floor);
                    warnCircle(this.spot, 1.6F, a.windup());
                    warnCircle(floor, 3.0F, a.windup());
                } else if (t == a.windup()) {
                    hitCircle(floor, 3.0F, 0.8F, 1.2D);
                    burst(ParticleTypes.REVERSE_PORTAL, pos.add(0.0D, 1.5D, 0.0D), 40, 0.6D, 0.1D);
                    teleportTo(this.spot.x, this.spot.y + 1.0D, this.spot.z);
                    this.homeY = this.spot.y;
                    sound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.6F);
                }
            }
            case HYMN -> {
                if (t == 0) {
                    this.spots.clear();
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(20.0D), this::canHit)) {
                        this.spots.add(new Vec3(sp.getX(), floor.y, sp.getZ()));
                    }
                    for (int i = 0; i < 9 + phase() * 4; i++) {
                        double ang = this.random.nextDouble() * Math.PI * 2.0D;
                        double d = 3.0D + this.random.nextDouble() * 9.0D;
                        this.spots.add(floor.add(Math.cos(ang) * d, 0.0D, Math.sin(ang) * d));
                    }
                    for (Vec3 s : this.spots) {
                        warnCircle(s, 2.2F, a.windup());
                    }
                    sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.5F, 0.8F);
                } else if (t == a.windup()) {
                    for (Vec3 s : this.spots) {
                        hitCircle(s, 2.2F, 1.1F, 0.4D);
                        burst(ParticleTypes.SOUL, s, 8, 0.8D, 0.05D);
                        burst(ParticleTypes.END_ROD, s, 6, 0.6D, 0.08D);
                    }
                    sound(SoundEvents.BELL_RESONATE, 2.0F, 0.6F);
                }
            }
            case SILENCE -> {
                if (t == 0) {
                    warnDonut(floor, 3.2F, 14.0F, a.windup());
                    sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.4F, 0.8F);
                } else if (t == a.windup()) {
                    hitBand(floor, 3.2F, 14.0F, false, 1.8F, 0.8D);
                    sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4F, 0.8F);
                    for (int i = 0; i < 40; i++) {
                        double ang = i * Math.PI / 20.0D;
                        for (double d = 4.0D; d < 14.0D; d += 3.0D) {
                            burst(ParticleTypes.SCULK_SOUL, floor.add(Math.cos(ang) * d, 0.3D, Math.sin(ang) * d), 1, 0.1D, 0.02D);
                        }
                    }
                }
            }
            case WRAITHS -> {
                if (t == a.windup() && level() instanceof ServerLevel sl && !shadow()) {
                    for (int i = 0; i < 2; i++) {
                        Vex v = EntityType.VEX.create(sl);
                        if (v != null) {
                            v.moveTo(getX() + (i == 0 ? 1.5D : -1.5D), getY() + 1.5D, getZ(), getYRot(), 0.0F);
                            v.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
                            v.setLimitedLife(20 * 25);
                            v.setTarget(target);
                            v.getPersistentData().putInt(com.dusklegion.gate.DungeonRun.TAG,
                                    getPersistentData().getInt(com.dusklegion.gate.DungeonRun.TAG));
                            sl.addFreshEntity(v);
                        }
                    }
                    sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.4F, 0.9F);
                }
            }
            default -> {
            }
        }
    }

    /** Somewhere open 6 to 10 blocks from her target (else stay put). */
    private float canonYaw;
    private final List<ServerPlayer> marked = new ArrayList<>();

    private Vec3 blinkSpot(@Nullable LivingEntity target, Vec3 floor) {
        Vec3 c = target == null ? floor : new Vec3(target.getX(), floor.y, target.getZ());
        for (int i = 0; i < 12; i++) {
            double ang = this.random.nextDouble() * Math.PI * 2.0D;
            double d = 6.0D + this.random.nextDouble() * 4.0D;
            Vec3 p = c.add(Math.cos(ang) * d, 0.0D, Math.sin(ang) * d);
            BlockPos b = BlockPos.containing(p);
            if (level().getBlockState(b).isAir() && level().getBlockState(b.above()).isAir() && level().getBlockState(b.above(2)).isAir()
                    && !level().getBlockState(b.below()).isAir()) {
                return new Vec3(b.getX() + 0.5D, b.getY(), b.getZ() + 0.5D);
            }
        }
        return floor;
    }

    @Override
    protected void clientTick() {
        if (this.random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.REVERSE_PORTAL, getX() + (this.random.nextDouble() - 0.5D) * 1.2D, getY() + this.random.nextDouble() * 0.6D,
                    getZ() + (this.random.nextDouble() - 0.5D) * 1.2D, 0.0D, -0.02D, 0.0D);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ALLAY_DEATH;
    }

    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return false;
    }
}
