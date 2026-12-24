package com.dusklegion.gate;

import com.dusklegion.registry.DLParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * A gate: an oval of swirling dark in the gate's colour, standing on the ground. Walk into it to go through. The way-out
 * gate inside a dungeon is one too. It cannot be hurt, pushed or moved; it simply closes when its time is up.
 */
public class GateEntity extends Entity {
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> EXIT = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLEARED = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.INT);
    public int gateId;

    public GateEntity(EntityType<? extends GateEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TIER, 0);
        entityData.define(EXIT, false);
        entityData.define(CLEARED, false);
        entityData.define(KIND, -1);
    }

    /** Its kind of gate (null for one from before there were kinds). */
    @javax.annotation.Nullable
    public GateType kind() {
        int k = entityData.get(KIND);
        return k < 0 ? null : GateType.byIndex(k);
    }

    public void setKind(GateType t) {
        entityData.set(KIND, t.ordinal());
    }

    /** The colour of its swirl: its kind's, brightened, or its rank's. */
    public int swirlColor() {
        GateType k = kind();
        if (k == null) {
            return tier().color;
        }
        int a = tier().color, b = k.fog;
        int r = ((a >> 16 & 255) * 5 + (b >> 16 & 255) * 3) / 8, g = ((a >> 8 & 255) * 5 + (b >> 8 & 255) * 3) / 8, bl = ((a & 255) * 5 + (b & 255) * 3) / 8;
        return r << 16 | g << 8 | bl;
    }

    public GateTier tier() {
        return GateTier.byIndex(entityData.get(TIER));
    }

    public void setTier(GateTier t) {
        entityData.set(TIER, t.ordinal());
    }

    public boolean isExit() {
        return entityData.get(EXIT);
    }

    public void setExit(boolean exit) {
        entityData.set(EXIT, exit);
    }

    public boolean isCleared() {
        return entityData.get(CLEARED);
    }

    public void setCleared(boolean c) {
        entityData.set(CLEARED, c);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            ambience();
        } else if (level() instanceof ServerLevel sl) {
            Gates.tickGate(this, sl);
        }
    }

    /** Motes drawn into the gate along its rim, ash drifting off it, and a low hum close by. */
    private void ambience() {
        int c = swirlColor();
        Vector3f col = new Vector3f(((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F);
        double yaw = Math.toRadians(getYRot());
        double ax = Math.cos(yaw), az = Math.sin(yaw);
        for (int i = 0; i < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2.0D;
            double rx = Math.cos(a) * 1.35D, ry = Math.sin(a) * 2.05D;
            double x = getX() + ax * rx, y = getY() + 2.1D + ry, z = getZ() + az * rx;
            level().addParticle(new DustParticleOptions(col, 1.1F), x, y, z, -ax * rx * 0.02D, -ry * 0.02D, -az * rx * 0.02D);
        }
        if (random.nextInt(4) == 0) {
            level().addParticle(DLParticles.ASH.get(), getX() + (random.nextDouble() - 0.5D) * 2.0D, getY() + random.nextDouble() * 4.0D,
                    getZ() + (random.nextDouble() - 0.5D) * 2.0D, 0.0D, 0.02D, 0.0D);
        }
        if (tickCount % 90 == 0) {
            net.minecraft.world.entity.player.Player p = level().getNearestPlayer(this, 16.0D);
            if (p != null) {
                level().playLocalSound(getX(), getY() + 2.0D, getZ(), SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.25F,
                        0.55F + tier().ordinal() * 0.06F, false);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 320.0D * 320.0D;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().expandTowards(0.0D, 48.0D, 0.0D).inflate(1.0D);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        gateId = t.getInt("GateId");
        setTier(GateTier.byIndex(t.getInt("Tier")));
        setExit(t.getBoolean("Exit"));
        setCleared(t.getBoolean("Cleared"));
        GateType k = GateType.byId(t.getString("Kind"));
        if (k != null) {
            setKind(k);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("GateId", gateId);
        t.putInt("Tier", tier().ordinal());
        t.putBoolean("Exit", isExit());
        t.putBoolean("Cleared", isCleared());
        if (kind() != null) {
            t.putString("Kind", kind().id);
        }
    }
}
