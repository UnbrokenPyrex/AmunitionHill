package com.dusklegion.echo;

import com.dusklegion.registry.DLEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * What lingers for a few seconds where something was killed: a dark, smouldering likeness of it that its killer can
 * bind into their legion. Holds the dead creature's whole state (server side) until it is bound or fades.
 */
public class EchoEntity extends Entity {
    private static final EntityDataAccessor<String> TYPE = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(EchoEntity.class,
            EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHANNEL = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> LOOK = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.STRING);

    /** The dead creature's state; server only. */
    @Nullable
    public CompoundTag snapshot;
    public float maxHealth;
    public boolean boss;

    public EchoEntity(EntityType<? extends EchoEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public EchoEntity(Level level) {
        this(DLEntities.ECHO.get(), level);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TYPE, "minecraft:zombie");
        entityData.define(POWER, 1.0F);
        entityData.define(OWNER, Optional.empty());
        entityData.define(LIFE, 180);
        entityData.define(CHANNEL, false);
        entityData.define(LOOK, new CompoundTag());
        entityData.define(NAME, "");
    }

    public void setup(String type, float power, UUID owner, int life, CompoundTag look, String name) {
        entityData.set(TYPE, type);
        entityData.set(POWER, power);
        entityData.set(OWNER, Optional.ofNullable(owner));
        entityData.set(LIFE, life);
        entityData.set(LOOK, look);
        entityData.set(NAME, name);
    }

    public String typeId() {
        return entityData.get(TYPE);
    }

    public float power() {
        return entityData.get(POWER);
    }

    @Nullable
    public UUID owner() {
        return entityData.get(OWNER).orElse(null);
    }

    public int life() {
        return entityData.get(LIFE);
    }

    public CompoundTag look() {
        return entityData.get(LOOK);
    }

    public String displayName() {
        return entityData.get(NAME);
    }

    public boolean channelling() {
        return entityData.get(CHANNEL);
    }

    public void setChannelling(boolean on) {
        entityData.set(CHANNEL, on);
    }

    /** 0..1: how far through its life it is (it thins out as it fades). */
    public float fade(float partialTick) {
        return Math.min(1.0F, (tickCount + partialTick) / Math.max(1.0F, life()));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.dusklegion.client.EchoEffects.tick(this));
            return;
        }
        // an echo being bound does not fade until the binding is done
        if (channelling()) {
            entityData.set(LIFE, Math.max(life(), tickCount + 20));
        } else if (tickCount >= life()) {
            Binding.fadeOut(this, false);
        }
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
    public boolean shouldBeSaved() {
        return false; // an echo only lasts seconds: it never outlives a chunk unload
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
