package com.tacztycoon.support;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.UUID;

/** A falling bomb from an airstrike, or an artillery shell coming in on a straight line. Goes off on impact. */
public class StrikeBomb extends Entity {
    public static final double RELEASE_SPEED = 1.1D;
    static final double GRAVITY = 0.06D;
    static final double DRAG = 0.985D;
    private static final EntityDataAccessor<Boolean> SHELL = SynchedEntityData.defineId(StrikeBomb.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private UUID owner;
    private boolean done;

    public StrikeBomb(EntityType<? extends StrikeBomb> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    void setup(Vec3 at, Vec3 velocity, boolean shell, @Nullable Entity owner) {
        moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        setDeltaMovement(velocity);
        entityData.set(SHELL, shell);
        this.owner = owner == null ? null : owner.getUUID();
        setNoGravity(true);
    }

    public boolean isShell() {
        return entityData.get(SHELL);
    }

    /** How far ahead of the release point a bomb dropped from `height` lands (the same physics as tick()). */
    static double forwardDrift(double height, double speed) {
        double y = 0.0D, x = 0.0D, vy = -0.15D, vx = speed;
        for (int i = 0; i < 400 && y > -height; i++) {
            x += vx;
            y += vy;
            vx *= DRAG;
            vy = vy * DRAG - GRAVITY;
        }
        return x;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SHELL, false);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        Vec3 from = position();
        Vec3 to = from.add(v);
        if (level().isClientSide) {
            setPos(to.x, to.y, to.z);
            if (!isShell()) {
                setDeltaMovement(v.scale(DRAG).add(0.0D, -GRAVITY, 0.0D));
            }
            if (isShell()) {
                level().addParticle(ParticleTypes.FLAME, from.x, from.y, from.z, 0, 0, 0);
                level().addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, 0, 0.02, 0);
            } else if (tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.SMOKE, from.x, from.y + 0.3, from.z, 0, 0, 0);
            }
            return;
        }
        if (done) {
            return;
        }
        HitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        if (hit.getType() != HitResult.Type.MISS) {
            setPos(hit.getLocation().x, hit.getLocation().y, hit.getLocation().z);
            detonate();
            return;
        }
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(v).inflate(0.3D),
                e -> !FireSupport.spared(e))) {
            setPos(e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ());
            detonate();
            return;
        }
        setPos(to.x, to.y, to.z);
        if (!isShell()) {
            setDeltaMovement(v.scale(DRAG).add(0.0D, -GRAVITY, 0.0D));
        }
        if (tickCount > 600 || getY() < level().getMinBuildHeight()) {
            discard();
        }
    }

    private void detonate() {
        done = true;
        ServerLevel level = (ServerLevel) level();
        Entity source = owner == null ? null : level.getEntity(owner);
        float power = isShell() ? 3.2F : 4.2F;
        Level.ExplosionInteraction mode = TycoonConfig.COMMON.supportBreaksBlocks.get()
                ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
        level.explode(this, damageSources().explosion(this, source instanceof LivingEntity le ? le : null), null,
                getX(), getY() + 0.2D, getZ(), power, false, mode);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5D, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0D, getZ(), 30, 1.6D, 1.2D, 1.6D, 0.04D);
        level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.5D, getZ(), 12, 1.0D, 0.5D, 1.0D, 0.0D);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 1.0D, getZ(), 8, 1.4D, 0.8D, 1.4D, 0.01D);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.AIRSTRIKE_BLAST.get(), SoundSource.HOSTILE, isShell() ? 6.0F : 9.0F,
                0.85F + level.random.nextFloat() * 0.25F);
        if (FireSupport.log()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon fire support: a {} went off at {}", isShell() ? "shell" : "bomb", FireSupport.fmt(position()));
        }
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 256.0D * 256.0D;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
