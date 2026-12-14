package com.tacztycoon.world;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.vehicle.VehicleType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * A burnt-out vehicle (technical, utility truck, APC, battle tank or helicopter): solid cover you can stand behind, and once
 * per wreck you can strip it for parts (use it). Found in ruins, roadblocks and crash sites; crash sites burn for a while.
 */
public class WreckEntity extends Entity {
    public static final String[] VARIANTS = {"technical", "utility_truck", "apc", "battle_tank", "evac_helicopter"};
    private static final EntityDataAccessor<String> VARIANT = SynchedEntityData.defineId(WreckEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SCAVENGED = SynchedEntityData.defineId(WreckEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> ROLL = SynchedEntityData.defineId(WreckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TURRET = SynchedEntityData.defineId(WreckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> BURNING = SynchedEntityData.defineId(WreckEntity.class, EntityDataSerializers.INT);

    public WreckEntity(EntityType<? extends WreckEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(VARIANT, "technical");
        entityData.define(SCAVENGED, false);
        entityData.define(ROLL, 0.0F);
        entityData.define(TURRET, 0.0F);
        entityData.define(BURNING, 0);
    }

    public String variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(String v) {
        entityData.set(VARIANT, v);
        refreshDimensions();
    }

    public float roll() {
        return entityData.get(ROLL);
    }

    public void setRoll(float r) {
        entityData.set(ROLL, r);
    }

    public float turretYaw() {
        return entityData.get(TURRET);
    }

    public void setTurretYaw(float t) {
        entityData.set(TURRET, t);
    }

    public boolean scavenged() {
        return entityData.get(SCAVENGED);
    }

    public boolean burning() {
        return entityData.get(BURNING) > 0;
    }

    /** Smoke and flames for a while (crash sites). */
    public void setBurning(int ticks) {
        entityData.set(BURNING, Math.max(0, ticks));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (VARIANT.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        String v = variant();
        if ("evac_helicopter".equals(v)) {
            return EntityDimensions.fixed(3.6F, 2.2F);
        }
        for (VehicleType t : VehicleType.values()) {
            if (t.id.equals(v)) {
                return EntityDimensions.fixed(t.width, t.height * 0.85F);
            }
        }
        return super.getDimensions(pose);
    }

    @Override
    public void tick() {
        super.tick();
        if (!onGround() || tickCount < 40) {
            Vec3 v = getDeltaMovement().add(0, -0.08D, 0).scale(0.9D);
            setDeltaMovement(new Vec3(0, Math.max(-1.0D, v.y), 0));
            move(MoverType.SELF, getDeltaMovement());
        }
        int burn = entityData.get(BURNING);
        if (burn > 0 && !level().isClientSide && tickCount % 20 == 0) {
            entityData.set(BURNING, Math.max(0, burn - 20));
        }
        if (level().isClientSide && burn > 0) {
            if (random.nextInt(2) == 0) {
                level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, getX() + random.nextGaussian() * 0.6D,
                        getY() + getBbHeight() * 0.8D, getZ() + random.nextGaussian() * 0.6D, 0.0D, 0.07D, 0.0D);
            }
            if (random.nextInt(3) == 0) {
                level().addParticle(ParticleTypes.FLAME, getX() + random.nextGaussian() * getBbWidth() * 0.3D, getY() + getBbHeight() * 0.5D,
                        getZ() + random.nextGaussian() * getBbWidth() * 0.3D, 0.0D, 0.03D, 0.0D);
            }
        } else if (level().isClientSide && !scavenged() && random.nextInt(200) == 0) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() * 0.7D, getZ(), 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (scavenged()) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.wreck.empty").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (burning()) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.wreck.burning").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        entityData.set(SCAVENGED, true);
        ServerLevel sl = (ServerLevel) level();
        LootTable table = sl.getServer().getLootData().getLootTable(TaczTycoon.id("gameplay/wreck/" + variant()));
        LootParams params = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, position())
                .withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.GIFT);
        int n = 0;
        for (ItemStack stack : table.getRandomItems(params)) {
            n++;
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6F, 0.7F);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() * 0.6D, getZ(), 20, getBbWidth() * 0.3D, 0.3D,
                getBbWidth() * 0.3D, 0.02D);
        player.displayClientMessage(Component.translatable("message.tacztycoon.wreck.scavenged", n).withStyle(ChatFormatting.GOLD), true);
        TaczTycoon.LOGGER.info("TaCZ Tycoon: {} stripped a {} wreck ({} items)", player.getName().getString(), variant(), n);
        if (player instanceof ServerPlayer sp) {
            CompoundTag data = sp.getPersistentData();
            int count = data.getInt("TycoonWrecks") + 1;
            data.putInt("TycoonWrecks", count);
            TycoonTrigger.fire(sp, "scavenge", count);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof Player p && p.isCreative() && p.isShiftKeyDown()) {
            discard();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160.0D * 160.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Variant")) {
            setVariant(tag.getString("Variant"));
        }
        entityData.set(SCAVENGED, tag.getBoolean("Scavenged"));
        entityData.set(ROLL, tag.getFloat("Roll"));
        entityData.set(TURRET, tag.getFloat("Turret"));
        entityData.set(BURNING, tag.getInt("Burning"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Variant", variant());
        tag.putBoolean("Scavenged", scavenged());
        tag.putFloat("Roll", roll());
        tag.putFloat("Turret", turretYaw());
        tag.putInt("Burning", entityData.get(BURNING));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    public static ResourceLocation lootTable(String variant) {
        return TaczTycoon.id("gameplay/wreck/" + variant);
    }

    /** A wreck pointing a random way, a little tilted. */
    public static WreckEntity place(ServerLevel level, EntityType<WreckEntity> type, String variant, double x, double y, double z) {
        WreckEntity w = type.create(level);
        if (w == null) {
            return null;
        }
        w.setVariant(variant);
        w.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
        w.setRoll(Mth.randomBetween(level.random, -8.0F, 8.0F));
        w.setTurretYaw(level.random.nextFloat() * 120.0F - 60.0F);
        level.addFreshEntity(w);
        return w;
    }
}
