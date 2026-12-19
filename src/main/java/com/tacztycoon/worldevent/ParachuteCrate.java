package com.tacztycoon.worldevent;

import com.tacztycoon.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.UUID;

/** A supply crate drifting down under a parachute, trailing red flare smoke. It becomes a Supply Crate block when it lands. */
public class ParachuteCrate extends Entity {
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.05F), 1.6F);
    private UUID eventId;
    private ResourceLocation loot;

    public ParachuteCrate(EntityType<? extends ParachuteCrate> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public void setCargo(UUID eventId, ResourceLocation loot) {
        this.eventId = eventId;
        this.loot = loot;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = new Vec3(0.0D, -0.2D, 0.0D); // straight down (the renderer sways it), so it lands where it was announced
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (level().isClientSide) {
            if (tickCount % 2 == 0) {
                level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, getX(), getY() + 0.2D, getZ(), 0.0D, 0.02D, 0.0D);
                level().addParticle(RED, getX(), getY() + 0.1D, getZ(), 0.0D, 0.0D, 0.0D);
            }
            return;
        }
        if (onGround() || tickCount > 20 * 90 || isInWater() || getY() < level().getMinBuildHeight() + 1) {
            land();
        }
    }

    private void land() {
        BlockPos p = blockPosition();
        for (int i = 0; i < 6 && !level().getBlockState(p).canBeReplaced(); i++) {
            p = p.above();
        }
        boolean live = eventId != null && WorldEventManager.active(level().getServer(), eventId);
        BlockState crate = ModBlocks.SUPPLY_CRATE.get().defaultBlockState().setValue(SupplyCrateBlock.SIGNAL, live);
        BlockState was = level().getBlockState(p);
        if (was.canBeReplaced() && level().setBlock(p, crate, 3)
                && level().getBlockEntity(p) instanceof SupplyCrateBlockEntity be) {
            if (loot != null) {
                be.setLootTable(loot, random.nextLong());
            }
            be.setUnder(was);
            if (live) {
                be.setEvent(eventId);
                WorldEventManager.landed(level().getServer(), eventId, p, was);
            }
        }
        level().playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.5F, 0.7F);
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3D, getZ(), 20, 0.8D, 0.2D, 0.8D, 0.02D);
        }
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 256.0D * 256.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
        loot = tag.contains("Loot") ? ResourceLocation.tryParse(tag.getString("Loot")) : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (eventId != null) {
            tag.putUUID("Event", eventId);
        }
        if (loot != null) {
            tag.putString("Loot", loot.toString());
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
