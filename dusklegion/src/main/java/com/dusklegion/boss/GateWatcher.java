package com.dusklegion.boss;

import com.dusklegion.shadow.Shadows;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A Watcher: one of the stone knights that line a gallery hall. It moves only while no one is looking at it, and then
 * fast; while anyone's eyes are on it, it is a statue (and a statue does not strike). Put your back to a wall, keep them in
 * front of you, and let the legion break them.
 */
public class GateWatcher extends Monster {
    private static final EntityDataAccessor<Boolean> SEEN = SynchedEntityData.defineId(GateWatcher.class, EntityDataSerializers.BOOLEAN);
    /** How wide a look holds a watcher still (the cosine of the half-angle). */
    private static final double GAZE = Math.cos(Math.toRadians(38.0D));

    private float frozenYaw;
    private int grind;

    public GateWatcher(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 12;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 36.0D).add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.38D).add(Attributes.ARMOR, 12.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SEEN, true);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true) {
            @Override
            public boolean canUse() {
                return !seen() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !seen() && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 6, false, false, null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, false, false, Shadows::isShadow));
    }

    /** True while someone's eyes are on it (client and server). */
    public boolean seen() {
        return this.entityData.get(SEEN);
    }

    /** Someone close enough, with a clear line to it, looking its way (not blinded, not in the dark of Nhaal's eclipse). */
    private boolean watched() {
        for (ServerPlayer sp : ((ServerLevel) level()).players()) {
            if (sp.isSpectator() || sp.distanceToSqr(this) > 40.0D * 40.0D || sp.hasEffect(MobEffects.BLINDNESS) || sp.hasEffect(MobEffects.DARKNESS)) {
                continue;
            }
            Vec3 to = new Vec3(getX() - sp.getX(), getY(0.6D) - sp.getEyeY(), getZ() - sp.getZ());
            double len = to.length();
            if (len < 1.0E-3D) {
                return true;
            }
            if (sp.getViewVector(1.0F).dot(to.scale(1.0D / len)) >= GAZE && sp.hasLineOfSight(this)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean seen = watched();
        if (seen != seen()) {
            this.entityData.set(SEEN, seen);
            this.frozenYaw = getYRot();
            if (!seen) {
                playSound(SoundEvents.GRINDSTONE_USE, 0.6F, 0.4F);
            }
        }
        if (seen) {
            getNavigation().stop();
            setDeltaMovement(0.0D, Math.min(0.0D, getDeltaMovement().y), 0.0D);
            setYRot(this.frozenYaw);
            this.yBodyRot = this.frozenYaw;
            this.yHeadRot = this.frozenYaw;
        } else if (getDeltaMovement().horizontalDistanceSqr() > 0.002D && ++this.grind % 8 == 0) {
            playSound(SoundEvents.STONE_STEP, 1.0F, 0.5F);
            ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    getX(), getY() + 0.1D, getZ(), 4, 0.3D, 0.05D, 0.3D, 0.0D);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return !seen() && super.doHurtTarget(target);
    }

    @Override
    public boolean isPushable() {
        return !seen();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STONE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.STONE_BREAK;
    }

    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), getX(), getY() + 1.2D, getZ(),
                    50, 0.4D, 0.8D, 0.4D, 0.1D);
        }
    }
}
