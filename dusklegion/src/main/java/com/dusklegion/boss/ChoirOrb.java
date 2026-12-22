package com.dusklegion.boss;

import com.dusklegion.gate.DungeonRun;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A slow orb of the Choir's song, drifting straight. It stings and slows what it touches; a hit (a shot) pops it. */
public class ChoirOrb extends Projectile {
    public float damage = 8.0F;
    private int life;

    public ChoirOrb(EntityType<? extends ChoirOrb> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !level().isClientSide) {
            onHit(hit);
        }
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY() + 0.2D, getZ(), 0.0D, 0.0D, 0.0D);
        } else if (++this.life > 80) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof GateBoss || e.getPersistentData().contains(DungeonRun.TAG) || !super.canHitEntity(e)) {
            return false;
        }
        return !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (hit.getEntity() instanceof LivingEntity e) {
            Entity owner = getOwner();
            e.hurt(damageSources().indirectMagic(this, owner instanceof LivingEntity le ? le : null), this.damage);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, false, false));
        }
        pop();
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (hit.getType() == HitResult.Type.BLOCK) {
            pop();
        }
    }

    private void pop() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.2D, getZ(), 10, 0.2D, 0.2D, 0.2D, 0.08D);
        }
        discard();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public float getPickRadius() {
        return 0.6F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() != getOwner()) {
            pop();
        }
        return true;
    }
}
