package com.tacztycoon.defence;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.machine.TycoonEnergyStorage;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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

public class SpotlightBlockEntity extends BlockEntity {
    public static final double RANGE = 40.0D;
    /** Height of the lamp's pivot above the block's base, in blocks. */
    public static final double LAMP_Y = 11.0D / 16.0D;

    private final TycoonEnergyStorage energy = new TycoonEnergyStorage(20000, 2000, 0, this::setChanged);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    /** Synced: where the beam points (degrees), whether it holds a target, and how far the beam reaches. */
    private float yaw;
    private float pitch = 12.0F;
    private boolean locked;
    private float reach = 24.0F;
    private int targetId = -1;
    private int scan;
    private boolean dirty;

    // client-side smoothing
    public float renderYaw;
    public float prevRenderYaw;
    public float renderPitch = 12.0F;
    public float prevRenderPitch = 12.0F;
    public float renderReach = 24.0F;
    public float glow;
    public float prevGlow;

    public SpotlightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPOTLIGHT.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SpotlightBlockEntity be) {
        boolean dark = !level.isDay() || level.isThundering() || com.tacztycoon.wave.WaveManager.isHordeNight(level);
        int cost = TycoonConfig.COMMON.spotlightEnergyPerTick.get();
        boolean powered = cost <= 0 || be.energy.getEnergyStored() >= cost;
        boolean on = dark && powered && !level.hasNeighborSignal(pos);
        if (on && cost > 0) {
            be.energy.consume(cost);
        }
        if (state.getValue(SpotlightBlock.LIT) != on) {
            level.setBlock(pos, state.setValue(SpotlightBlock.LIT, on), 3);
            be.dirty = true;
        }
        if (!on) {
            be.locked = false;
            be.targetId = -1;
            be.flush();
            return;
        }
        if (++be.scan >= 10) {
            be.scan = 0;
            be.search(level, pos);
            be.flush();
        }
    }

    private void search(Level level, BlockPos pos) {
        Vec3 lamp = Vec3.atBottomCenterOf(pos).add(0, LAMP_Y, 0);
        LivingEntity best = null;
        double bestD = RANGE * RANGE;
        Entity old = targetId >= 0 ? level.getEntity(targetId) : null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RANGE),
                e -> e instanceof Enemy && !(e instanceof Player) && e.isAlive() && !e.isInvisible())) {
            double d = e.distanceToSqr(lamp);
            if (e == old) {
                d *= 0.5D; // keep following what it has rather than flicking between targets
            }
            if (d < bestD && sees(level, lamp, e)) {
                bestD = d;
                best = e;
            }
        }
        if (best == null) {
            locked = false;
            targetId = -1;
            // sweep: 70 degrees either side of where it last looked, low over the ground
            float t = (level.getGameTime() % 400L) / 400.0F;
            float want = Mth.wrapDegrees(yaw + 9.0F * Mth.sin(t * Mth.TWO_PI) + 4.5F);
            setAim(want, 14.0F, 28.0F);
            return;
        }
        Vec3 aim = best.position().add(0, best.getBbHeight() * 0.6D, 0).subtract(lamp);
        float y = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0F;
        float p = (float) (-Mth.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)) * Mth.RAD_TO_DEG);
        setAim(y, p, (float) Math.min(RANGE, aim.length() + 3.0D));
        locked = true;
        targetId = best.getId();
        best.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
        // anything else close to the beam lights up too
        Vec3 dir = aim.normalize();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(best.blockPosition()).inflate(5.0D),
                e -> e instanceof Enemy && !(e instanceof Player) && e.isAlive())) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5D, 0).subtract(lamp);
            double along = to.dot(dir);
            if (along > 0 && to.subtract(dir.scale(along)).lengthSqr() < 9.0D) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
            }
        }
    }

    private static boolean sees(Level level, Vec3 from, Entity e) {
        Vec3 to = e.position().add(0, e.getBbHeight() * 0.6D, 0);
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0D) {
            return true;
        }
        // start the ray at the edge of the spotlight's own block, or it hits the lamp itself
        Vec3 start = from.add(dir.normalize().scale(0.75D));
        return level.clip(new ClipContext(start, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, null)).getType() == HitResult.Type.MISS;
    }

    private void setAim(float y, float p, float r) {
        if (Math.abs(Mth.wrapDegrees(y - yaw)) > 0.5F || Math.abs(p - pitch) > 0.5F || Math.abs(r - reach) > 1.0F) {
            dirty = true;
        }
        yaw = Mth.wrapDegrees(y);
        pitch = Mth.clamp(p, -60.0F, 75.0F);
        reach = r;
    }

    private void flush() {
        if (dirty && level != null) {
            dirty = false;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SpotlightBlockEntity be) {
        be.prevRenderYaw = be.renderYaw;
        be.prevRenderPitch = be.renderPitch;
        be.prevGlow = be.glow;
        float turn = be.locked ? 0.35F : 0.08F;
        be.renderYaw += Mth.wrapDegrees(be.yaw - be.renderYaw) * turn;
        be.renderPitch += (be.pitch - be.renderPitch) * turn;
        be.renderReach += (be.reach - be.renderReach) * 0.2F;
        be.glow += ((state.getValue(SpotlightBlock.LIT) ? 1.0F : 0.0F) - be.glow) * 0.15F;
    }

    public boolean locked() {
        return locked;
    }

    public TycoonEnergyStorage energy() {
        return energy;
    }

    // ------------------------------------------------------------------------------------------------ data
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Pitch", pitch);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setEnergy(tag.getInt("Energy"));
        yaw = tag.getFloat("Yaw");
        pitch = tag.contains("Pitch") ? tag.getFloat("Pitch") : 12.0F;
        if (tag.contains("Locked")) {
            locked = tag.getBoolean("Locked");
            reach = tag.getFloat("Reach");
        }
        renderYaw = prevRenderYaw = renderYaw == 0 ? yaw : renderYaw;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Pitch", pitch);
        tag.putBoolean("Locked", locked);
        tag.putFloat("Reach", reach);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(RANGE);
    }
}
