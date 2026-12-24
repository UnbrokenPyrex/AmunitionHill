package com.tacztycoon.finale;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.enemy.TycoonEnemy;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;

/**
 * The evac helicopter: flies in to the landing zone, lands on the beacon, waits for the survivors (use it, or stand by its
 * doors), climbs away with them and hands them to {@link FinaleManager#evacuate}. Scripted, not flown; cannot be hurt.
 */
public class EvacHelicopter extends Entity {
    public static final int INBOUND = 0;
    public static final int LANDING = 1;
    public static final int WAITING = 2;
    public static final int TAKEOFF = 3;
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(EvacHelicopter.class, EntityDataSerializers.INT);
    private static final int MAX_SEATS = 8;

    private BlockPos lz = BlockPos.ZERO;
    private int phaseTicks;
    private int clearTicks;
    private boolean releasing;
    private boolean anyoneAboard;
    private double speedScale = 1.0D;

    public EvacHelicopter(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public void setup(BlockPos lz, double x, double y, double z) {
        this.lz = lz.immutable();
        Vec3 to = Vec3.atBottomCenterOf(lz).subtract(x, y, z);
        float yaw = (float) (Mth.atan2(to.z, to.x) * (180.0D / Math.PI)) - 90.0F;
        moveTo(x, y, z, yaw, 0.0F);
    }

    void fastForTest() {
        speedScale = 4.0D;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    private void setPhase(int p) {
        entityData.set(PHASE, p);
        phaseTicks = 0;
    }

    /** Players can only get out on the ground, or when the flight is over. */
    public boolean mayLeave() {
        return releasing || phase() < TAKEOFF;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(PHASE, INBOUND);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            int ground = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
            if (phase() != TAKEOFF && getY() - ground < 10) {
                // rotor wash kicks up dust around the landing zone
                for (int i = 0; i < 3; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double r = 3 + random.nextDouble() * 5;
                    level().addParticle(ParticleTypes.CLOUD, getX() + Math.cos(a) * r, ground + 0.2, getZ() + Math.sin(a) * r,
                            Math.cos(a) * 0.25, 0.02, Math.sin(a) * 0.25);
                }
            }
            return;
        }
        phaseTicks++;
        Vec3 pos = position();
        Vec3 pad = Vec3.atBottomCenterOf(lz).add(0, 1.0D, 0);
        switch (phase()) {
            case INBOUND -> {
                Vec3 hover = pad.add(0, 14.0D, 0);
                Vec3 to = hover.subtract(pos);
                double dist = to.length();
                double speed = Math.min(0.9D * speedScale, Math.max(0.2D, dist * 0.05D));
                if (dist < 1.0D) {
                    setPhase(LANDING);
                } else {
                    Vec3 step = to.normalize().scale(Math.min(speed, dist));
                    float want = (float) (Mth.atan2(to.z, to.x) * (180.0D / Math.PI)) - 90.0F;
                    setYRot(Mth.approachDegrees(getYRot(), want, 3.0F));
                    setXRot(Mth.clamp((float) (speed * 12.0D), 0, 12));
                    setPos(pos.add(step));
                }
                doorGunners(pos);
            }
            case LANDING -> {
                setXRot(Mth.approach(getXRot(), 0.0F, 0.6F));
                double dy = pad.y - pos.y;
                if (Math.abs(dy) < 0.05D) {
                    setPos(pad);
                    setPhase(WAITING);
                    say("message.tacztycoon.finale.landed");
                    TaczTycoon.LOGGER.info("TaCZ Tycoon: evac helicopter landed at {}", lz.toShortString());
                } else {
                    setPos(pos.x, pos.y + Math.max(dy, -0.12D * speedScale), pos.z);
                }
                doorGunners(pos);
            }
            case WAITING -> {
                // survivors by the doors climb in
                if (phaseTicks % 10 == 0) {
                    for (ServerPlayer p : ((ServerLevel) level()).players()) {
                        if (p.isAlive() && !p.isSpectator() && p.getVehicle() == null && p.distanceToSqr(this) < 4.5D * 4.5D) {
                            board(p);
                        }
                    }
                }
                int aboard = getPassengers().size();
                boolean everyone = aboard > 0;
                for (ServerPlayer p : ((ServerLevel) level()).players()) {
                    if (p.isAlive() && !p.isSpectator() && p.getVehicle() != this && p.distanceToSqr(this) < 64 * 64) {
                        everyone = false;
                    }
                }
                if ((everyone && phaseTicks > 60) || (aboard > 0 && phaseTicks > 20 * 60) || phaseTicks > 20 * 150) {
                    anyoneAboard = aboard > 0;
                    setPhase(TAKEOFF);
                    say(anyoneAboard ? "message.tacztycoon.finale.takeoff" : "message.tacztycoon.finale.leaving");
                }
                if (phaseTicks % 40 == 0) {
                    doorGunners(pos);
                }
            }
            case TAKEOFF -> {
                // mostly a climb, so it stays inside the ticking area until it is gone
                double t = phaseTicks;
                double up = t < 50 ? 0.12D : 0.45D;
                Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(t < 50 ? 0.0D : Math.min(0.5D, (t - 50) * 0.02D));
                setXRot(t < 50 ? 0.0F : Mth.approach(getXRot(), 10.0F, 0.3F));
                setPos(pos.add(fwd.x, up, fwd.z));
                if (t == 110) {
                    releasing = true;
                    for (Entity e : new ArrayList<>(getPassengers())) {
                        if (e instanceof ServerPlayer p) {
                            p.stopRiding();
                            // the teleport below can take the player out of the helicopter's tracking before the usual
                            // passenger update goes out, which left the client thinking it was still seated
                            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetPassengersPacket(this));
                            FinaleManager.evacuate(p, lz);
                        }
                    }
                    FinaleManager.heliGone(level().getServer(), anyoneAboard);
                }
                if (t > 200 || getY() > level().getMaxBuildHeight() + 40) {
                    discard();
                }
            }
            default -> {
            }
        }
    }

    /** On the way in, the door gunners clear the landing zone of whatever is left of the horde. */
    private void doorGunners(Vec3 pos) {
        if (++clearTicks % 6 != 0) {
            return;
        }
        ServerLevel level = (ServerLevel) level();
        List<Entity> targets = level.getEntities((Entity) null, new AABB(lz).inflate(48.0D, 24.0D, 48.0D),
                e -> e instanceof TycoonEnemy && e.isAlive() && !com.tacztycoon.compat.DuskShadows.is(e));
        if (targets.isEmpty()) {
            return;
        }
        Entity t = targets.get(random.nextInt(targets.size()));
        Vec3 from = pos.add(0, 1.6D, 0);
        Vec3 to = t.position().add(0, t.getBbHeight() * 0.5D, 0);
        Vec3 d = to.subtract(from);
        int n = (int) Math.min(40, d.length());
        for (int i = 0; i < n; i++) {
            Vec3 p = from.add(d.scale(i / (double) n));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, from.x, from.y, from.z, ModSounds.VEHICLE_MG.get(), SoundSource.NEUTRAL, 3.0F, 1.1F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, to.x, to.y, to.z, 6, 0.2, 0.3, 0.2, 0.02);
        for (Entity crew : new ArrayList<>(t.getPassengers())) {
            crew.discard();
        }
        t.discard();
    }

    /** Takes a player on board (up to eight). */
    public boolean board(ServerPlayer p) {
        if (phase() != WAITING && phase() != LANDING || getPassengers().size() >= MAX_SEATS || p.getVehicle() == this) {
            return false;
        }
        if (p.isPassenger()) {
            p.stopRiding();
        }
        boolean ok = p.startRiding(this, true);
        if (ok) {
            p.displayClientMessage(Component.translatable("message.tacztycoon.finale.aboard"), true);
        }
        return ok;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!level().isClientSide && player instanceof ServerPlayer p) {
            return board(p) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    private void say(String key) {
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            if (p.distanceToSqr(this) < 160 * 160) {
                p.sendSystemMessage(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < MAX_SEATS;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        int i = Math.max(0, getPassengers().indexOf(passenger));
        // the first two sit in the open doors (so they see out), the rest on the benches behind
        double side = i < 2 ? (i == 0 ? 1.0D : -1.0D) : (i % 2 == 0 ? 0.5D : -0.5D);
        double back = i < 2 ? 0.35D : -0.4D - ((i - 2) / 2) * 0.55D;
        Vec3 off = new Vec3(side, 0.85D, back).yRot(-getYRot() * ((float) Math.PI / 180F));
        move.accept(passenger, getX() + off.x, getY() + off.y, getZ() + off.z);
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.85D;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    /** Not saved with the chunk: a restart calls the operation off (FinaleManager refunds it). */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 400.0D * 400.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        lz = NbtUtils.readBlockPos(tag.getCompound("Lz"));
        entityData.set(PHASE, tag.getInt("Phase"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Lz", NbtUtils.writeBlockPos(lz));
        tag.putInt("Phase", phase());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
