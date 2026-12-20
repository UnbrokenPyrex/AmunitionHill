package com.tacztycoon.vehicle;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** A tank shell or autocannon round: fast, drops a little, explodes on impact. Hits on vehicles do extra damage. */
public class ShellEntity extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<Boolean> BIG = SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.BOOLEAN);

    private float damage = 8.0F;
    private float power = 1.0F;
    private int vehicleId = -1;
    private int life;

    public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
        super(type, level);
    }

    public ShellEntity(Level level, VehicleEntity from, @Nullable LivingEntity owner, boolean big, float damage, float power) {
        super(ModEntities.SHELL.get(), level);
        setOwner(owner != null ? owner : from);
        this.vehicleId = from.getId();
        this.damage = damage;
        this.power = power;
        entityData.set(BIG, big);
    }

    public boolean big() {
        return entityData.get(BIG);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(BIG, false);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(VehicleEntity.item(big() ? "tank_shell" : "autocannon_rounds"));
    }

    @Override
    public void tick() {
        super.tick();
        if (++life > 200) {
            discard();
            return;
        }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !net.minecraftforge.event.ForgeEventFactory.onProjectileImpact(this, hit)) {
            onHit(hit);
            if (isRemoved()) {
                return;
            }
        }
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        setDeltaMovement(v.x * 0.995D, v.y * 0.995D - (big() ? 0.025D : 0.02D), v.z * 0.995D);
        ProjectileUtil.rotateTowardsMovement(this, 1.0F);
        if (level().isClientSide) {
            // a glowing tracer streak along this tick's path, and a thin smoke trail behind it
            int n = big() ? 6 : 3;
            for (int k = 0; k < n; k++) {
                double f = k / (double) n;
                level().addParticle(com.tacztycoon.registry.ModParticles.TRACER.get(), getX() - v.x * f, getY() - v.y * f, getZ() - v.z * f, 0, 0, 0);
            }
            // the smoke trail starts clear of the gun, so it does not hang in front of the gunner's sight
            if (life >= 4 && life % (big() ? 1 : 2) == 0) {
                level().addParticle(big() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, getX() - v.x * 0.5, getY() - v.y * 0.5, getZ() - v.z * 0.5, 0, 0, 0);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e.getId() == vehicleId || (e.getVehicle() != null && e.getVehicle().getId() == vehicleId)) {
            return false;
        }
        return super.canHitEntity(e) || e instanceof VehicleEntity;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity owner = getOwner();
        Entity target = hit.getEntity();
        float dmg = damage * (target instanceof VehicleEntity ? 2.5F : 1.0F);
        target.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity le ? le : null), dmg);
        explode();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        explode();
    }

    private void explode() {
        if (!level().isClientSide && !isRemoved()) {
            Level.ExplosionInteraction mode = TycoonConfig.COMMON.vehicleShellsBreakBlocks.get() && big()
                    ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
            level().explode(this, getX(), getY(), getZ(), power, false, mode);
            if (level() instanceof ServerLevel sl) {
                sl.playSound(null, getX(), getY(), getZ(), com.tacztycoon.registry.ModSounds.SHELL_EXPLODE.get(),
                        net.minecraft.sounds.SoundSource.HOSTILE, big() ? 6.0F : 2.5F, (big() ? 0.9F : 1.25F) + random.nextFloat() * 0.15F);
                if (big()) {
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 20, 0.8, 0.6, 0.8, 0.04);
                    sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
                }
            }
            discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        damage = tag.getFloat("Damage");
        power = tag.getFloat("Power");
        entityData.set(BIG, tag.getBoolean("Big"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Damage", damage);
        tag.putFloat("Power", power);
        tag.putBoolean("Big", big());
    }
}
