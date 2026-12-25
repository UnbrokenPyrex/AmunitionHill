package com.tacztycoon.defence;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.machine.TycoonEnergyStorage;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class TeslaCoilBlockEntity extends BlockEntity {
    public static final double RANGE = 9.0D;
    public static final int COST = 600;
    public static final float DAMAGE = 7.0F;
    public static final int TARGETS = 3;
    private static int logged;

    private final TycoonEnergyStorage energy = new TycoonEnergyStorage(40000, 4000, 0, this::setChanged);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private int cooldown;

    public TeslaCoilBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TESLA_COIL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TeslaCoilBlockEntity be) {
        boolean ready = be.energy.getEnergyStored() >= COST && !level.hasNeighborSignal(pos);
        if (state.getValue(TeslaCoilBlock.LIT) != ready) {
            level.setBlock(pos, state.setValue(TeslaCoilBlock.LIT, ready), 3);
        }
        if (!ready || --be.cooldown > 0 || !(level instanceof ServerLevel sl)) {
            return;
        }
        be.cooldown = 20;
        Vec3 top = Vec3.atBottomCenterOf(pos).add(0.0D, 1.05D, 0.0D);
        List<LivingEntity> seen = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RANGE),
                e -> com.tacztycoon.compat.DuskShadows.hostile(e) && e.isAlive() && e.distanceToSqr(top) <= RANGE * RANGE)) {
            Vec3 to = e.position().add(0.0D, e.getBbHeight() * 0.6D, 0.0D);
            if (level.clip(new ClipContext(top, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS) {
                seen.add(e);
            }
        }
        if (seen.isEmpty()) {
            return;
        }
        seen.sort(Comparator.comparingDouble(e -> e.distanceToSqr(top)));
        be.energy.consume(COST);
        int n = Math.min(TARGETS, seen.size());
        for (int i = 0; i < n; i++) {
            LivingEntity e = seen.get(i);
            Vec3 to = e.position().add(0.0D, e.getBbHeight() * 0.6D, 0.0D);
            int steps = Math.max(4, (int) (top.distanceTo(to) * 3.0D));
            for (int k = 0; k <= steps; k++) {
                Vec3 p = top.lerp(to, k / (double) steps);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.06D, 0.06D, 0.06D, 0.0D);
            }
            e.hurt(level.damageSources().lightningBolt(), DAMAGE);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        }
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, top.x, top.y, top.z, 8, 0.2D, 0.2D, 0.2D, 0.1D);
        sl.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.35F, 1.8F);
        if (logged++ < 5) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: Tesla Coil at {} arcs into {} target(s)", pos.toShortString(), n);
        }
    }

    public TycoonEnergyStorage energy() {
        return energy;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setEnergy(tag.getInt("Energy"));
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyCap = LazyOptional.of(() -> energy);
    }
}
