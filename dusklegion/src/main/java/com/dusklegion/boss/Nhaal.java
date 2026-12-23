package com.dusklegion.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Nhaal, Who Waits Below: the Black gate's master and the last of them. A crowned sovereign of the dark with a blade as
 * long as a man, three phases deep. He sweeps, drives a line of black spikes up through the floor, and closes his hand on
 * the ground where you stand. At two thirds he steps through shadow behind you, raises knights of his own, and brings
 * down stars. At one third the light goes out: only the ground close about him is safe, and rings of night race out from
 * him to be jumped.
 */
public class Nhaal extends GateBoss {
    public static final int SWEEP = 1, IMPALE = 2, GRASP = 3, BLINK = 4, LEGION = 5, STARFALL = 6, ECLIPSE = 7, NOVA = 8, DECREE = 9, THORNS = 10;
    private static final List<BossAttack> MOVES = List.of(
            new BossAttack(SWEEP, 18, 4, 16, 50, 0.0F, 6.0F, 0, 6),
            new BossAttack(IMPALE, 20, 20, 14, 110, 4.0F, 20.0F, 0, 5),
            new BossAttack(GRASP, 26, 6, 16, 140, 6.0F, 24.0F, 0, 4),
            new BossAttack(BLINK, 10, 14, 14, 130, 3.0F, 24.0F, 1, 4),
            new BossAttack(LEGION, 30, 10, 16, 400, 0.0F, 30.0F, 1, 2),
            new BossAttack(STARFALL, 20, 40, 16, 220, 0.0F, 30.0F, 1, 3),
            new BossAttack(ECLIPSE, 50, 6, 20, 300, 0.0F, 30.0F, 2, 3),
            new BossAttack(NOVA, 20, 40, 16, 200, 0.0F, 14.0F, 2, 3),
            // the sovereign's decree: everything is dragged toward him for a breath and a half, then the dark bursts from him
            new BossAttack(DECREE, 30, 6, 20, 280, 0.0F, 16.0F, 1, 3),
            // a crown of thorns: the floor round him in squares, black spikes up through half of them, then the other half
            new BossAttack(THORNS, 16, 40, 16, 260, 0.0F, 30.0F, 2, 3));
    private static final UUID RAGE_SPEED = UUID.fromString("0a9b8c7d-6e5f-4a3b-9c2d-1e0f2a3b4c5d");
    private static final float[] PHASES = {0.66F, 0.33F};
    private static final int KNIGHT_LIFE = 20 * 30;

    private Vec3 spot = Vec3.ZERO;
    private final List<Vec3> stars = new ArrayList<>();
    private final Set<Integer> struck = new HashSet<>();
    /** His raised knights, and when each goes back to the dark. */
    private final List<UUID> knights = new ArrayList<>();
    private int knightsUntil;

    public Nhaal(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 400;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 720.0D).add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D).add(Attributes.ARMOR, 12.0D).add(Attributes.ARMOR_TOUGHNESS, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D).add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected List<BossAttack> moves() {
        return MOVES;
    }

    @Override
    protected float[] phases() {
        return PHASES;
    }

    @Override
    public int color() {
        return Telegraph.VIOLET;
    }

    @Override
    protected float reach() {
        return 4.2F;
    }

    @Override
    protected float poiseMax() {
        return 80.0F;
    }

    @Override
    protected void perform(BossAttack a, int t, @Nullable LivingEntity target) {
        Vec3 pos = position();
        switch (a.id()) {
            case DECREE -> {
                if (t == 0) {
                    warnCircle(pos, 6.0F, a.windup());
                    sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.6F, 0.5F);
                } else if (t < a.windup()) {
                    // the pull: run against it to get out of the circle in time
                    for (LivingEntity e : victims(getBoundingBox().inflate(14.0D, 3.0D, 14.0D))) {
                        Vec3 in = pos.subtract(e.position());
                        double d = Math.max(0.5D, in.horizontalDistance());
                        if (d < 14.0D) {
                            double f = 0.07D * (1.0D - d / 16.0D);
                            e.setDeltaMovement(e.getDeltaMovement().add(in.x / d * f, 0.0D, in.z / d * f));
                            e.hurtMarked = true;
                        }
                    }
                    if (t % 3 == 0) {
                        for (int i = 0; i < 12; i++) {
                            double ang = i * Math.PI / 6.0D + t * 0.1D, r = 13.0D - t * 0.35D;
                            burst(ParticleTypes.SQUID_INK, pos.add(Math.cos(ang) * r, 0.3D, Math.sin(ang) * r), 1, 0.1D, 0.0D);
                        }
                    }
                } else if (t == a.windup()) {
                    hitCircle(pos, 6.0F, 1.8F, 1.8D);
                    burst(ParticleTypes.SCULK_SOUL, pos.add(0.0D, 1.0D, 0.0D), 60, 3.0D, 0.1D);
                    burst(ParticleTypes.EXPLOSION, pos, 4, 2.0D, 0.0D);
                    sound(SoundEvents.WARDEN_SONIC_BOOM, 1.6F, 0.6F);
                }
            }
            case THORNS -> {
                if (t == 0) {
                    this.thornCentre = pos;
                    thornsWarn(0, a.windup());
                    sound(SoundEvents.WARDEN_DIG, 1.6F, 0.6F);
                }
                for (int w = 0; w < 3; w++) {
                    int at = a.windup() + w * 16;
                    if (t == at) {
                        thornsHit(w % 2);
                        if (w < 2) {
                            thornsWarn((w + 1) % 2, 16);
                        }
                    }
                }
            }
            case SWEEP -> {
                track(target, t, 8);
                if (t == 8) {
                    warnCone(pos, this.aimYaw, 6.5F, 75.0F, a.windup() - 8);
                    sound(SoundEvents.WITHER_SKELETON_AMBIENT, 1.4F, 0.4F);
                } else if (t == a.windup()) {
                    hitCone(pos, this.aimYaw, 6.5F, 75.0F, 1.0F, 1.0D);
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.4F);
                    Vec3 f = forward();
                    burst(ParticleTypes.SWEEP_ATTACK, pos.add(f.scale(3.0D)).add(0.0D, 1.5D, 0.0D), 4, 1.5D, 0.0D);
                    burst(ParticleTypes.REVERSE_PORTAL, pos.add(f.scale(3.0D)).add(0.0D, 1.2D, 0.0D), 30, 2.0D, 0.05D);
                }
            }
            case IMPALE -> {
                track(target, t, 10);
                if (t == 10) {
                    this.struck.clear();
                    warnLine(pos, this.aimYaw, 22.0F, 2.2F, a.windup() - 10 + 10);
                    sound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.2F, 0.6F);
                } else if (t >= a.windup() && t < a.windup() + a.active()) {
                    // the spikes come up one after another, from his blade outward
                    double front = (t - a.windup() + 1) * 1.1D;
                    Vec3 f = forward();
                    Vec3 p = pos.add(f.scale(front));
                    burst(ParticleTypes.SQUID_INK, p.add(0.0D, 0.8D, 0.0D), 10, 0.3D, 0.15D);
                    burst(ParticleTypes.REVERSE_PORTAL, p.add(0.0D, 0.5D, 0.0D), 12, 0.4D, 0.2D);
                    if (t % 2 == 0) {
                        sound(SoundEvents.POINTED_DRIPSTONE_LAND, 1.0F, 0.5F);
                    }
                    for (LivingEntity e : victims(new AABB(p, p).inflate(1.4D, 2.0D, 1.4D))) {
                        if (e.distanceToSqr(p.x, e.getY(), p.z) < 1.4D * 1.4D && this.struck.add(e.getId())) {
                            hurtOne(e, 1.1F, 0.2D);
                            e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 1.0D, 0.0D));
                            e.hurtMarked = true;
                        }
                    }
                }
            }
            case GRASP -> {
                if (t <= 10 && target != null) {
                    this.spot = target.position();
                    faceTo(this.spot);
                }
                if (t == 10) {
                    warnCircle(this.spot, 3.0F, a.windup() - 10);
                    sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.0F, 0.8F);
                } else if (t == a.windup()) {
                    this.struck.clear();
                    for (LivingEntity e : victims(new AABB(this.spot, this.spot).inflate(3.0D, 2.0D, 3.0D))) {
                        if (e.distanceToSqr(this.spot.x, e.getY(), this.spot.z) <= 9.0D && this.struck.add(e.getId())) {
                            hurtOne(e, 0.8F, 0.0D);
                            // dragged toward him, and held a moment
                            Vec3 pull = pos.subtract(e.position()).normalize().scale(1.6D);
                            e.setDeltaMovement(pull.x, 0.4D, pull.z);
                            e.hurtMarked = true;
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                        }
                    }
                    burst(ParticleTypes.SCULK_SOUL, this.spot.add(0.0D, 0.5D, 0.0D), 30, 1.5D, 0.05D);
                    sound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.4F, 0.6F);
                }
            }
            case BLINK -> {
                if (t == 0) {
                    burst(ParticleTypes.LARGE_SMOKE, pos.add(0.0D, 2.0D, 0.0D), 30, 0.8D, 0.05D);
                    sound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.4F);
                } else if (t == a.windup()) {
                    Vec3 behind = behind(target);
                    if (behind != null) {
                        teleportTo(behind.x, behind.y, behind.z);
                        burst(ParticleTypes.REVERSE_PORTAL, behind.add(0.0D, 2.0D, 0.0D), 40, 0.8D, 0.1D);
                        sound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.5F);
                    }
                    if (target != null) {
                        faceTo(target.position());
                    }
                    warnCone(position(), this.aimYaw, 5.5F, 70.0F, 12);
                } else if (t == a.windup() + 12) {
                    hitCone(position(), this.aimYaw, 5.5F, 70.0F, 1.1F, 1.0D);
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
                    burst(ParticleTypes.SWEEP_ATTACK, position().add(forward().scale(2.5D)).add(0.0D, 1.5D, 0.0D), 3, 1.2D, 0.0D);
                }
            }
            case LEGION -> {
                if (t == 0) {
                    sound(SoundEvents.WITHER_SPAWN, 0.8F, 1.4F);
                    warnCircle(pos, 3.5F, a.windup());
                } else if (t == a.windup() && level() instanceof ServerLevel sl && !shadow()) {
                    raiseKnights(sl, target);
                }
            }
            case STARFALL -> {
                if (t == 0) {
                    this.stars.clear();
                    this.struck.clear();
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(24.0D), this::canHit)) {
                        this.stars.add(sp.position());
                    }
                    if (target != null && !(target instanceof ServerPlayer)) {
                        this.stars.add(target.position());
                    }
                    int n = 10 + phase() * 4;
                    for (int i = 0; i < n; i++) {
                        double ang = this.random.nextDouble() * Math.PI * 2.0D, d = 2.5D + this.random.nextDouble() * 13.0D;
                        this.stars.add(new Vec3(pos.x + Math.cos(ang) * d, pos.y, pos.z + Math.sin(ang) * d));
                    }
                    sound(SoundEvents.BEACON_ACTIVATE, 1.4F, 0.5F);
                }
                // three volleys, ten ticks apart, each marked twenty ticks before it lands
                for (int g = 0; g < 3; g++) {
                    if (t == g * 10) {
                        for (int i = g; i < this.stars.size(); i += 3) {
                            warnCircle(this.stars.get(i), 2.4F, 20);
                        }
                    } else if (t == g * 10 + 20) {
                        for (int i = g; i < this.stars.size(); i += 3) {
                            Vec3 s = this.stars.get(i);
                            for (LivingEntity e : victims(new AABB(s, s).inflate(2.4D, 2.0D, 2.4D))) {
                                if (e.distanceToSqr(s.x, e.getY(), s.z) <= 2.4D * 2.4D && this.struck.add(e.getId() * 3 + g)) {
                                    hurtOne(e, 0.8F, 0.6D);
                                }
                            }
                            burst(ParticleTypes.END_ROD, s.add(0.0D, 4.0D, 0.0D), 12, 0.3D, 0.3D);
                            burst(ParticleTypes.EXPLOSION, s.add(0.0D, 0.3D, 0.0D), 1, 0.2D, 0.0D);
                        }
                        sound(SoundEvents.GENERIC_EXPLODE, 0.8F, 1.2F);
                    }
                }
            }
            case ECLIPSE -> {
                if (t == 0) {
                    warnDonut(pos, 4.0F, 24.0F, a.windup());
                    sound(SoundEvents.WARDEN_EMERGE, 1.6F, 0.6F);
                    for (ServerPlayer sp : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(32.0D), this::canHit)) {
                        sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, a.windup() + 40, 0));
                    }
                } else if (t > 0 && t < a.windup() && t % 4 == 0) {
                    burst(ParticleTypes.SQUID_INK, pos.add(0.0D, 4.5D, 0.0D), 8, 0.4D, 0.05D);
                } else if (t == a.windup()) {
                    hitBand(pos, 4.0F, 24.0F, false, 1.6F, 0.8D);
                    sound(SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 0.5F);
                    for (int i = 0; i < 24; i++) {
                        double ang = i * Math.PI / 12.0D;
                        burst(ParticleTypes.SONIC_BOOM, pos.add(Math.cos(ang) * 10.0D, 1.0D, Math.sin(ang) * 10.0D), 1, 0.0D, 0.0D);
                    }
                }
            }
            case NOVA -> {
                if (t == 0) {
                    this.struck.clear();
                    warnCircle(pos, 2.5F, a.windup());
                }
                // three rings of night, twelve ticks apart: jump each as it reaches you
                for (int w = 0; w < 3; w++) {
                    int start = a.windup() + w * 12;
                    if (t == start) {
                        warnRing(pos, 1.0F, 16.0F, 26);
                        sound(SoundEvents.WARDEN_HEARTBEAT, 2.0F, 0.6F);
                    }
                    if (t > start && t <= start + 26) {
                        float r = 1.0F + 15.0F * (t - start) / 26.0F;
                        for (LivingEntity e : victims(getBoundingBox().inflate(17.0D, 2.0D, 17.0D))) {
                            double d = Math.sqrt(e.distanceToSqr(pos.x, e.getY(), pos.z));
                            if (Math.abs(d - r) < 0.8D && (e.onGround() || e.getY() - pos.y < 0.5D) && this.struck.add(e.getId() * 3 + w)) {
                                hurtOne(e, 0.9F, 0.6D);
                            }
                        }
                        if (t % 2 == 0) {
                            for (int i = 0; i < 20; i++) {
                                double ang = i * Math.PI / 10.0D;
                                burst(ParticleTypes.REVERSE_PORTAL, pos.add(Math.cos(ang) * r, 0.2D, Math.sin(ang) * r), 1, 0.05D, 0.0D);
                            }
                        }
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Somewhere open just behind his target (else null: he steps out where he went in). */
    @Nullable
    private Vec3 thornCentre = Vec3.ZERO;

    /** The thorn squares (3 by 3 blocks, out to 12 from him) of one parity, shown for so many ticks. */
    private void thornsWarn(int parity, int ticks) {
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                if (Math.floorMod(i + j, 2) == parity && i * i + j * j <= 18) {
                    Vec3 c = this.thornCentre.add(i * 3.0D, 0.0D, j * 3.0D - 1.5D);
                    warnLine(c, 0.0F, 3.0F, 3.0F, ticks);
                }
            }
        }
    }

    private void thornsHit(int parity) {
        Vec3 c0 = this.thornCentre;
        for (LivingEntity e : victims(new AABB(c0, c0).inflate(14.0D, 3.0D, 14.0D))) {
            int i = (int) Math.floor((e.getX() - c0.x + 1.5D) / 3.0D), j = (int) Math.floor((e.getZ() - c0.z + 1.5D) / 3.0D);
            if (Math.floorMod(i + j, 2) == parity && i * i + j * j <= 18) {
                hurtOne(e, 1.3F, 0.0D);
                e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.7D, 0.0D));
                e.hurtMarked = true;
            }
        }
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                if (Math.floorMod(i + j, 2) == parity && i * i + j * j <= 18) {
                    burst(ParticleTypes.SCULK_SOUL, c0.add(i * 3.0D, 0.2D, j * 3.0D), 3, 0.9D, 0.08D);
                }
            }
        }
        sound(SoundEvents.POINTED_DRIPSTONE_LAND, 1.6F, 0.5F);
        sound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.2F, 0.7F);
    }

    private Vec3 behind(@Nullable LivingEntity target) {
        if (target == null) {
            return null;
        }
        Vec3 look = target.getLookAngle().multiply(1.0D, 0.0D, 1.0D);
        if (look.lengthSqr() < 1.0E-4D) {
            look = new Vec3(0.0D, 0.0D, 1.0D);
        }
        for (double d : new double[]{3.0D, 2.0D, 4.0D}) {
            Vec3 p = target.position().subtract(look.normalize().scale(d));
            BlockPos b = BlockPos.containing(p);
            if (level().getBlockState(b).isAir() && level().getBlockState(b.above()).isAir() && level().getBlockState(b.above(2)).isAir()
                    && level().getBlockState(b.above(3)).isAir() && !level().getBlockState(b.below()).isAir()) {
                return new Vec3(b.getX() + 0.5D, b.getY(), b.getZ() + 0.5D);
            }
        }
        return null;
    }

    private void raiseKnights(ServerLevel sl, @Nullable LivingEntity target) {
        dismissKnights(sl);
        for (int i = 0; i < 3; i++) {
            WitherSkeleton k = EntityType.WITHER_SKELETON.create(sl);
            if (k == null) {
                continue;
            }
            double ang = getYRot() * Math.PI / 180.0D + (i - 1) * 0.9D;
            k.moveTo(getX() - Math.sin(ang) * 3.0D, getY(), getZ() + Math.cos(ang) * 3.0D, getYRot(), 0.0F);
            k.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            k.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            k.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            k.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            k.setDropChance(EquipmentSlot.HEAD, 0.0F);
            k.setTarget(target);
            k.getPersistentData().putInt(com.dusklegion.gate.DungeonRun.TAG, getPersistentData().getInt(com.dusklegion.gate.DungeonRun.TAG));
            k.getPersistentData().putBoolean("dusklegion_raised_knight", true);
            sl.addFreshEntity(k);
            burst(ParticleTypes.SCULK_SOUL, k.position().add(0.0D, 1.0D, 0.0D), 20, 0.5D, 0.05D);
            this.knights.add(k.getUUID());
        }
        this.knightsUntil = this.tickCount + KNIGHT_LIFE;
        sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.6F, 0.5F);
    }

    private void dismissKnights(ServerLevel sl) {
        for (UUID id : this.knights) {
            Entity e = sl.getEntity(id);
            if (e != null && e.isAlive()) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1.0D, e.getZ(), 12, 0.3D, 0.6D, 0.3D, 0.02D);
                e.discard();
            }
        }
        this.knights.clear();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !this.knights.isEmpty() && (this.tickCount >= this.knightsUntil || !isAlive())
                && level() instanceof ServerLevel sl) {
            dismissKnights(sl);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            dismissKnights(sl);
        }
        super.remove(reason);
    }

    @Override
    protected void onRage(int phase) {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(RAGE_SPEED);
            speed.addPermanentModifier(new AttributeModifier(RAGE_SPEED, "The dark deepens", 0.1D * phase, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @Override
    protected void clientTick() {
        if (this.random.nextInt(3) == 0) {
            // the dark coming off him, more as he weakens
            for (int i = 0; i <= phase(); i++) {
                level().addParticle(ParticleTypes.SQUID_INK, getX() + (this.random.nextDouble() - 0.5D) * 1.6D, getY() + this.random.nextDouble() * 4.0D,
                        getZ() + (this.random.nextDouble() - 0.5D) * 1.6D, 0.0D, 0.01D, 0.0D);
            }
        }
        if (phase() >= 2 && this.random.nextInt(2) == 0) {
            level().addParticle(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 4.3D, getZ(), 0.0D, 0.05D, 0.0D);
        }
    }

    @Override
    protected SoundEvent rageSound() {
        return SoundEvents.WITHER_AMBIENT;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WARDEN_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.6F;
    }
}
