package com.tacztycoon.vehicle;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.entity.enemy.Telegraph;
import com.tacztycoon.registry.ModParticles;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A drivable armoured vehicle (tank, utility truck, APC, technical), or a zombie-crewed one on late horde nights.
 * <p>
 * Driving works like a boat: the driver's client moves it and the server follows. The server owns everything else:
 * turret aim (it follows the gunner's look, or the driver's when the gunner seat is empty), weapons and ammunition,
 * fuel, armour and damage. Zombie vehicles drive themselves on the server and telegraph every shot like the armed undead.
 */
public class VehicleEntity extends Entity {
    private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TURRET_YAW = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GUN_PITCH = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CMG_YAW = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CMG_PITCH = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> ZOMBIE = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> SEATS = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.COMPOUND_TAG);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] AMMO = new EntityDataAccessor[]{
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT)};
    private static final EntityDataAccessor<Integer> RELOAD = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);

    public static final TagKey<Item> FUEL_TAG = ItemTags.create(new ResourceLocation("tacztycoon", "vehicle_fuel"));
    /** Fuel per item of the fuel tag (a bucket's worth). */
    public static final int FUEL_PER_ITEM = 1000;

    private final VehicleType type;
    private final List<VehicleGeometry.Seat> seats;
    private final List<VehicleGeometry.Weapon> weapons;

    // ---- driving (driver's client, or the server for zombie vehicles)
    private double speed;
    private float steerInput;
    private float throttleInput;
    private boolean brakeInput;
    // ---- interpolation (other clients)
    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;
    // ---- client animation
    public float distLeft;
    public float distRight;
    public float prevDistLeft;
    public float prevDistRight;
    public float steerAngle;
    public float prevSteerAngle;
    public float prevTurretYaw;
    public float prevGunPitch;
    public float prevCmgYaw;
    public float prevCmgPitch;
    public int hurtFlash;
    private Object engineSound;
    // ---- client feel: smoothed ride height (steps become ramps), terrain tilt, squat, gun recoil, camera shake
    public float smoothY;
    public float prevSmoothY;
    public float tiltPitch;
    public float prevTiltPitch;
    public float tiltRoll;
    public float prevTiltRoll;
    public float squat;
    public float prevSquat;
    public final float[] recoil = new float[3];
    public final float[] prevRecoil = new float[3];
    public float shake;
    /** Ticks since each weapon last fired here (client), for effects that follow a shot. */
    public final int[] sinceShot = {999, 999, 999};
    private boolean smoothInit;
    private double lastSpeedSeen;
    // ---- driving state shared by the driver's client and the server
    private float yawVel;
    /** Throttle as last applied (for the engine sound and exhaust), -1..1. */
    public float throttleNow;
    // ---- server
    private final int[] cooldown = new int[3];
    private final Map<UUID, Integer> buttons = new HashMap<>();
    private double fuelUsed;
    private int pendingSeat = -1;
    private float lastYaw;
    private double lastTickX = Double.NaN;
    private double lastTickZ;
    @Nullable
    private UUID owner;
    @Nullable
    private UUID wave;
    // ---- zombie AI
    private int aiStuck;
    private int aiReverse;
    private int aiAim = -1;
    private int aiBurst;
    @Nullable
    private Vec3 aiLock;
    @Nullable
    private Vec3 aiSweep;
    private int aiPause = 40;
    private float aiOrbit = 1.0F;

    public VehicleEntity(EntityType<? extends VehicleEntity> entityType, Level level, VehicleType type) {
        super(entityType, level);
        this.type = type;
        this.seats = type.seats();
        this.weapons = type.weapons();
        this.blocksBuilding = true;
        setMaxUpStep(type.step);
        if (!level.isClientSide) {
            setHealth(type.maxHealth);
            setFuel(Math.min(type.fuelCapacity, FUEL_PER_ITEM)); // a summoned vehicle starts with a little fuel
        }
    }

    public VehicleType type() {
        return type;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEALTH, 100.0F);
        entityData.define(FUEL, 0);
        entityData.define(TURRET_YAW, 0.0F);
        entityData.define(GUN_PITCH, 0.0F);
        entityData.define(CMG_YAW, 0.0F);
        entityData.define(CMG_PITCH, 0.0F);
        entityData.define(ZOMBIE, false);
        entityData.define(SEATS, new CompoundTag());
        for (EntityDataAccessor<Integer> a : AMMO) {
            entityData.define(a, 0);
        }
        entityData.define(RELOAD, 0);
    }

    // =================================================================================================================
    // state
    // =================================================================================================================
    public float getHealth() {
        return entityData.get(HEALTH);
    }

    public void setHealth(float hp) {
        entityData.set(HEALTH, Mth.clamp(hp, 0.0F, type.maxHealth));
    }

    public int getFuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int fuel) {
        entityData.set(FUEL, Mth.clamp(fuel, 0, type.fuelCapacity));
    }

    public boolean isZombie() {
        return entityData.get(ZOMBIE);
    }

    public void setZombie(boolean zombie) {
        entityData.set(ZOMBIE, zombie);
    }

    public float turretYaw() {
        return entityData.get(TURRET_YAW);
    }

    public float gunPitch() {
        return entityData.get(GUN_PITCH);
    }

    public float cmgYaw() {
        return entityData.get(CMG_YAW);
    }

    public float cmgPitch() {
        return entityData.get(CMG_PITCH);
    }

    public int ammo(int weapon) {
        return weapon < AMMO.length ? entityData.get(AMMO[weapon]) : 0;
    }

    public void setAmmo(int weapon, int rounds) {
        if (weapon < AMMO.length) {
            entityData.set(AMMO[weapon], Math.max(0, rounds));
        }
    }

    /** Ticks until the main gun can fire again (for the HUD). */
    public int reload() {
        return entityData.get(RELOAD);
    }

    public List<VehicleGeometry.Weapon> weapons() {
        return weapons;
    }

    public List<VehicleGeometry.Seat> seats() {
        return seats;
    }

    public double speed() {
        return speed;
    }

    /** Client: signed speed as seen here (the driver's own, or measured from movement for everyone else's). */
    public double seenSpeed() {
        return lastSpeedSeen;
    }

    /** Client: how hard it is pulling away right now (the nose-up squat), 0 when cruising or idle. */
    public float pulling() {
        return Math.max(0.0F, squat);
    }

    private boolean creativeDriver() {
        return getControllingPassenger() instanceof Player p && p.getAbilities().instabuild;
    }

    public boolean needsFuel() {
        return !isZombie() && TycoonConfig.COMMON.vehicleFuelUse.get() > 0.0D;
    }

    public static int ammoCap(VehicleType.Gun g) {
        return switch (g) {
            case CANNON -> 40;
            case AUTOCANNON -> 300;
            default -> 1000;
        };
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(type.width, type.height);
    }

    // =================================================================================================================
    // seats
    // =================================================================================================================
    public int seatOf(Entity passenger) {
        CompoundTag t = entityData.get(SEATS);
        String k = passenger.getUUID().toString();
        if (t.contains(k)) {
            return t.getInt(k);
        }
        int i = getPassengers().indexOf(passenger);
        return Math.max(0, i);
    }

    @Nullable
    public Entity inSeat(int seat) {
        for (Entity e : getPassengers()) {
            if (seatOf(e) == seat) {
                return e;
            }
        }
        return null;
    }

    private int firstFreeSeat(int from) {
        for (int k = 0; k < seats.size(); k++) {
            int s = (from + k) % seats.size();
            if (inSeat(s) == null) {
                return s;
            }
        }
        return -1;
    }

    public int seatIndex(String role) {
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).role().equals(role)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < seats.size();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!level().isClientSide) {
            int seat = pendingSeat >= 0 && inSeat(pendingSeat) == null ? pendingSeat : -1;
            pendingSeat = -1;
            CompoundTag t = entityData.get(SEATS).copy();
            if (seat < 0) {
                // the first free seat, without counting this passenger yet
                for (int s = 0; s < seats.size() && seat < 0; s++) {
                    boolean taken = false;
                    for (String k : t.getAllKeys()) {
                        if (t.getInt(k) == s) {
                            taken = true;
                        }
                    }
                    if (!taken) {
                        seat = s;
                    }
                }
            }
            t.putInt(passenger.getUUID().toString(), Math.max(0, seat));
            entityData.set(SEATS, t);
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) {
            CompoundTag t = entityData.get(SEATS).copy();
            t.remove(passenger.getUUID().toString());
            entityData.set(SEATS, t);
            buttons.remove(passenger.getUUID());
        }
    }

    /** Move a player to the next free seat. */
    public void switchSeat(Entity passenger) {
        int from = seatOf(passenger);
        int to = firstFreeSeat(from + 1);
        if (to < 0 || to == from) {
            return;
        }
        CompoundTag t = entityData.get(SEATS).copy();
        t.putInt(passenger.getUUID().toString(), to);
        entityData.set(SEATS, t);
        if (passenger instanceof Player p) {
            p.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_seat",
                    Component.translatable("vehicle.tacztycoon.seat." + seats.get(to).role())), true);
        }
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        if (isZombie()) {
            return null;
        }
        Entity d = inSeat(0);
        return d instanceof Player p ? p : null;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) {
            return;
        }
        int s = seatOf(passenger);
        if (s >= seats.size()) {
            s = 0;
        }
        VehicleGeometry.Seat seat = seats.get(s);
        Vec3 local = new Vec3(seat.x(), seat.y(), seat.z());
        if (seat.part().equals("turret")) {
            local = turretTransform(local, turretYaw());
        }
        Vec3 w = toWorld(local);
        if (level().isClientSide) {
            w = w.add(0, rideOffset(1.0F), 0);
        }
        move.accept(passenger, w.x, w.y, w.z);
        // the driver and passengers turn with the hull; gunners and commanders keep their aim on the world (a
        // stabilised turret: it traverses to hold where they look while the hull turns under it)
        float dy = Mth.wrapDegrees(getYRot() - lastYaw);
        boolean stabilised = seat.role().equals("gunner") || seat.role().equals("commander");
        if (dy != 0.0F && level().isClientSide && !stabilised) {
            passenger.setYRot(passenger.getYRot() + dy);
            passenger.setYHeadRot(passenger.getYHeadRot() + dy);
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double side = type.width / 2.0D + 0.8D;
        for (int dir : new int[]{1, -1}) {
            double x = getX() + Math.cos(yaw) * side * dir;
            double z = getZ() + Math.sin(yaw) * side * dir;
            BlockPos pos = BlockPos.containing(x, getY(), z);
            Vec3 v = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
            if (v != null) {
                return v;
            }
            v = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos.above(), true);
            if (v != null) {
                return v;
            }
        }
        return new Vec3(getX(), getBoundingBox().maxY, getZ());
    }

    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    // =================================================================================================================
    // geometry: parts turn the turret and guns; everything is in the vehicle frame until toWorld()
    // =================================================================================================================
    static Vec3 rotY(Vec3 v, float deg) {
        double a = Math.toRadians(deg);
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
    }

    static Vec3 rotX(Vec3 v, float deg) {
        double a = Math.toRadians(deg);
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
    }

    private Vec3 pivot(String part) {
        VehicleGeometry.Part p = type.part(part);
        return p == null ? Vec3.ZERO : new Vec3(p.x(), p.y(), p.z());
    }

    Vec3 turretTransform(Vec3 p, float turretYaw) {
        Vec3 piv = pivot("turret");
        return rotY(p.subtract(piv), -turretYaw).add(piv);
    }

    /** A point (or with dir = true, a direction) on a part, moved by the part's current rotation, in the vehicle frame. */
    public Vec3 partTransform(String part, Vec3 p, boolean dir) {
        Vec3 v = p;
        if (part.equals("gun")) {
            Vec3 piv = dir ? Vec3.ZERO : pivot("gun");
            v = rotX(v.subtract(piv), gunPitch()).add(piv);
            part = "turret";
        } else if (part.equals("cmg")) {
            Vec3 piv = dir ? Vec3.ZERO : pivot("cmg");
            v = rotY(rotX(v.subtract(piv), cmgPitch()), -cmgYaw()).add(piv);
            part = "turret";
        }
        if (part.equals("turret") && type.part("turret") != null) {
            Vec3 piv = dir ? Vec3.ZERO : pivot("turret");
            v = rotY(v.subtract(piv), -turretYaw()).add(piv);
        }
        return v;
    }

    Vec3 toWorld(Vec3 local) {
        return position().add(rotY(local, -getYRot()));
    }

    Vec3 dirToWorld(Vec3 local) {
        return rotY(local, -getYRot());
    }

    /** A point of the hull (vehicle frame) in the world, for effects. */
    public Vec3 partTransformWorld(double x, double y, double z) {
        return toWorld(new Vec3(x, y, z));
    }

    /** A direction in the vehicle frame turned into the world. */
    public Vec3 dirWorld(double x, double y, double z) {
        return dirToWorld(new Vec3(x, y, z));
    }

    public Vec3 muzzle(VehicleGeometry.Weapon w) {
        return toWorld(partTransform(w.part(), new Vec3(w.x(), w.y(), w.z()), false));
    }

    public Vec3 aimDir(VehicleGeometry.Weapon w) {
        return dirToWorld(partTransform(w.part(), new Vec3(0, 0, 1), true)).normalize();
    }

    // =================================================================================================================
    // tick
    // =================================================================================================================
    @Override
    public void tick() {
        lastYaw = getYRot();
        prevTurretYaw = turretYaw();
        prevGunPitch = gunPitch();
        prevCmgYaw = cmgYaw();
        prevCmgPitch = cmgPitch();
        prevDistLeft = distLeft;
        prevDistRight = distRight;
        prevSteerAngle = steerAngle;
        double ox = getX(), oz = getZ();
        float oyaw = getYRot();
        super.tick();
        if (hurtFlash > 0) {
            hurtFlash--;
        }
        if (tickCount % 2 == 0 || isControlledByLocalInstance()) {
            measureGround();
        }
        if (level().isClientSide) {
            if (isControlledByLocalInstance()) {
                lerpSteps = 0;
                syncPacketPositionCodec(getX(), getY(), getZ());
                ClientHooks.readInput(this);
                drive(throttleInput, steerInput, brakeInput);
            } else {
                tickLerp();
            }
            animate(ox, oz, oyaw);
            feel();
            ClientHooks.engine(this);
            if (getHealth() < type.maxHealth * 0.3F && random.nextInt(3) == 0) {
                Vec3 p = toWorld(new Vec3(0, type.height * 0.8, -type.width * 0.2));
                level().addParticle(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 0, 0.06, 0);
            }
        } else {
            if (isControlledByLocalInstance()) {
                // nobody steering from a client: the server moves it (parked, or a zombie crew)
                if (isZombie() && getHealth() > 0) {
                    aiDrive();
                } else {
                    drive(0.0F, 0.0F, true);
                }
            }
            // a player driver moves it from their client between ticks: measure from the last tick
            double moved = Double.isNaN(lastTickX) ? 0.0D : Math.hypot(getX() - lastTickX, getZ() - lastTickZ);
            lastTickX = getX();
            lastTickZ = getZ();
            serverTick(Math.min(moved, 2.0D));
        }
    }

    /**
     * Throttle -1..1, steer -1 (right) .. 1 (left), brake (space).
     * <p>
     * Feels like a heavy vehicle rather than a cursor: the engine pulls hard from a standstill and runs out of breath near
     * top speed, pressing the other way brakes before it reverses, letting go coasts down, hills slow it going up and
     * speed it going down, and turning builds up and settles instead of snapping. Wheels steer only when rolling and
     * understeer at speed; tracks pivot on the spot and turn slower the faster they go.
     */
    void drive(float throttle, float steer, boolean brake) {
        if (needsFuel() && getFuel() <= 0 && !creativeDriver()) {
            throttle = 0.0F;
        }
        throttleNow = throttle;
        double max = type.maxSpeed;
        double reverseMax = max * 0.45D;
        double a = type.accel;
        double frac = Mth.clamp(Math.abs(speed) / max, 0.0D, 1.0D);
        if (throttle > 0.0F) {
            if (speed < -0.005D) {
                speed = Math.min(0.0D, speed + a * 2.6D); // braking out of reverse
            } else {
                speed += a * throttle * (1.25D - 0.95D * frac * frac);
            }
        } else if (throttle < 0.0F) {
            if (speed > 0.005D) {
                speed = Math.max(0.0D, speed - a * 2.6D); // brakes first
            } else {
                double rf = Mth.clamp(-speed / reverseMax, 0.0D, 1.0D);
                speed -= a * 0.7D * -throttle * (1.1D - rf * rf);
            }
        } else {
            // coasting: rolling resistance and engine braking (tracks bite harder)
            speed *= type.tracked ? 0.935D : 0.965D;
            speed -= Math.signum(speed) * Math.min(Math.abs(speed), a * 0.15D);
        }
        if (brake) {
            speed -= Math.signum(speed) * Math.min(Math.abs(speed), a * 3.5D);
        }
        // hills: climbing costs speed, rolling down gains it
        speed -= Math.sin(Math.toRadians(groundPitch)) * 0.012D;
        speed = Mth.clamp(speed, -reverseMax, max);
        if (Math.abs(speed) < 0.0015D && throttle == 0.0F) {
            speed = 0.0D;
        }
        double depth = getFluidHeight(FluidTags.WATER);
        boolean deep = depth > 1.1D;
        if (deep) {
            speed = type.amphibious ? Mth.clamp(speed, -0.08D, 0.16D) : speed * 0.6D;
        }
        // steering: a yaw rate that builds up and settles
        float want;
        if (type.tracked) {
            want = steer * type.turnRate * (float) (1.0D - 0.4D * frac);
        } else {
            double roll = Mth.clamp(Math.abs(speed) / (max * 0.22D), 0.0D, 1.0D);   // needs to roll to steer
            double under = 1.0D - 0.45D * Math.max(0.0D, frac - 0.4D) / 0.6D;         // understeer at speed
            want = steer * type.turnRate * (float) (roll * under) * (speed < 0 ? -1.0F : 1.0F);
        }
        yawVel += (want - yawVel) * (type.tracked ? 0.22F : 0.3F);
        if (Math.abs(yawVel) < 0.01F && steer == 0.0F) {
            yawVel = 0.0F;
        }
        setYRot(getYRot() - yawVel);
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        double vy = getDeltaMovement().y;
        if (onGround() && vy < 0) {
            vy = 0.0D;
        }
        vy -= 0.08D;
        if (type.amphibious && depth > 0.9D) {
            vy += 0.11D;
        }
        vy *= 0.98D;
        setDeltaMovement(fwd.x * speed, vy, fwd.z * speed);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) {
            speed *= 0.55D;
        }
    }

    /** Ground slope under the vehicle along its length, degrees (nose up positive); both sides compute it. */
    private float groundPitch;
    /** Ground slope across, degrees (left side up positive). */
    private float groundRoll;

    /** Height of the ground under a point of the vehicle (vehicle frame), searching a little above and below. */
    private double groundAt(double lx, double lz) {
        Vec3 w = toWorld(new Vec3(lx, 0, lz));
        int bx = Mth.floor(w.x), bz = Mth.floor(w.z);
        int top = Mth.floor(getY() + type.step + 0.5D);
        for (int y = top; y >= Mth.floor(getY()) - 3; y--) {
            BlockPos pos = new BlockPos(bx, y, bz);
            BlockState st = level().getBlockState(pos);
            if (!st.isAir()) {
                net.minecraft.world.phys.shapes.VoxelShape shape = st.getCollisionShape(level(), pos);
                if (!shape.isEmpty()) {
                    return y + shape.max(net.minecraft.core.Direction.Axis.Y);
                }
            }
        }
        return getY() - 1.5D;
    }

    private void measureGround() {
        double halfL = type.width * (type == VehicleType.BATTLE_TANK || type == VehicleType.APC ? 0.95D : 0.85D);
        double halfW = type.width * 0.36D;
        double f = Math.max(groundAt(-halfW, halfL), groundAt(halfW, halfL));
        double b = Math.max(groundAt(-halfW, -halfL), groundAt(halfW, -halfL));
        double l = Math.max(groundAt(halfW, halfL * 0.6D), groundAt(halfW, -halfL * 0.6D));
        double r = Math.max(groundAt(-halfW, halfL * 0.6D), groundAt(-halfW, -halfL * 0.6D));
        // a body resting on its highest points: clamp to what the hull could actually lean
        float p = (float) Math.toDegrees(Math.atan2(f - b, halfL * 2.0D));
        float ro = (float) Math.toDegrees(Math.atan2(l - r, halfW * 2.0D));
        groundPitch = Mth.clamp(p, -24.0F, 24.0F);
        groundRoll = Mth.clamp(ro, -18.0F, 18.0F);
    }

    public void setInput(float throttle, float steer, boolean brake) {
        this.throttleInput = throttle;
        this.steerInput = steer;
        this.brakeInput = brake;
    }

    private void animate(double ox, double oz, float oyaw) {
        double dx = getX() - ox, dz = getZ() - oz;
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        double forward = dx * -Mth.sin(yawRad) + dz * Mth.cos(yawRad);
        float dYaw = Mth.wrapDegrees(getYRot() - oyaw);
        double half = type.width / 2.0D * 0.8D;
        double turn = Math.toRadians(dYaw) * half;
        distLeft += (float) (forward + turn);
        distRight += (float) (forward - turn);
        float targetSteer = Mth.clamp(-dYaw * 7.0F * (forward < 0 ? -1 : 1), -30.0F, 30.0F);
        steerAngle += (targetSteer - steerAngle) * 0.35F;
    }

    /** Client: smooth the ride (a 1-block step becomes a short ramp), lean with the ground, squat under throttle. */
    private void feel() {
        prevSmoothY = smoothY;
        prevTiltPitch = tiltPitch;
        prevTiltRoll = tiltRoll;
        prevSquat = squat;
        for (int i = 0; i < recoil.length; i++) {
            prevRecoil[i] = recoil[i];
            recoil[i] *= i == 0 && !weapons.isEmpty() && VehicleType.Gun.of(weapons.get(0).kind()) == VehicleType.Gun.CANNON ? 0.82F : 0.6F;
            if (sinceShot[i] < 999) {
                sinceShot[i]++;
            }
        }
        shake *= 0.8F;
        float y = (float) getY();
        if (!smoothInit || Math.abs(y - smoothY) > 4.0F) {
            smoothY = prevSmoothY = y;
            smoothInit = true;
        } else {
            float d = y - smoothY;
            // climb a step over a few ticks, drop a little faster (it fell)
            smoothY += d > 0 ? Math.min(d, Math.max(0.12F, d * 0.32F)) : Math.max(d, Math.min(-0.2F, d * 0.5F));
        }
        tiltPitch += (groundPitch - tiltPitch) * 0.25F;
        tiltRoll += (groundRoll - tiltRoll) * 0.25F;
        double sp = isControlledByLocalInstance() ? speed : Math.hypot(getX() - xo, getZ() - zo)
                * Math.signum(((getX() - xo) * -Mth.sin(getYRot() * Mth.DEG_TO_RAD) + (getZ() - zo) * Mth.cos(getYRot() * Mth.DEG_TO_RAD)));
        double accel = sp - lastSpeedSeen;
        lastSpeedSeen = sp;
        // nose lifts when it pulls away, dips when it brakes
        float target = (float) Mth.clamp(accel * (type.tracked ? 90.0D : 60.0D), -3.0D, 3.0D);
        squat += (target - squat) * 0.2F;
    }

    /** Client: a weapon fired here (entity event): recoil, a jolt for the crew. */
    public void onFired(int weapon) {
        if (weapon < 0 || weapon >= recoil.length) {
            return;
        }
        recoil[weapon] = 1.0F;
        sinceShot[weapon] = 0;
        VehicleType.Gun g = weapon < weapons.size() ? VehicleType.Gun.of(weapons.get(weapon).kind()) : VehicleType.Gun.MG;
        shake = Math.max(shake, switch (g) {
            case CANNON -> 1.0F;
            case AUTOCANNON -> 0.35F;
            case HMG -> 0.12F;
            default -> 0.06F;
        });
        if (g == VehicleType.Gun.CANNON) {
            squat -= 2.5F; // the whole tank rocks back
        }
        ClientHooks.fired(this, weapon);
    }

    /** Visual ride height offset (client), for the renderer and the crew's eyes. */
    public float rideOffset(float pt) {
        return Mth.lerp(pt, prevSmoothY, smoothY) - (float) Mth.lerp(pt, yo, getY());
    }

    public float groundPitch() {
        return groundPitch;
    }

    private void tickLerp() {
        if (lerpSteps > 0) {
            double x = getX() + (lerpX - getX()) / lerpSteps;
            double y = getY() + (lerpY - getY()) / lerpSteps;
            double z = getZ() + (lerpZ - getZ()) / lerpSteps;
            setYRot(getYRot() + (float) Mth.wrapDegrees(lerpYRot - getYRot()) / lerpSteps);
            lerpSteps--;
            setPos(x, y, z);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = 6;
    }

    // =================================================================================================================
    // server: aim, fire, fuel, ramming
    // =================================================================================================================
    private void serverTick(double moved) {
        for (int i = 0; i < cooldown.length; i++) {
            if (cooldown[i] > 0) {
                cooldown[i]--;
                // the loader slams the next round home a moment before the gun is ready
                if (cooldown[i] == 22 && i < weapons.size() && VehicleType.Gun.of(weapons.get(i).kind()) == VehicleType.Gun.CANNON) {
                    level().playSound(null, getX(), getY() + 1.5D, getZ(), ModSounds.CANNON_RELOAD.get(), SoundSource.HOSTILE, 1.1F,
                            0.95F + random.nextFloat() * 0.1F);
                }
            }
        }
        if (!weapons.isEmpty()) {
            entityData.set(RELOAD, cooldown[0]);
        }
        if (getHealth() <= 0.0F) {
            destroy(null);
            return;
        }
        if (!isZombie()) {
            aimFromCrew();
            fireFromCrew();
            // fuel: driving burns it, idling with a driver a little
            if (needsFuel() && getControllingPassenger() != null && !creativeDriver()) {
                double rate = TycoonConfig.COMMON.vehicleFuelUse.get();
                fuelUsed += type.fuelPerTick * rate * (moved > 0.02D ? Math.min(1.0D, moved / type.maxSpeed) + 0.1D : 0.08D);
                if (fuelUsed >= 1.0D) {
                    int whole = (int) fuelUsed;
                    fuelUsed -= whole;
                    setFuel(getFuel() - whole);
                }
            }
        } else {
            aiCombat();
        }
        // running things over
        if (moved > 0.12D && tickCount % 2 == 0) {
            ram(moved);
        }
    }

    private void ram(double moved) {
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yawRad), 0, Mth.cos(yawRad));
        AABB box = getBoundingBox().move(fwd.scale(0.6D)).inflate(0.2D, 0.0D, 0.2D);
        LivingEntity driver = getControllingPassenger();
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (e.getVehicle() == this || !e.isAlive() || (isZombie() && e instanceof com.tacztycoon.entity.enemy.TycoonEnemy)) {
                continue;
            }
            float dmg = (float) (moved * (type.tracked ? 40.0D : 26.0D));
            DamageSource src = driver != null ? damageSources().mobAttack(driver) : damageSources().generic();
            if (e.hurt(src, dmg)) {
                e.knockback(0.6D + moved, -fwd.x, -fwd.z);
            }
        }
    }

    /** Which seat fires each weapon: the gunner, or the driver while the gunner seat is empty; the commander's MG. */
    @Nullable
    private Entity shooterFor(VehicleGeometry.Weapon w) {
        if (w.part().equals("cmg")) {
            return inSeat(seatIndex("commander"));
        }
        int g = seatIndex("gunner");
        Entity gunner = g >= 0 ? inSeat(g) : null;
        return gunner != null ? gunner : inSeat(0);
    }

    private void aimFromCrew() {
        if (type.part("turret") != null && !weapons.isEmpty()) {
            Entity aimer = shooterFor(weapons.get(0));
            if (aimer != null) {
                float want = Mth.wrapDegrees(aimer.getYRot() - getYRot());
                float cur = turretYaw();
                // the driver's view turns with the hull: keep the turret where they look
                entityData.set(TURRET_YAW, cur + Mth.clamp(Mth.wrapDegrees(want - cur), -type.turretSpeed, type.turretSpeed));
                entityData.set(GUN_PITCH, Mth.clamp(aimer.getXRot(), type.maxElevation(), type.maxDepression()));
            }
        }
        if (type.part("cmg") != null) {
            Entity cmd = inSeat(seatIndex("commander"));
            if (cmd != null) {
                float want = Mth.wrapDegrees(cmd.getYRot() - getYRot() - turretYaw());
                entityData.set(CMG_YAW, Mth.wrapDegrees(want));
                entityData.set(CMG_PITCH, Mth.clamp(cmd.getXRot(), -50.0F, 15.0F));
            }
        }
    }

    public void setButtons(Player player, int bits) {
        if (hasPassenger(player)) {
            buttons.put(player.getUUID(), bits);
            if ((bits & 4) != 0) {
                switchSeat(player);
                buttons.put(player.getUUID(), bits & 3);
            }
        }
    }

    private void fireFromCrew() {
        for (int i = 0; i < weapons.size(); i++) {
            VehicleGeometry.Weapon w = weapons.get(i);
            Entity shooter = shooterFor(w);
            if (shooter == null) {
                continue;
            }
            int bits = buttons.getOrDefault(shooter.getUUID(), 0);
            // the first weapon on the left mouse button, a second one on the same mount on the right
            boolean primary = i == 0 || w.part().equals("cmg");
            if ((bits & (primary ? 1 : 2)) != 0) {
                fire(i, shooter, null);
            }
        }
    }

    /** Fire weapon i (if loaded and ready). aimPoint overrides the barrel direction for the zombie crews. */
    boolean fire(int i, @Nullable Entity shooter, @Nullable Vec3 aimPoint) {
        if (cooldown[i] > 0) {
            return false;
        }
        VehicleGeometry.Weapon w = weapons.get(i);
        VehicleType.Gun g = VehicleType.Gun.of(w.kind());
        boolean infinite = isZombie() || (shooter instanceof Player p && p.getAbilities().instabuild);
        if (!infinite && ammo(i) <= 0 && !reloadFrom(shooter, i, g)) {
            cooldown[i] = 20;
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.4F);
            if (shooter instanceof Player p) {
                p.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_no_ammo",
                        new ItemStack(item(g.ammo)).getHoverName()), true);
            }
            return false;
        }
        if (!infinite) {
            setAmmo(i, ammo(i) - 1);
        }
        cooldown[i] = g.cooldown;
        level().broadcastEntityEvent(this, (byte) (20 + i));
        Vec3 from = muzzle(w);
        Vec3 dir = aimPoint != null ? aimPoint.subtract(from).normalize() : aimDir(w);
        dir = spread(dir, g.spread);
        ServerLevel sl = (ServerLevel) level();
        LivingEntity owner = shooter instanceof LivingEntity le ? le : null;
        switch (g) {
            case CANNON, AUTOCANNON -> {
                ShellEntity shell = new ShellEntity(sl, this, owner, g == VehicleType.Gun.CANNON, g.damage, g.explosion);
                shell.setPos(from.x, from.y, from.z);
                shell.setDeltaMovement(dir.scale(g.speed));
                sl.addFreshEntity(shell);
                sl.playSound(null, from.x, from.y, from.z, g == VehicleType.Gun.CANNON ? ModSounds.TANK_CANNON.get() : ModSounds.AUTOCANNON.get(),
                        SoundSource.HOSTILE, g == VehicleType.Gun.CANNON ? 6.0F : 3.0F, 0.95F + random.nextFloat() * 0.1F);
                if (g == VehicleType.Gun.CANNON) {
                    // recoil rocks the tank back a little
                    Vec3 back = dirToWorld(new Vec3(0, 0, -1)).scale(0.12D);
                    setDeltaMovement(getDeltaMovement().add(back));
                }
            }
            default -> hitscan(sl, from, dir, g, owner);
        }
        return true;
    }

    private Vec3 spread(Vec3 dir, float deg) {
        double s = Math.toRadians(deg);
        return dir.add(random.triangle(0, s), random.triangle(0, s), random.triangle(0, s)).normalize();
    }

    private void hitscan(ServerLevel sl, Vec3 from, Vec3 dir, VehicleType.Gun g, @Nullable LivingEntity owner) {
        Vec3 to = from.add(dir.scale(110.0D));
        BlockHitResult block = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) {
            to = block.getLocation();
        }
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sl, this, from, to, new AABB(from, to).inflate(1.0D),
                e -> e.isAlive() && e.isPickable() && e != this && e.getVehicle() != this && !(e instanceof ShellEntity));
        Vec3 end = hit != null ? hit.getLocation() : to;
        if (hit != null) {
            DamageSource src = damageSources().mobProjectile(this, owner);
            hit.getEntity().hurt(src, g.damage);
            sl.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 5, 0.1, 0.1, 0.1, 0.2);
        } else if (block.getType() != HitResult.Type.MISS) {
            BlockState state = sl.getBlockState(block.getBlockPos());
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), end.x, end.y, end.z, 6, 0.08, 0.08, 0.08, 0.1);
            sl.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 2, 0.05, 0.05, 0.05, 0.01);
        }
        // tracer and muzzle flash
        Vec3 d = end.subtract(from);
        double len = d.length();
        int n = (int) Math.min(40, len / 1.2D);
        for (int k = 1; k <= n; k += 2) {
            Vec3 p = from.add(d.scale(k / (double) n));
            sl.sendParticles(ModParticles.TRACER.get(), p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        sl.playSound(null, from.x, from.y, from.z, g == VehicleType.Gun.HMG ? ModSounds.VEHICLE_HMG.get() : ModSounds.VEHICLE_MG.get(),
                SoundSource.HOSTILE, g == VehicleType.Gun.HMG ? 3.0F : 2.2F, 0.95F + random.nextFloat() * 0.1F);
    }

    static Item item(String id) {
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacztycoon", id));
        return it == null ? Items.AIR : it;
    }

    /** Load the weapon from the shooter's inventory when it runs dry. */
    private boolean reloadFrom(@Nullable Entity shooter, int i, VehicleType.Gun g) {
        if (!(shooter instanceof Player p)) {
            return false;
        }
        Item ammo = item(g.ammo);
        for (int s = 0; s < p.getInventory().getContainerSize(); s++) {
            ItemStack st = p.getInventory().getItem(s);
            if (st.is(ammo)) {
                st.shrink(1);
                setAmmo(i, ammo(i) + g.roundsPerItem);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 0.8F);
                return true;
            }
        }
        return false;
    }

    // =================================================================================================================
    // zombie crews
    // =================================================================================================================
    @Nullable
    private LivingEntity aiTarget() {
        LivingEntity best = null;
        double bestD = 72.0D * 72.0D;
        for (Player p : level().players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()) {
                double d = p.distanceToSqr(this);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
        }
        if (best == null) {
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(40.0D),
                    e -> e.isAlive() && (e instanceof AbstractVillager || e instanceof IronGolem))) {
                double d = e.distanceToSqr(this);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private double[] range() {
        return switch (type) {
            case BATTLE_TANK -> new double[]{22, 38};
            case APC -> new double[]{16, 28};
            default -> new double[]{10, 22};
        };
    }

    private void aiDrive() {
        LivingEntity t = aiTarget();
        float throttle = 0.0F;
        float steer = 0.0F;
        if (t != null) {
            double dist = Math.sqrt(t.distanceToSqr(this));
            double[] r = range();
            double want;
            Vec3 to = t.position().subtract(position());
            float toYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            if (dist > r[1]) {
                want = toYaw;
                throttle = 1.0F;
            } else if (dist < r[0]) {
                want = toYaw + 180.0F;
                throttle = 0.7F;
            } else {
                // circle the target (light vehicles) or hold position side-on (armour)
                want = toYaw + 90.0F * aiOrbit;
                throttle = type == VehicleType.BATTLE_TANK || type == VehicleType.APC ? 0.0F : 0.75F;
                if (random.nextInt(200) == 0) {
                    aiOrbit = -aiOrbit;
                }
            }
            float diff = Mth.wrapDegrees((float) want - getYRot());
            steer = Mth.clamp(-diff / 20.0F, -1.0F, 1.0F);
            if (Math.abs(diff) > 100.0F && !type.tracked) {
                throttle = Math.min(throttle, 0.5F);
            }
            if (horizontalCollision && throttle > 0) {
                if (++aiStuck > 20) {
                    aiReverse = 30;
                    aiStuck = 0;
                }
            } else {
                aiStuck = 0;
            }
            if (aiReverse > 0) {
                aiReverse--;
                throttle = -0.8F;
                steer = 0.8F * aiOrbit;
            }
        }
        drive(throttle, steer, t == null);
    }

    /** Aim at the target, telegraph each shot (the alert icon and a safety click, then a flash and chirp at the lock) and fire at the locked spot. */
    private void aiCombat() {
        LivingEntity t = aiTarget();
        if (t == null || weapons.isEmpty()) {
            aiAim = -1;
            return;
        }
        // light vehicles need a living gunner in the back
        boolean crewed = type == VehicleType.BATTLE_TANK || type == VehicleType.APC;
        Entity gunner = null;
        for (Entity e : getPassengers()) {
            if (e.isAlive()) {
                crewed = true;
                gunner = e;
            }
        }
        Vec3 chest = t.position().add(0, t.getBbHeight() * 0.6D, 0);
        // turret follows the target (a warning in itself)
        Vec3 local = rotY(chest.subtract(position()), getYRot());
        Vec3 piv = pivot("turret");
        float wantYaw = (float) -(Mth.atan2(local.x - piv.x, local.z - piv.z) * Mth.RAD_TO_DEG);
        float cur = turretYaw();
        entityData.set(TURRET_YAW, cur + Mth.clamp(Mth.wrapDegrees(wantYaw - cur), -type.turretSpeed, type.turretSpeed));
        Vec3 gp = turretTransform(pivot("gun"), turretYaw());
        Vec3 rel = local.subtract(gp);
        float wantPitch = (float) -(Mth.atan2(rel.y, Math.sqrt(rel.x * rel.x + rel.z * rel.z)) * Mth.RAD_TO_DEG);
        entityData.set(GUN_PITCH, Mth.clamp(wantPitch, type.maxElevation(), type.maxDepression()));
        if (!crewed) {
            aiAim = -1;
            return;
        }
        VehicleGeometry.Weapon w = weapons.get(0);
        VehicleType.Gun g = VehicleType.Gun.of(w.kind());
        Vec3 from = muzzle(w);
        double dist = from.distanceTo(chest);
        boolean clear = dist < 90.0D && level().clip(new ClipContext(from, chest, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
        if (!clear) {
            aiAim = -1;
            aiLock = null;
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        if (aiBurst > 0) {
            // the burst follows the target only slowly from where it was at the lock
            Vec3 toward = chest.subtract(aiSweep);
            double step = toward.length();
            aiSweep = step <= 0.12D ? chest : aiSweep.add(toward.scale(0.12D / step));
            if (fire(0, gunner, aiSweep)) {
                aiBurst--;
                if (aiBurst == 0) {
                    aiPause = (g == VehicleType.Gun.CANNON ? 60 : 30) + random.nextInt(40);
                }
            }
            return;
        }
        if (aiPause > 0) {
            aiPause--;
            return;
        }
        int windup = (int) Math.round((g == VehicleType.Gun.CANNON ? 46 : g == VehicleType.Gun.AUTOCANNON ? 30 : 24)
                * TycoonConfig.COMMON.aimTimeScale.get());
        int lock = g == VehicleType.Gun.CANNON ? 12 : 8;
        if (aiAim < 0) {
            aiAim = windup;
            sl.playSound(null, from.x, from.y, from.z, ModSounds.ENEMY_AIM.get(), SoundSource.HOSTILE, 3.0F, g == VehicleType.Gun.CANNON ? 0.6F : 0.8F);
        }
        if (aiAim > lock) {
            if (aiAim % 2 == 0) {
                Telegraph.alert(sl, from.add(0.0D, 1.1D, 0.0D), false);
            }
        } else {
            if (aiLock == null) {
                aiLock = chest;
                Telegraph.glint(sl, from);
                sl.playSound(null, from.x, from.y, from.z, ModSounds.ENEMY_LOCK.get(), SoundSource.HOSTILE, 3.0F, g == VehicleType.Gun.CANNON ? 0.7F : 1.0F);
            }
            if (aiAim % 2 == 0) {
                Telegraph.alert(sl, from.add(0.0D, 1.1D, 0.0D), true);
            }
        }
        if (--aiAim <= 0) {
            aiAim = -1;
            aiSweep = aiLock;
            aiLock = null;
            aiBurst = switch (g) {
                case CANNON -> 1;
                case AUTOCANNON -> 4;
                default -> 14;
            };
        }
    }

    // =================================================================================================================
    // damage
    // =================================================================================================================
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
    public boolean canCollideWith(Entity other) {
        return (other.canBeCollidedWith() || other.isPushable()) && !isPassengerOfSameVehicle(other);
    }

    static boolean isBullet(DamageSource source) {
        return source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("tacz")).orElse(false)
                || source.is(DamageTypeTags.IS_PROJECTILE);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || level().isClientSide || isRemoved()) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && hasPassenger(attacker)) {
            return false;
        }
        if (attacker instanceof Player p && p.getAbilities().instabuild && p.isShiftKeyDown() && source.getDirectEntity() == p) {
            discard(); // creative clean-up
            return true;
        }
        if (isZombie() && attacker instanceof com.tacztycoon.entity.enemy.TycoonEnemy) {
            return false;
        }
        float mult;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            mult = type.explosionMult;
        } else if (source.getDirectEntity() instanceof ShellEntity) {
            mult = 1.0F;
        } else if (isBullet(source)) {
            mult = type.bulletMult;
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            mult = 0.15F;
        } else {
            mult = type.bulletMult * 0.5F;
        }
        float dmg = amount * mult;
        if (dmg <= 0.0F) {
            return false;
        }
        setHealth(getHealth() - dmg);
        level().broadcastEntityEvent(this, (byte) 2);
        if (source.getSourcePosition() != null && level() instanceof ServerLevel sl && mult < 0.5F && isBullet(source)) {
            Vec3 p = source.getSourcePosition();
            Vec3 hit = getBoundingBox().getCenter().add(p.subtract(getBoundingBox().getCenter()).normalize().scale(type.width * 0.45D));
            sl.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 4, 0.1, 0.1, 0.1, 0.25);
            sl.playSound(null, hit.x, hit.y, hit.z, ModSounds.ARMOR_HIT.get(), SoundSource.HOSTILE, 1.2F, 0.9F + random.nextFloat() * 0.25F);
            if (random.nextFloat() < 0.35F) {
                sl.playSound(null, hit.x, hit.y, hit.z, ModSounds.RICOCHET.get(), SoundSource.HOSTILE, 1.0F, 0.9F + random.nextFloat() * 0.3F);
            }
        }
        if (getHealth() <= 0.0F) {
            destroy(source);
        }
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 2) {
            hurtFlash = 6;
        } else if (id >= 20 && id < 23) {
            onFired(id - 20);
        } else {
            super.handleEntityEvent(id);
        }
    }

    private void destroy(@Nullable DamageSource source) {
        if (isRemoved() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        for (Entity e : new ArrayList<>(getPassengers())) {
            e.stopRiding();
            if (e instanceof LivingEntity le) {
                le.hurt(damageSources().explosion(this, source != null ? source.getEntity() : null), isZombie() ? 60.0F : 12.0F);
            }
        }
        float power = switch (type) {
            case BATTLE_TANK -> 4.0F;
            case APC -> 3.5F;
            default -> 3.0F;
        };
        sl.explode(this, getX(), getY() + type.height * 0.5D, getZ(), power, false, Level.ExplosionInteraction.NONE);
        sl.playSound(null, getX(), getY() + 1.0D, getZ(), ModSounds.VEHICLE_EXPLODE.get(), SoundSource.HOSTILE, 7.0F, 0.9F + random.nextFloat() * 0.15F);
        if (isZombie()) {
            com.tacztycoon.wave.WaveManager.vehicleDestroyed(this);
            Entity killer = source != null ? source.getEntity() : null;
            if (killer instanceof ServerPlayer sp) {
                long cents = com.tacztycoon.economy.Money.toCents(switch (type) {
                    case BATTLE_TANK -> 2000.0D;
                    case APC -> 800.0D;
                    case UTILITY_TRUCK -> 400.0D;
                    default -> 200.0D;
                });
                long paid = com.tacztycoon.economy.EconomyService.payForGoods(sl.getServer(), sp.getUUID(), cents, 1.0D,
                        com.tacztycoon.economy.IncomeLog.Source.BOUNTIES);
                sp.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_bounty",
                        Component.translatable("entity.tacztycoon." + type.id), com.tacztycoon.economy.Money.format(paid)), true);
                com.tacztycoon.economy.EconomyService.sync(sp);
            }
            com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: zombie {} destroyed{}", type.id,
                    killer != null ? " by " + killer.getName().getString() : "");
        }
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 40, type.width * 0.4, 0.8, type.width * 0.4, 0.05);
        sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.0, getZ(), 20, type.width * 0.3, 0.5, type.width * 0.3, 0.1);
        // salvage
        List<ItemStack> drops = new ArrayList<>();
        int plates = switch (type) {
            case BATTLE_TANK -> 6;
            case APC -> 4;
            case UTILITY_TRUCK -> 2;
            default -> 1;
        };
        drops.add(new ItemStack(item("armour_plate"), 1 + random.nextInt(plates)));
        if (isZombie()) {
            if (random.nextFloat() < 0.35F) {
                drops.add(new ItemStack(item("diesel_engine")));
            }
            if (type == VehicleType.TECHNICAL || type == VehicleType.UTILITY_TRUCK) {
                drops.add(new ItemStack(item("offroad_wheel"), 1 + random.nextInt(2)));
                if (random.nextFloat() < 0.25F) {
                    drops.add(new ItemStack(item("heavy_mg")));
                }
                drops.add(new ItemStack(item("hmg_belt"), 1 + random.nextInt(2)));
            } else if (type == VehicleType.APC) {
                drops.add(new ItemStack(item("autocannon_rounds"), 2 + random.nextInt(3)));
                if (random.nextFloat() < 0.25F) {
                    drops.add(new ItemStack(item("autocannon")));
                }
            } else {
                drops.add(new ItemStack(item("tank_shell"), 2 + random.nextInt(3)));
                drops.add(new ItemStack(item("fire_control_computer")));
                if (random.nextFloat() < 0.5F) {
                    drops.add(new ItemStack(item("track_assembly")));
                }
            }
        }
        for (ItemStack st : drops) {
            if (!st.isEmpty()) {
                spawnAtLocation(st, 1.0F);
            }
        }
        discard();
    }

    // =================================================================================================================
    // interaction: board, refuel, rearm, repair, pack up
    // =================================================================================================================
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isZombie()) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (held.is(FUEL_TAG)) {
            if (getFuel() >= type.fuelCapacity) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_full"), true);
                return InteractionResult.CONSUME;
            }
            setFuel(getFuel() + FUEL_PER_ITEM);
            if (!player.getAbilities().instabuild) {
                ItemStack rem = held.getCraftingRemainingItem();
                if (rem.isEmpty() && held.getItem() instanceof net.minecraft.world.item.BucketItem) {
                    rem = new ItemStack(Items.BUCKET);
                }
                held.shrink(1);
                if (!rem.isEmpty() && !player.addItem(rem)) {
                    player.drop(rem, false);
                }
            }
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0F, 0.9F);
            player.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_fuel", getFuel(), type.fuelCapacity), true);
            return InteractionResult.CONSUME;
        }
        if (held.is(item("vehicle_repair_kit"))) {
            if (getHealth() >= type.maxHealth) {
                return InteractionResult.CONSUME;
            }
            setHealth(getHealth() + type.maxHealth * 0.25F);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
            player.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_repaired",
                    Math.round(getHealth()), Math.round(type.maxHealth)), true);
            return InteractionResult.CONSUME;
        }
        for (int i = 0; i < weapons.size(); i++) {
            VehicleType.Gun g = VehicleType.Gun.of(weapons.get(i).kind());
            if (held.is(item(g.ammo)) && ammo(i) < ammoCap(g)) {
                int n = player.isShiftKeyDown() ? held.getCount() : 1;
                n = Math.min(n, (ammoCap(g) - ammo(i) + g.roundsPerItem - 1) / g.roundsPerItem);
                setAmmo(i, Math.min(ammoCap(g), ammo(i) + n * g.roundsPerItem));
                if (!player.getAbilities().instabuild) {
                    held.shrink(n);
                }
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 0.9F);
                player.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_loaded",
                        Component.translatable("vehicle.tacztycoon.weapon." + weapons.get(i).name()), ammo(i)), true);
                return InteractionResult.CONSUME;
            }
        }
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (!getPassengers().isEmpty()) {
                return InteractionResult.FAIL;
            }
            ItemStack kit = new ItemStack(item(type.kitItem()));
            kit.getOrCreateTag().put("Vehicle", saveState());
            if (!player.addItem(kit)) {
                player.drop(kit, false);
            }
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.PLAYERS, 1.0F, 0.7F);
            discard();
            return InteractionResult.CONSUME;
        }
        if (!player.isShiftKeyDown() && canAddPassenger(player)) {
            pendingSeat = firstFreeSeat(0);
            player.startRiding(this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(item(type.kitItem()));
    }

    // =================================================================================================================
    // save
    // =================================================================================================================
    public CompoundTag saveState() {
        CompoundTag t = new CompoundTag();
        t.putFloat("Health", getHealth());
        t.putInt("Fuel", getFuel());
        for (int i = 0; i < AMMO.length; i++) {
            t.putInt("Ammo" + i, ammo(i));
        }
        return t;
    }

    public void loadState(CompoundTag t) {
        if (t.contains("Health")) {
            setHealth(t.getFloat("Health"));
        }
        if (t.contains("Fuel")) {
            setFuel(t.getInt("Fuel"));
        }
        for (int i = 0; i < AMMO.length; i++) {
            if (t.contains("Ammo" + i)) {
                setAmmo(i, t.getInt("Ammo" + i));
            }
        }
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
    }

    @Nullable
    public UUID wave() {
        return wave;
    }

    public void setWave(@Nullable UUID wave) {
        this.wave = wave;
    }

    /** Put a passenger in a given seat (zombie crews). */
    public void board(Entity passenger, int seat) {
        pendingSeat = seat;
        if (!passenger.startRiding(this, true)) {
            pendingSeat = -1;
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        loadState(tag);
        setZombie(tag.getBoolean("Zombie"));
        entityData.set(TURRET_YAW, tag.getFloat("TurretYaw"));
        if (tag.hasUUID("Owner")) {
            owner = tag.getUUID("Owner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.merge(saveState());
        tag.putBoolean("Zombie", isZombie());
        tag.putFloat("TurretYaw", turretYaw());
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 192.0D * 192.0D;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(type == VehicleType.BATTLE_TANK ? 4.5D : 2.5D, 1.0D, type == VehicleType.BATTLE_TANK ? 4.5D : 2.5D);
    }

    /** Client-only bits, kept out of the common class so the server never loads client classes. */
    public static final class ClientHooks {
        static java.util.function.Consumer<VehicleEntity> input = v -> {
        };
        static java.util.function.Consumer<VehicleEntity> engine = v -> {
        };
        static java.util.function.ObjIntConsumer<VehicleEntity> fired = (v, w) -> {
        };

        public static void installFired(java.util.function.ObjIntConsumer<VehicleEntity> onFired) {
            fired = onFired;
        }

        static void fired(VehicleEntity v, int weapon) {
            fired.accept(v, weapon);
        }

        public static void install(java.util.function.Consumer<VehicleEntity> readInput, java.util.function.Consumer<VehicleEntity> engineSound) {
            input = readInput;
            engine = engineSound;
        }

        static void readInput(VehicleEntity v) {
            input.accept(v);
        }

        static void engine(VehicleEntity v) {
            engine.accept(v);
        }
    }

    public Object engineSound() {
        return engineSound;
    }

    public void setEngineSound(Object sound) {
        this.engineSound = sound;
    }
}
