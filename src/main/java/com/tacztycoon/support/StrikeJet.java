package com.tacztycoon.support;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.UUID;

/** The attack jet of an airstrike: flies a straight, level run over the marker and drops its bombs across it. */
public class StrikeJet extends Entity {
    public static final double SPEED = 3.4D;
    private Vec3 target = Vec3.ZERO;
    private int bombs;
    private int dropped;
    private double releaseFrom;
    private double spacing = 4.5D;
    @Nullable
    private UUID caller;
    private boolean soundStarted;

    public StrikeJet(EntityType<? extends StrikeJet> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
    }

    void setup(Vec3 start, Vec3 dir, Vec3 target, int bombs, @Nullable Entity caller) {
        moveTo(start.x, start.y, start.z, (float) (-Math.toDegrees(Math.atan2(dir.x, dir.z))), 0.0F);
        setDeltaMovement(dir.scale(SPEED));
        this.target = target;
        this.bombs = bombs;
        this.caller = caller == null ? null : caller.getUUID();
        // where a bomb lands ahead of where it is let go: simulate its fall from this height
        double drift = StrikeBomb.forwardDrift(start.y - target.y, StrikeBomb.RELEASE_SPEED);
        this.releaseFrom = -drift - spacing * (bombs - 1) / 2.0D;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        if (level().isClientSide) {
            if (!soundStarted) {
                soundStarted = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.support.SupportClient.jetSound(this));
            }
            Vec3 d = v.normalize();
            Vec3 side = new Vec3(-d.z, 0.0D, d.x);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 eng = position().add(d.scale(-5.0D)).add(side.scale(s * 1.12D)).add(0.0D, 2.6D, 0.0D);
                level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true, eng.x, eng.y, eng.z, -d.x * 0.1, 0.01, -d.z * 0.1);
                Vec3 tip = position().add(side.scale(s * 8.0D)).add(0.0D, 0.9D, 0.0D);
                level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, tip.x, tip.y, tip.z, 0, 0, 0);
            }
            return;
        }
        Vec3 dir = new Vec3(v.x, 0.0D, v.z).normalize();
        double along = (getX() - target.x) * dir.x + (getZ() - target.z) * dir.z;
        while (dropped < bombs && along >= releaseFrom + dropped * spacing) {
            StrikeBomb b = ModEntities.STRIKE_BOMB.get().create(level());
            if (b != null) {
                Entity owner = caller == null ? null : ((ServerLevel) level()).getEntity(caller);
                b.setup(position().add(0.0D, 0.3D, 0.0D), dir.scale(StrikeBomb.RELEASE_SPEED).add(0.0D, -0.15D, 0.0D), false, owner);
                level().addFreshEntity(b);
            }
            dropped++;
            if (dropped == 1 && FireSupport.log()) {
                TaczTycoon.LOGGER.info("TaCZ Tycoon fire support: the jet released its first bomb at {}", FireSupport.fmt(position()));
            }
        }
        // gone once past the target, or about to fly into chunks that do not tick (it would hang there)
        if (along > 130.0D || tickCount > 160
                || (dropped >= bombs && !FireSupport.ticking((ServerLevel) level(), position().add(v.scale(2.0D))))) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 400.0D * 400.0D;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard(); // a strike does not survive a reload
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
