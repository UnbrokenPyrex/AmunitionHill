package com.tacztycoon.turret;

import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.entity.enemy.EnemyGuns;
import com.tacztycoon.machine.ComparatorOutput;
import com.tacztycoon.machine.RedstoneMode;
import com.tacztycoon.machine.TycoonEnergyStorage;
import com.tacztycoon.registry.ModBlockEntities;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Sentry Turret: holds a TaCZ gun and its ammunition, turns towards the nearest hostile in range and fires the gun
 * through TaCZ (its bullets, damage and sounds). Powered by FE, fed by hoppers and pipes, switched by redstone.
 */
public class SentryTurretBlockEntity extends BlockEntity implements MenuProvider {
    public static final int GUN = 0;
    public static final int AMMO_START = 1;
    public static final int AMMO_SLOTS = 6;
    public static final int SLOTS = AMMO_START + AMMO_SLOTS;
    public static final int CAPACITY = 50_000;
    public static final int MAX_RECEIVE = 2_000;
    /** Height of the muzzle above the block's bottom. */
    public static final double MUZZLE_Y = 0.84D;

    public static final int STATUS_SCANNING = 0;
    public static final int STATUS_ENGAGING = 1;
    public static final int STATUS_NO_GUN = 2;
    public static final int STATUS_NO_AMMO = 3;
    public static final int STATUS_NO_POWER = 4;
    public static final int STATUS_REDSTONE = 5;
    public static final int STATUS_RELOADING = 6;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == GUN) {
                gunChanged = true;
            }
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            if (slot == GUN) {
                return TaczCompat.isGun(stack);
            }
            return TurretAmmo.fits(stack, TurretAmmo.ammoFor(getStackInSlot(GUN)));
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == GUN ? 1 : 64;
        }
    };
    private final TycoonEnergyStorage energy = new TycoonEnergyStorage(CAPACITY, MAX_RECEIVE, 0, this::setChanged);
    private final IItemHandler automation = new Automation();
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> automation);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final ComparatorOutput comparator = new ComparatorOutput();

    @Nullable
    private UUID owner;
    private String ownerName = "";
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    private int kills;
    private int status = STATUS_NO_GUN;

    // server state
    @Nullable
    private SentryGunner gunner;
    @Nullable
    private LivingEntity target;
    private boolean gunChanged = true;
    private boolean powered;
    private int reload;
    private int search;
    private int retarget;
    private float yaw;
    private float pitch;

    // client state (rendering)
    private int clientTarget = -1;
    private boolean clientActive;
    private ItemStack clientGun = ItemStack.EMPTY;
    public float renderYaw;
    public float renderPitch = 20.0F;
    public float prevRenderYaw;
    public float prevRenderPitch = 20.0F;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0x7FFF;
                case 1 -> energy.getEnergyStored() >> 15;
                case 2 -> status;
                case 3 -> Math.min(Short.MAX_VALUE, kills);
                case 4 -> Math.min(Short.MAX_VALUE, loaded());
                case 5 -> Math.min(Short.MAX_VALUE, items.getStackInSlot(GUN).isEmpty() ? 0 : EnemyGuns.magazine(items.getStackInSlot(GUN)));
                case 6 -> redstone.ordinal();
                case 7 -> Math.min(Short.MAX_VALUE, (int) Math.round(range()));
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };
    public static final int DATA_COUNT = 8;

    public SentryTurretBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SENTRY_TURRET.get(), pos, state);
        this.renderYaw = this.prevRenderYaw = state.hasProperty(SentryTurretBlock.FACING) ? state.getValue(SentryTurretBlock.FACING).toYRot() : 0.0F;
        this.yaw = this.renderYaw;
    }

    // ------------------------------------------------------------------ accessors

    public ItemStackHandler items() {
        return items;
    }

    public TycoonEnergyStorage energy() {
        return energy;
    }

    public ContainerData data() {
        return data;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwner(UUID id, String name) {
        this.owner = id;
        this.ownerName = name == null ? "" : name;
        setChanged();
    }

    public RedstoneMode redstone() {
        return redstone;
    }

    public void cycleRedstone() {
        redstone = redstone.next();
        setChanged();
    }

    public int kills() {
        return kills;
    }

    public int status() {
        return status;
    }

    @Nullable
    public SentryGunner gunner() {
        return gunner;
    }

    public ItemStack renderGun() {
        return clientGun;
    }

    public static double range() {
        return TycoonConfig.COMMON.turretRange.get();
    }

    private int loaded() {
        ItemStack gun = items.getStackInSlot(GUN);
        if (gun.isEmpty() || !gun.hasTag()) {
            return 0;
        }
        return gun.getTag().getInt("GunCurrentAmmoCount") + (gun.getTag().getBoolean("HasBulletInBarrel") ? 1 : 0);
    }

    /** Comparator level: how full the ammunition slots are. */
    public int comparatorSignal() {
        return ComparatorOutput.of(items, AMMO_START, SLOTS);
    }

    public Vec3 muzzle() {
        return new Vec3(worldPosition.getX() + 0.5D, worldPosition.getY() + MUZZLE_Y, worldPosition.getZ() + 0.5D);
    }

    /** A kill by this turret's gun (called from the death event). */
    public void onKill(LivingEntity victim) {
        kills++;
        setChanged();
        if (owner != null && level != null && level.getServer() != null) {
            var player = level.getServer().getPlayerList().getPlayer(owner);
            if (player != null) {
                com.tacztycoon.advancement.TycoonTrigger.fire(player, "turret_kill", kills);
            }
        }
    }

    // ------------------------------------------------------------------ server

    public static void serverTick(Level level, BlockPos pos, BlockState state, SentryTurretBlockEntity be) {
        be.tick((ServerLevel) level, pos, state);
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState state) {
        comparator.tick(level, pos, state.getBlock(), this::comparatorSignal);
        if ((level.getGameTime() + pos.asLong()) % 5L == 0L) {
            powered = level.hasNeighborSignal(pos);
        }
        ensureGunner(level);
        ItemStack gun = items.getStackInSlot(GUN);
        if (gunner != null && gunner.getMainHandItem() != gun) {
            gunner.setItemSlot(EquipmentSlot.MAINHAND, gun);
            gunChanged = true;
        }
        if (gunChanged) {
            gunChanged = false;
            if (gunner != null && !gun.isEmpty()) {
                EnemyGuns.ready(gunner);
            }
            sync();
        }
        int old = status;
        LivingEntity oldTarget = target;
        work(level, gun);
        if (old != status || oldTarget != target) {
            sync();
        }
    }

    private void work(ServerLevel level, ItemStack gun) {
        if (gun.isEmpty()) {
            status = STATUS_NO_GUN;
            target = null;
            return;
        }
        if (!redstone.allows(powered)) {
            status = STATUS_REDSTONE;
            target = null;
            return;
        }
        int cost = TycoonConfig.COMMON.turretEnergyPerShot.get();
        if (cost > 0 && energy.getEnergyStored() < cost) {
            status = STATUS_NO_POWER;
            target = null;
            return;
        }
        if (reload > 0) {
            status = STATUS_RELOADING;
            if (--reload == 0) {
                finishReload(level, gun);
            }
            return;
        }
        if (loaded() <= 0) {
            if (TurretAmmo.count(items, AMMO_START, SLOTS, TurretAmmo.ammoFor(gun)) <= 0) {
                status = STATUS_NO_AMMO;
                target = null;
                return;
            }
            reload = 30;
            status = STATUS_RELOADING;
            level.playSound(null, worldPosition, ModSounds.TURRET_RELOAD.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            return;
        }
        // find and keep a target
        if (target != null && (!target.isAlive() || !valid(target) || !visible(level, target))) {
            target = null;
        }
        if (--search <= 0 || (target == null && --retarget <= 0)) {
            search = 10;
            retarget = 4;
            LivingEntity best = findTarget(level);
            if (best != null && best != target) {
                if (target == null) {
                    level.playSound(null, worldPosition, ModSounds.TURRET_TARGET.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
                }
                target = best;
            }
        }
        if (target == null) {
            status = STATUS_SCANNING;
            return;
        }
        status = STATUS_ENGAGING;
        // turn towards it (with a little lead), fire when lined up
        Vec3 from = muzzle();
        double dist = from.distanceTo(target.position());
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.55D, 0).add(target.getDeltaMovement().scale(dist / 25.0D));
        Vec3 d = to.subtract(from);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        float wantYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float wantPitch = (float) -(Mth.atan2(d.y, flat) * Mth.RAD_TO_DEG);
        yaw = Mth.approachDegrees(yaw, wantYaw, 24.0F);
        pitch = Mth.approach(pitch, wantPitch, 12.0F);
        if (Math.abs(Mth.degreesDifference(yaw, wantYaw)) > 5.0F || Math.abs(pitch - wantPitch) > 5.0F || gunner == null) {
            return;
        }
        gunner.setYRot(yaw);
        gunner.setYHeadRot(yaw);
        gunner.setXRot(pitch);
        float spread = 0.6F;
        String result = EnemyGuns.shoot(gunner, pitch + (float) level.getRandom().triangle(0.0D, spread),
                yaw + (float) level.getRandom().triangle(0.0D, spread));
        switch (result) {
            case "SUCCESS" -> {
                energy.consume(cost);
                setChanged();
                Vec3 look = Vec3.directionFromRotation(pitch, yaw);
                Vec3 m = from.add(look.scale(0.7D));
                level.sendParticles(ParticleTypes.SMOKE, m.x, m.y, m.z, 2, 0.02, 0.02, 0.02, 0.01);
                level.sendParticles(ParticleTypes.SMALL_FLAME, m.x, m.y, m.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
            case "NO_AMMO" -> {
                CompoundTag tag = gun.getOrCreateTag();
                tag.putInt("GunCurrentAmmoCount", 0);
                tag.putBoolean("HasBulletInBarrel", false);
            }
            case "NEED_BOLT" -> EnemyGuns.bolt(gunner);
            case "NOT_DRAW", "NOT_GUN", "ERROR" -> {
                EnemyGuns.ready(gunner);
                search = 20;
            }
            default -> {
                // cooling down, drawing, bolting: try again next tick
            }
        }
    }

    private void finishReload(ServerLevel level, ItemStack gun) {
        int mag = EnemyGuns.magazine(gun);
        int have = loaded();
        int took = TurretAmmo.take(items, AMMO_START, SLOTS, TurretAmmo.ammoFor(gun), Math.max(0, mag + 1 - have));
        int total = have + took;
        if (total > 0) {
            CompoundTag tag = gun.getOrCreateTag();
            tag.putBoolean("HasBulletInBarrel", true);
            tag.putInt("GunCurrentAmmoCount", total - 1);
            setChanged();
            if (gunner != null) {
                EnemyGuns.ready(gunner);
            }
        }
    }

    private boolean valid(LivingEntity e) {
        if (e instanceof Player || e instanceof SentryGunner || !(e instanceof net.minecraft.world.entity.monster.Enemy) || e.isInvisible()) {
            return false;
        }
        // a Dusk Legion shadow is a player's own (a bound zombie is still a zombie to look at)
        if (e.getPersistentData().contains("dusklegion_shadow")) {
            return false;
        }
        if (e instanceof NeutralMob n && !n.isAngry()) {
            return false;
        }
        double r = range();
        return e.distanceToSqr(muzzle()) <= r * r;
    }

    private boolean visible(Level level, LivingEntity e) {
        Vec3 from = muzzle();
        Vec3 to = e.position().add(0, e.getBbHeight() * 0.55D, 0);
        // start just outside the turret's own block
        Vec3 dir = to.subtract(from).normalize();
        HitResult hit = level.clip(new ClipContext(from.add(dir.scale(0.45D)), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, gunner));
        return hit.getType() == HitResult.Type.MISS;
    }

    @Nullable
    private LivingEntity findTarget(Level level) {
        double r = range();
        AABB box = new AABB(worldPosition).inflate(r);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        Vec3 m = muzzle();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::valid)) {
            double dsq = e.distanceToSqr(m);
            if (dsq < bestDist && visible(level, e)) {
                best = e;
                bestDist = dsq;
            }
        }
        return best;
    }

    private void ensureGunner(ServerLevel level) {
        if (gunner != null && gunner.isAlive() && !gunner.isRemoved()) {
            return;
        }
        SentryGunner g = new SentryGunner(ModEntities.SENTRY_GUNNER.get(), level);
        Vec3 m = muzzle();
        g.moveTo(m.x, m.y - 0.1D, m.z, yaw, pitch);
        g.bind(worldPosition);
        if (level.addFreshEntity(g)) {
            gunner = g;
            gunChanged = true;
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.0D);
    }

    public void removeGunner() {
        if (gunner != null) {
            gunner.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            gunner.discard();
            gunner = null;
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                Block.popResource(level, pos, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    // ------------------------------------------------------------------ client

    public static void clientTick(Level level, BlockPos pos, BlockState state, SentryTurretBlockEntity be) {
        be.prevRenderYaw = be.renderYaw;
        be.prevRenderPitch = be.renderPitch;
        Entity t = be.clientTarget >= 0 ? level.getEntity(be.clientTarget) : null;
        if (t != null && t.isAlive()) {
            Vec3 from = be.muzzle();
            Vec3 d = t.position().add(0, t.getBbHeight() * 0.55D, 0).subtract(from);
            double flat = Math.sqrt(d.x * d.x + d.z * d.z);
            float wantYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
            float wantPitch = (float) -(Mth.atan2(d.y, flat) * Mth.RAD_TO_DEG);
            be.renderYaw = Mth.approachDegrees(be.renderYaw, wantYaw, 24.0F);
            be.renderPitch = Mth.approach(be.renderPitch, wantPitch, 12.0F);
        } else if (be.clientActive) {
            // slow sweep while scanning
            be.renderYaw += 1.2F;
            be.renderPitch = Mth.approach(be.renderPitch, 0.0F, 2.0F);
        } else {
            be.renderPitch = Mth.approach(be.renderPitch, 20.0F, 2.0F);
        }
        if (be.renderYaw - be.prevRenderYaw > 180.0F) {
            be.prevRenderYaw += 360.0F;
        } else if (be.renderYaw - be.prevRenderYaw < -180.0F) {
            be.prevRenderYaw -= 360.0F;
        }
    }

    private void writeClient(CompoundTag tag) {
        tag.put("Gun", items.getStackInSlot(GUN).save(new CompoundTag()));
        tag.putInt("Target", target == null ? -1 : target.getId());
        tag.putBoolean("Active", status == STATUS_SCANNING || status == STATUS_ENGAGING || status == STATUS_RELOADING);
    }

    private void readClient(CompoundTag tag) {
        clientGun = ItemStack.of(tag.getCompound("Gun"));
        clientTarget = tag.getInt("Target");
        clientActive = tag.getBoolean("Active");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeClient(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClient(tag);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) {
            readClient(pkt.getTag());
        }
    }

    // ------------------------------------------------------------------ menu, caps, save

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.tacztycoon.sentry_turret");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SentryTurretMenu(id, inventory, this, data);
    }

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemCap.cast();
        }
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCap = LazyOptional.of(() -> automation);
        energyCap = LazyOptional.of(() -> energy);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            removeGunner();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putByte("Redstone", (byte) redstone.ordinal());
        tag.putInt("Kills", kills);
        tag.putInt("Status", status);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            items.deserializeNBT(tag.getCompound("Items"));
        }
        energy.setEnergy(tag.getInt("Energy"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        redstone = RedstoneMode.byId(tag.getByte("Redstone"));
        kills = tag.getInt("Kills");
        gunChanged = true;
    }

    /** Hoppers and pipes: a gun into slot 0 when it is empty, ammunition into the rest; spent ammo boxes come out. */
    private final class Automation implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            return items.insertItem(slot, stack, simulate);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < AMMO_START) {
                return ItemStack.EMPTY;
            }
            ItemStack s = items.getStackInSlot(slot);
            boolean spentBox = TurretAmmo.isBox(s) && (!s.hasTag() || s.getTag().getInt("AmmoCount") <= 0)
                    && !(s.hasTag() && (s.getTag().getBoolean("Creative") || s.getTag().getBoolean("AllTypeCreative")));
            boolean wrongAmmo = !items.getStackInSlot(GUN).isEmpty() && !TurretAmmo.fits(s, TurretAmmo.ammoFor(items.getStackInSlot(GUN)));
            return spentBox || wrongAmmo ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return items.isItemValid(slot, stack);
        }
    }
}
