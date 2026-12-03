package com.tacztycoon.entity.enemy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Undead with guns. Zombie-based (undead, burn-proof helmets, zombie sounds and walk) but they keep their distance
 * and shoot TaCZ guns; at point-blank range they club you. They don't hurt each other.
 */
public class TycoonEnemy extends Zombie {
    private final EnemyKind kind;
    private boolean drawn;
    @Nullable
    private UUID wave;
    private int shots;
    private int summonCooldown = 200;
    @Nullable
    private final ServerBossEvent bossBar;

    public TycoonEnemy(EntityType<? extends Zombie> type, Level level, EnemyKind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.isBoss() ? 80 : 8 + (int) (kind.bounty / 6);
        this.bossBar = kind.isBoss()
                ? (ServerBossEvent) new ServerBossEvent(Component.translatable("entity.tacztycoon." + kind.id),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true)
                : null;
        this.setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder attributes(EnemyKind kind) {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.ARMOR_TOUGHNESS, kind.isBoss() ? 6.0D : kind == EnemyKind.JUGGERNAUT ? 4.0D : 0.0D)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.ATTACK_DAMAGE, kind.meleeDamage)
                .add(Attributes.FOLLOW_RANGE, Math.max(40.0D, kind.maxRange + 16.0D))
                .add(Attributes.KNOCKBACK_RESISTANCE, kind.knockbackResist)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0D);
    }

    public EnemyKind kind() {
        return kind;
    }

    // ------------------------------------------------------------------------------------------------ goals
    @Override
    protected void addBehaviourGoals() {
        this.goalSelector.addGoal(2, new GunAttackGoal(this));
        this.goalSelector.addGoal(3, new ZombieAttackGoal(this, 1.0D, false) {
            @Override
            public boolean canUse() {
                return !TycoonEnemy.this.hasGun() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new MoveThroughVillageGoal(this, 1.0D, true, 4, this::canBreakDoors));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, TycoonEnemy.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    public boolean hasGun() {
        return drawn && EnemyGuns.isGun(getMainHandItem());
    }

    /** Re-draws the gun in TaCZ's shooter state (after loading, reloading or a swap). */
    public void redraw() {
        drawn = EnemyGuns.isGun(getMainHandItem()) && EnemyGuns.ready(this);
    }

    /** Wider aim error at long range and for wave mobs in later waves it shrinks a little. */
    public float spreadFactor() {
        return 1.0F;
    }

    public void onShot() {
        shots++;
        if (shots == 1 && TycoonConfig.COMMON.logEnemyShots.get()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon enemy fired: {} with {} at {}", kind.id,
                    TaczCompat.gunId(getMainHandItem()), getTarget() == null ? "?" : getTarget().getType().getDescriptionId());
        }
    }

    public int shots() {
        return shots;
    }

    // ------------------------------------------------------------------------------------------------ waves
    @Nullable
    public UUID wave() {
        return wave;
    }

    public void setWave(@Nullable UUID wave) {
        this.wave = wave;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (wave != null) {
            tag.putUUID("TycoonWave", wave);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        wave = tag.hasUUID("TycoonWave") ? tag.getUUID("TycoonWave") : null;
        if (bossBar != null && hasCustomName()) {
            bossBar.setName(getDisplayName());
        }
    }

    // ------------------------------------------------------------------------------------------------ spawning
    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        // never a baby, never a chicken jockey
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, new Zombie.ZombieGroupData(false, false), tag);
        setBaby(false);
        setCanPickUpLoot(false);
        if (getVehicle() != null) {
            stopRiding();
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setItemSlot(slot, ItemStack.EMPTY);
        }
        arm(level.getRandom());
        return out;
    }

    /** Gun and gear for this kind. */
    public void arm(RandomSource random) {
        ResourceLocation gun = EnemyGuns.usable() ? EnemyGuns.pick(kind.guns, random) : null;
        ItemStack stack = gun == null ? ItemStack.EMPTY : EnemyGuns.gunStack(gun);
        if (stack.isEmpty()) {
            stack = new ItemStack(kind == EnemyKind.JUGGERNAUT || kind.isBoss() ? Items.IRON_AXE : Items.IRON_SWORD);
        }
        setItemSlot(EquipmentSlot.MAINHAND, stack);
        float gunDrop = (float) (double) TycoonConfig.COMMON.enemyGunDropChance.get();
        setDropChance(EquipmentSlot.MAINHAND, kind.isBoss() ? Math.min(1.0F, gunDrop * 8.0F) : gunDrop);
        switch (kind) {
            case GUNNER -> {
                if (random.nextFloat() < 0.5F) {
                    gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.LEATHER_HELMET);
                }
                if (random.nextFloat() < 0.3F) {
                    gear(EquipmentSlot.CHEST, "minecraft:leather_chestplate", Items.LEATHER_CHESTPLATE);
                }
            }
            case SOLDIER, FROST_RAIDER -> {
                gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.IRON_HELMET);
                gear(EquipmentSlot.CHEST, "tacztycoon:tactical_vest", Items.CHAINMAIL_CHESTPLATE);
            }
            case JUGGERNAUT, WARLORD -> {
                gear(EquipmentSlot.HEAD, "tacztycoon:heavy_tactical_helmet", Items.NETHERITE_HELMET);
                gear(EquipmentSlot.CHEST, "tacztycoon:heavy_tactical_vest", Items.NETHERITE_CHESTPLATE);
                if (kind == EnemyKind.JUGGERNAUT) {
                    gear(EquipmentSlot.LEGS, "tacztycoon:heavy_tactical_leggings", Items.CHAINMAIL_LEGGINGS);
                    gear(EquipmentSlot.FEET, "tacztycoon:heavy_tactical_boots", Items.CHAINMAIL_BOOTS);
                }
            }
            case BLAZE_TROOPER -> gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.GOLDEN_HELMET);
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            setDropChance(slot, 0.03F);
        }
        drawn = false;
    }

    private void gear(EquipmentSlot slot, String id, Item fallback) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        setItemSlot(slot, new ItemStack(item == null || item == Items.AIR ? fallback : item));
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        // arm() does it
    }

    public static boolean checkSpawn(EnemyKind kind, EntityType<? extends Monster> type, ServerLevelAccessor level,
                                     MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if (!TycoonConfig.COMMON.enemyNaturalSpawns.get()) {
                return false;
            }
            long day = level.getLevel().getDayTime() / 24000L;
            if (day < kind.minDay) {
                return false;
            }
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    // ------------------------------------------------------------------------------------------------ behaviour
    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    public void setBaby(boolean baby) {
        super.setBaby(false);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.89F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return wave == null && !kind.isBoss() && super.removeWhenFarAway(distance);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            return;
        }
        // arm (summoned with NBT, so finalizeSpawn didn't run) and draw; retry now and then if TaCZ wasn't ready
        if (!drawn && (tickCount == 3 || tickCount % 60 == 0)) {
            if (getMainHandItem().isEmpty()) {
                arm(getRandom());
            }
            redraw();
        }
        if (kind == EnemyKind.BLAZE_TROOPER && tickCount % 4 == 0 && level() instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, getX(), getY() + getBbHeight() * 0.6D, getZ(),
                    1, 0.25D, 0.4D, 0.25D, 0.01D);
        }
        if (kind == EnemyKind.FROST_RAIDER && tickCount % 6 == 0 && level() instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() * 0.6D, getZ(),
                    1, 0.3D, 0.4D, 0.3D, 0.0D);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (bossBar != null) {
            bossBar.setProgress(getHealth() / getMaxHealth());
            // the Warlord calls up gunners now and then
            LivingEntity target = getTarget();
            if (target != null && --summonCooldown <= 0 && level() instanceof ServerLevel sl) {
                summonCooldown = 300 + getRandom().nextInt(200);
                callReinforcements(sl, getHealth() < getMaxHealth() * 0.5F ? 3 : 2);
            }
        }
    }

    private void callReinforcements(ServerLevel level, int count) {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.5F, 0.7F);
        for (int i = 0; i < count; i++) {
            double a = getRandom().nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(getX() + Math.cos(a) * 4);
            int z = (int) Math.floor(getZ() + Math.sin(a) * 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - getY()) > 6) {
                y = (int) Math.floor(getY());
            }
            EntityType<? extends TycoonEnemy> type = com.tacztycoon.registry.ModEntities.enemy(
                    getRandom().nextBoolean() ? EnemyKind.GUNNER : EnemyKind.SOLDIER);
            TycoonEnemy minion = type.create(level);
            if (minion == null) {
                continue;
            }
            minion.moveTo(x + 0.5, y, z + 0.5, getYRot(), 0);
            if (!level.noCollision(minion)) {
                continue;
            }
            minion.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            minion.setWave(wave);
            minion.setTarget(getTarget());
            level.addFreshEntityWithPassengers(minion);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, x + 0.5, y + 1, z + 0.5, 20, 0.3, 0.6, 0.3, 0.02);
            if (wave != null) {
                com.tacztycoon.wave.WaveManager.adopt(minion);
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bossBar != null) {
            bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bossBar != null) {
            bossBar.removePlayer(player);
        }
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (bossBar != null) {
            bossBar.setName(getDisplayName());
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            onHit(living);
        }
        return hit;
    }

    /** Elemental troopers' hits burn or chill (bullets go through EnemyEvents). */
    public void onHit(LivingEntity target) {
        if (kind == EnemyKind.BLAZE_TROOPER) {
            target.setSecondsOnFire(3);
        } else if (kind == EnemyKind.FROST_RAIDER) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 60));
        } else if (kind.isBoss()) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), this);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        // some of the rounds it was carrying
        ResourceLocation gun = TaczCompat.gunId(getMainHandItem());
        ResourceLocation ammo = gun == null ? null : TaczCompat.ammoOf(gun);
        Item ammoItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
        if (ammo != null && ammoItem != null && ammoItem != Items.AIR && getRandom().nextFloat() < 0.7F + 0.1F * looting) {
            ItemStack rounds = new ItemStack(ammoItem, 3 + getRandom().nextInt(6 + 3 * looting) + (kind.isBoss() ? 30 : 0));
            rounds.getOrCreateTag().putString("AmmoId", ammo.toString());
            spawnAtLocation(rounds);
        }
        if (getRandom().nextFloat() < 0.04F * (1 + looting) || kind.isBoss()) {
            spawnAtLocation(new ItemStack(ModItems.byName(kind.isBoss() ? "cash_brick" : "cash_bundle")));
        }
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    public boolean fireImmune() {
        return kind.fireImmune || super.fireImmune();
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }
}
