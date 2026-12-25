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
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
    private int grenadeCooldown = 100;
    private int abilityCooldown = 120;
    private int shieldCooldown;
    private int unseen;
    /** Ticks this enemy is pinned down and cannot aim (Osmium gun parts). */
    private int suppressed;
    /** Shock trooper arc: ticks of charging left (-1 = not charging) and where it will strike. */
    private int arcCharge = -1;
    @Nullable
    private net.minecraft.world.phys.Vec3 arcSpot;
    private int fadeCooldown;
    @Nullable
    private final ServerBossEvent bossBar;
    /** Where and when (game time) it last saw its target: it moves up there when it loses sight, and searches it after. */
    @Nullable
    private net.minecraft.world.phys.Vec3 lastSeen;
    private long lastSeenTick = -100000L;
    private int unseenTicks;
    private int flushCooldown = 200;
    private int alertCooldown = 40;
    private boolean coverRequest;
    private int coverRequestCooldown;

    public TycoonEnemy(EntityType<? extends Zombie> type, Level level, EnemyKind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.isBoss() ? 80 : 8 + (int) (kind.bounty / 6);
        this.bossBar = kind.isBoss()
                ? (ServerBossEvent) new ServerBossEvent(Component.translatable("entity.tacztycoon." + kind.id),
                kind == EnemyKind.OVERLORD ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true)
                : null;
        this.setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder attributes(EnemyKind kind) {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ARMOR, kind.armor)
                // the heavy kinds also wear heavy tactical armour (armour points, toughness and bullet resistance of its own),
                // so their own armour stays modest: stacked together it used to soak three quarters of every bullet
                .add(Attributes.ARMOR_TOUGHNESS, kind.isBoss() ? 2.0D : 0.0D)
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
        this.goalSelector.addGoal(1, new BreachGoal(this));
        this.goalSelector.addGoal(2, new GunAttackGoal(this));
        this.goalSelector.addGoal(3, new ZombieAttackGoal(this, 1.0D, false) {
            @Override
            public boolean canUse() {
                return !TycoonEnemy.this.hasGun() && super.canUse();
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity enemy, double distToSqr) {
                // no claws through iron bars or fences: the blow needs a clear path
                if (TycoonEnemy.this.level().clip(new net.minecraft.world.level.ClipContext(TycoonEnemy.this.getEyePosition(),
                        enemy.position().add(0, enemy.getBbHeight() * 0.6D, 0), net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, TycoonEnemy.this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    return;
                }
                super.checkAndPerformAttack(enemy, distToSqr);
            }
        });
        this.goalSelector.addGoal(5, new SearchGoal(this));
        this.goalSelector.addGoal(6, new MoveThroughVillageGoal(this, 1.0D, true, 4, this::canBreakDoors));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        // they keep a target in mind for 15 s out of sight (they hide behind cover themselves, and come looking)
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, TycoonEnemy.class).setAlertOthers().setUnseenMemoryTicks(300));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true).setUnseenMemoryTicks(300));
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

    // ------------------------------------------------------------------------------------------------ tactics
    public void sawTarget(LivingEntity target) {
        lastSeen = target.position();
        lastSeenTick = level().getGameTime();
    }

    @Nullable
    public net.minecraft.world.phys.Vec3 lastSeenPos() {
        return lastSeen;
    }

    public long lastSeenTick() {
        return lastSeenTick;
    }

    public void forgetSighting() {
        lastSeen = null;
    }

    /** A squad mate saw the target there: come and help. */
    public void shareSighting(@Nullable net.minecraft.world.phys.Vec3 at, long tick) {
        if (at != null && tick > lastSeenTick) {
            lastSeen = at;
            lastSeenTick = tick;
        }
    }

    /** True once after it was shot at (the gun goal then looks for cover). */
    public boolean consumeCoverRequest() {
        boolean r = coverRequest;
        coverRequest = false;
        return r;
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
            stack = new ItemStack(kind == EnemyKind.JUGGERNAUT || kind == EnemyKind.DEMOLISHER || kind.isBoss() ? Items.IRON_AXE : Items.IRON_SWORD);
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
            case SOLDIER, FROST_RAIDER, SHOCK_TROOPER -> {
                gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.IRON_HELMET);
                gear(EquipmentSlot.CHEST, "tacztycoon:tactical_vest", Items.CHAINMAIL_CHESTPLATE);
            }
            case SOUL_REAPER -> gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.LEATHER_HELMET);
            case JUGGERNAUT, WARLORD, DEMOLISHER, OVERLORD -> {
                gear(EquipmentSlot.HEAD, "tacztycoon:heavy_tactical_helmet", Items.NETHERITE_HELMET);
                gear(EquipmentSlot.CHEST, "tacztycoon:heavy_tactical_vest", Items.NETHERITE_CHESTPLATE);
                // helmet and vest only: a full heavy set (40% bullet resistance on top of the armour) made them bullet sponges
            }
            case BLAZE_TROOPER -> gear(EquipmentSlot.HEAD, "tacztycoon:tactical_helmet", Items.GOLDEN_HELMET);
            case RIOT_GUARD -> {
                gear(EquipmentSlot.HEAD, "tacztycoon:heavy_tactical_helmet", Items.IRON_HELMET);
                gear(EquipmentSlot.CHEST, "tacztycoon:tactical_vest", Items.IRON_CHESTPLATE);
                setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                setDropChance(EquipmentSlot.OFFHAND, 0.0F);
            }
            case COMMISSAR -> gear(EquipmentSlot.CHEST, "tacztycoon:tactical_vest", Items.CHAINMAIL_CHESTPLATE);
            default -> {
            }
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
            int from = TycoonConfig.COMMON.armedUndeadFromDay.get();
            long first = Math.max(from, Math.round(kind.minDay * TycoonConfig.COMMON.enemyDayScale.get()));
            if (day < first) {
                return false;
            }
            int ramp = TycoonConfig.COMMON.armedUndeadRampDays.get();
            if (ramp > 0 && day < from + ramp && random.nextDouble() >= 0.25D + 0.75D * (day - from) / ramp) {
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
        if (tickCount == 2 || tickCount == 40) {
            settleStats();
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
        if (level() instanceof ServerLevel sl && tickCount % 5 == 0) {
            net.minecraft.core.particles.ParticleOptions p = switch (kind) {
                case SHOCK_TROOPER -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
                case SOUL_REAPER -> net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME;
                case OVERLORD -> net.minecraft.core.particles.ParticleTypes.SMOKE;
                default -> null;
            };
            if (p != null) {
                sl.sendParticles(p, getX(), getY() + getBbHeight() * 0.6D, getZ(), 1,
                        0.3D, 0.5D, 0.3D, 0.01D);
            }
        }
        if (kind == EnemyKind.FROST_RAIDER && tickCount % 6 == 0 && level() instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() * 0.6D, getZ(),
                    1, 0.3D, 0.4D, 0.3D, 0.0D);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        if (fadeCooldown > 0) {
            fadeCooldown--;
        }
        if (suppressed > 0) {
            suppressed--;
            if (tickCount % 4 == 0) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, getX(), getEyeY(), getZ(), 2, 0.2, 0.1, 0.2, 0.01);
            }
        }
        if (kind == EnemyKind.FIELD_MEDIC && tickCount % 50 == 0) {
            medic(sl);
        }
        if (kind == EnemyKind.COMMISSAR && tickCount % 40 == 0) {
            rally(sl);
        }
        LivingEntity target = getTarget();
        if (bossBar != null) {
            bossBar.setProgress(getHealth() / getMaxHealth());
            // bosses call up reinforcements now and then (more when wounded)
            if (target != null && --summonCooldown <= 0) {
                boolean overlord = kind == EnemyKind.OVERLORD;
                summonCooldown = (overlord ? 400 : 300) + getRandom().nextInt(200);
                int n = (getHealth() < getMaxHealth() * 0.5F ? 2 : 1) + (overlord ? 1 : 0);
                callReinforcements(sl, n, overlord
                        ? new EnemyKind[]{EnemyKind.SOLDIER, EnemyKind.SOLDIER, EnemyKind.SHOCK_TROOPER, EnemyKind.JUGGERNAUT}
                        : new EnemyKind[]{EnemyKind.GUNNER, EnemyKind.GUNNER, EnemyKind.SOLDIER});
            }
        }
        if (coverRequestCooldown > 0) {
            coverRequestCooldown--;
        }
        if (flushCooldown > 0) {
            flushCooldown--;
        }
        if (target == null || !target.isAlive()) {
            unseen = 0;
            unseenTicks = 0;
            return;
        }
        boolean sees = getSensing().hasLineOfSight(target);
        double dist = distanceTo(target);
        unseenTicks = sees ? 0 : unseenTicks + 1;
        if (TycoonConfig.COMMON.enemyTactics.get() && hasGun()) {
            // it calls the armed undead around it onto what it sees
            if (sees && --alertCooldown <= 0) {
                alertCooldown = 40;
                int called = 0;
                // a Dusk Legion shadow (a bound armed undead) only calls shadows, and the living dead only their own
                boolean shadow = getPersistentData().contains("dusklegion_shadow");
                for (TycoonEnemy ally : sl.getEntitiesOfClass(TycoonEnemy.class, getBoundingBox().inflate(20.0D),
                        e -> e != this && e.isAlive() && e.getTarget() == null && e.hasGun()
                                && e.getPersistentData().contains("dusklegion_shadow") == shadow)) {
                    ally.setTarget(target);
                    ally.shareSighting(target.position(), sl.getGameTime());
                    called++;
                }
                if (called > 0) {
                    Tactics.log("alert", "{} called {} more onto its target", kind.id, called);
                }
            }
            // soldiers lob a frag at the spot their target ducked out of sight, if it stays hidden
            if (kind == EnemyKind.SOLDIER && TycoonConfig.COMMON.enemyFlushGrenades.get() && !sees && unseenTicks >= 50
                    && flushCooldown <= 0 && lastSeen != null && sl.getGameTime() - lastSeenTick < 400L) {
                double d = position().distanceTo(lastSeen);
                if (d > 5.0D && d < 22.0D && Tactics.mayFlush(target, sl.getGameTime())) {
                    flushCooldown = 400 + getRandom().nextInt(200);
                    Tactics.callout(this);
                    throwGrenadeAt(sl, lastSeen, ModItems.byName("frag_grenade"));
                    Tactics.log("flush", "{} threw a frag grenade at {}, where its target went out of sight", kind.id, Tactics.at(lastSeen));
                }
            }
        }
        // grenadiers lob grenades (the Overlord three at once)
        if (kind.grenadier() && --grenadeCooldown <= 0 && sees && dist > 5.0D && dist < 22.0D) {
            grenadeCooldown = (kind == EnemyKind.OVERLORD ? 200 : 110) + getRandom().nextInt(60);
            for (int i = 0; i < (kind == EnemyKind.OVERLORD ? 3 : 1); i++) {
                throwGrenade(sl, target, i);
            }
        }
        // shock troopers charge up for a second (sparks, a crackling ring on the ground where you stood), then discharge
        // an arc into everyone still inside the ring
        if (kind == EnemyKind.SHOCK_TROOPER) {
            if (arcCharge >= 0 && arcSpot != null) {
                if (arcCharge % 2 == 0) {
                    Telegraph.ring(sl, arcSpot, ARC_RADIUS);
                    Telegraph.ring(sl, arcSpot, ARC_RADIUS * 0.5D, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK);
                }
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0D, getZ(), 3, 0.4, 0.6, 0.4, 0.05);
                if (--arcCharge < 0) {
                    arc(sl, arcSpot);
                    arcSpot = null;
                }
            } else if (--abilityCooldown <= 0 && sees && dist < 14.0D) {
                abilityCooldown = 160 + getRandom().nextInt(80);
                arcCharge = 24;
                arcSpot = target.position();
                sl.playSound(null, getX(), getEyeY(), getZ(), com.tacztycoon.registry.ModSounds.ENEMY_AIM.get(), SoundSource.HOSTILE, 1.5F, 0.6F);
            }
        }
        // the Overlord raises a shield when badly hurt
        if (kind == EnemyKind.OVERLORD && --shieldCooldown <= 0 && getHealth() < getMaxHealth() * 0.5F) {
            shieldCooldown = 500;
            addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 0));
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT, getX(), getY() + 1.5, getZ(), 60, 1.0, 1.2, 1.0, 0.2);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
    }

    /** Lobs a grenade at a spot (a frag at the corner its target hid behind). */
    private void throwGrenadeAt(ServerLevel level, net.minecraft.world.phys.Vec3 at, net.minecraft.world.item.Item item) {
        com.tacztycoon.entity.GrenadeEntity g = new com.tacztycoon.entity.GrenadeEntity(level, this);
        g.setItem(new ItemStack(item));
        double dx = at.x - getX();
        double dz = at.z - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        double dy = at.y - g.getY() + flat * 0.25D;
        g.shoot(dx, dy, dz, (float) Math.min(1.4D, 0.55D + flat * 0.045D), 2.0F);
        level.addFreshEntity(g);
        swing(net.minecraft.world.InteractionHand.OFF_HAND);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    private void throwGrenade(ServerLevel level, LivingEntity target, int i) {
        String[] kinds = {"frag_grenade", "shock_grenade", "cryo_grenade", "incendiary_grenade"};
        String which = kind == EnemyKind.OVERLORD ? kinds[(i + getRandom().nextInt(4)) % 4] : kinds[getRandom().nextInt(3)];
        net.minecraft.world.item.Item item = ModItems.byName(which);
        com.tacztycoon.entity.GrenadeEntity g = new com.tacztycoon.entity.GrenadeEntity(level, this);
        g.setItem(new ItemStack(item));
        double dx = target.getX() - getX() + (i == 0 ? 0 : getRandom().triangle(0, 3.0));
        double dz = target.getZ() - getZ() + (i == 0 ? 0 : getRandom().triangle(0, 3.0));
        double flat = Math.sqrt(dx * dx + dz * dz);
        double dy = target.getY() - g.getY() + flat * 0.25D;
        g.shoot(dx, dy, dz, (float) Math.min(1.4D, 0.55D + flat * 0.045D), 4.0F);
        level.addFreshEntity(g);
        swing(net.minecraft.world.InteractionHand.OFF_HAND);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    private static final double ARC_RADIUS = 3.0D;

    /** Pins this enemy down: it loses its aim and cannot start a new one for a while. */
    public void suppress(int ticks) {
        suppressed = Math.max(suppressed, ticks);
    }

    public int suppressed() {
        return suppressed;
    }

    private void arc(ServerLevel level, net.minecraft.world.phys.Vec3 spot) {
        level.playSound(null, spot.x, spot.y, spot.z, com.tacztycoon.registry.ModSounds.SHOCK_ZAP.get(), SoundSource.HOSTILE, 1.2F, 1.0F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(spot, spot).inflate(ARC_RADIUS, 2.0D, ARC_RADIUS),
                x -> x.isAlive() && !(x instanceof TycoonEnemy)
                        && (x.getX() - spot.x) * (x.getX() - spot.x) + (x.getZ() - spot.z) * (x.getZ() - spot.z) <= ARC_RADIUS * ARC_RADIUS)) {
            // the arc needs a clear path to each victim: walls, bars and fences stop it
            if (level.clip(new net.minecraft.world.level.ClipContext(getEyePosition(), e.position().add(0, e.getBbHeight() * 0.5D, 0),
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
                    .getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                continue;
            }
            e.hurt(damageSources().indirectMagic(this, this), 3.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2), this);
            // a crackling line from the trooper to each victim
            net.minecraft.world.phys.Vec3 a = getEyePosition();
            net.minecraft.world.phys.Vec3 b = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            for (int k = 0; k <= 12; k++) {
                net.minecraft.world.phys.Vec3 p = a.lerp(b, k / 12.0D);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.0);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (kind == EnemyKind.RIOT_GUARD && !level().isClientSide && shieldTurns(source)) {
            amount *= 0.3F;
            if (level() instanceof ServerLevel sl && tickCount - lastClang > 6) {
                lastClang = tickCount;
                sl.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0F, 0.9F + getRandom().nextFloat() * 0.2F);
                net.minecraft.world.phys.Vec3 f = getLookAngle();
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, getX() + f.x * 0.6D, getY() + 1.2D, getZ() + f.z * 0.6D,
                        4, 0.2D, 0.3D, 0.2D, 0.1D);
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            if (coverRequestCooldown <= 0 && source.getEntity() instanceof LivingEntity attacker && attacker == getTarget()
                    && getRandom().nextDouble() < TycoonConfig.COMMON.enemyCoverChance.get() * kind.coverFactor()) {
                coverRequest = true;
                coverRequestCooldown = 100;
            }
            if (kind == EnemyKind.SOUL_REAPER && fadeCooldown <= 0) {
                fadeCooldown = 300;
                addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 50, 0, false, false));
                playSound(com.tacztycoon.registry.ModSounds.SOUL_WAIL.get(), 1.5F, 1.0F);
            }
        }
        return hurt;
    }

    private int lastClang;

    /** A riot guard's shield turns what comes at its front: not blasts, fire, magic or anything from the side or behind. */
    private boolean shieldTurns(DamageSource source) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) || !getOffhandItem().is(Items.SHIELD)) {
            return false;
        }
        net.minecraft.world.phys.Vec3 from = source.getSourcePosition();
        if (from == null && source.getEntity() != null) {
            from = source.getEntity().position();
        }
        if (from == null) {
            return false;
        }
        net.minecraft.world.phys.Vec3 to = new net.minecraft.world.phys.Vec3(from.x - getX(), 0.0D, from.z - getZ());
        if (to.lengthSqr() < 1.0E-4D) {
            return false;
        }
        float yaw = yBodyRot * ((float) Math.PI / 180F);
        net.minecraft.world.phys.Vec3 facing = new net.minecraft.world.phys.Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        return to.normalize().dot(facing) > 0.45D;    // within about 63 degrees of straight ahead
    }

    /** A field medic mends the most badly hurt of the armed dead near it. */
    private void medic(ServerLevel sl) {
        TycoonEnemy worst = null;
        boolean shadow = getPersistentData().contains("dusklegion_shadow");
        for (TycoonEnemy ally : sl.getEntitiesOfClass(TycoonEnemy.class, getBoundingBox().inflate(10.0D),
                e -> e.isAlive() && e.getHealth() < e.getMaxHealth() * 0.85F && !e.kind.isBoss()
                        && e.getPersistentData().contains("dusklegion_shadow") == shadow)) {
            if (worst == null || ally.getHealth() / ally.getMaxHealth() < worst.getHealth() / worst.getMaxHealth()) {
                worst = ally;
            }
        }
        if (worst == null) {
            return;
        }
        worst.heal(worst == this ? 3.0F : 7.0F);
        net.minecraft.world.phys.Vec3 a = getEyePosition();
        net.minecraft.world.phys.Vec3 b = worst.position().add(0.0D, worst.getBbHeight() * 0.6D, 0.0D);
        for (int i = 0; i <= 8; i++) {
            net.minecraft.world.phys.Vec3 p = a.lerp(b, i / 8.0D);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, b.x, b.y + 0.6D, b.z, 2, 0.3D, 0.2D, 0.3D, 0.0D);
        sl.playSound(null, worst.getX(), worst.getY(), worst.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.HOSTILE, 0.7F, 1.6F);
        swing(net.minecraft.world.InteractionHand.OFF_HAND);
    }

    /** A commissar drives the armed dead near it on. */
    private void rally(ServerLevel sl) {
        boolean shadow = getPersistentData().contains("dusklegion_shadow");
        for (TycoonEnemy ally : sl.getEntitiesOfClass(TycoonEnemy.class, getBoundingBox().inflate(12.0D),
                e -> e != this && e.isAlive() && !e.kind.isBoss() && e.getPersistentData().contains("dusklegion_shadow") == shadow)) {
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0, true, false));
        }
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, getX(), getY() + getBbHeight() + 0.3D, getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
    }

    @Override
    public void die(DamageSource source) {
        if (kind == EnemyKind.COMMISSAR && level() instanceof ServerLevel sl) {
            // its squad falters
            boolean shadow = getPersistentData().contains("dusklegion_shadow");
            for (TycoonEnemy ally : sl.getEntitiesOfClass(TycoonEnemy.class, getBoundingBox().inflate(14.0D),
                    e -> e != this && e.isAlive() && !e.kind.isBoss() && e.getPersistentData().contains("dusklegion_shadow") == shadow)) {
                ally.removeEffect(MobEffects.MOVEMENT_SPEED);
                ally.removeEffect(MobEffects.DAMAGE_BOOST);
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
                ally.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
                ally.suppressed = Math.max(ally.suppressed, 60);
            }
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.RAID_HORN.get(), SoundSource.HOSTILE, 0.6F, 0.6F);
        }
        super.die(source);
    }

    /** Our own stat modifiers (wave and horde growth); anything else on these attributes came from another mod. */
    public static final UUID WAVE_BOOST = UUID.fromString("8d3b8c2e-6f0b-4a8e-9a55-3c1f7b0e2a11");
    public static final UUID LEVEL_BOOST = UUID.fromString("2f6c1a90-4b7e-4d3c-8e21-7a5d9c3b1e44");
    private static final java.util.concurrent.atomic.AtomicInteger STRIP_LOGS = new java.util.concurrent.atomic.AtomicInteger();
    private static final net.minecraft.world.entity.ai.attributes.Attribute[] SCALED = {Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE,
            Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS};

    /**
     * Keeps the armed undead on this mod's own difficulty curve: other mods' time-based stat bonuses (Improved Mobs and the
     * like) are taken off, and armed undead outside a wave grow a little with each horde night that has passed instead.
     */
    private void settleStats() {
        boolean wasFull = getHealth() >= getMaxHealth() - 0.01F;
        if (TycoonConfig.COMMON.resetOtherModScaling.get()) {
            // keep ours, the worn armour's and held weapon's, and active potion effects'; the rest is other mods' scaling
            java.util.Set<UUID> keep = new java.util.HashSet<>();
            keep.add(WAVE_BOOST);
            keep.add(LEVEL_BOOST);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                getItemBySlot(slot).getAttributeModifiers(slot).values().forEach(m -> keep.add(m.getId()));
            }
            for (MobEffectInstance effect : getActiveEffects()) {
                effect.getEffect().getAttributeModifiers().values().forEach(m -> keep.add(m.getId()));
            }
            int removed = 0;
            for (net.minecraft.world.entity.ai.attributes.Attribute attr : SCALED) {
                net.minecraft.world.entity.ai.attributes.AttributeInstance inst = getAttribute(attr);
                if (inst == null) {
                    continue;
                }
                for (AttributeModifier mod : new java.util.ArrayList<>(inst.getModifiers())) {
                    if (!keep.contains(mod.getId())) {
                        inst.removeModifier(mod.getId());
                        removed++;
                    }
                }
            }
            if (removed > 0 && (TycoonConfig.COMMON.logEnemyShots.get() || STRIP_LOGS.getAndIncrement() < 3)) {
                com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: took {} stat bonuses from other mods off a {} ({} max health now)",
                        removed, kind.id, getMaxHealth());
            }
        }
        net.minecraft.world.entity.ai.attributes.AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && wave == null && hp.getModifier(LEVEL_BOOST) == null && hp.getModifier(WAVE_BOOST) == null) {
            double grow = com.tacztycoon.wave.WaveManager.levelBoost(level().getDayTime() / 24000L);
            if (grow > 0) {
                hp.addPermanentModifier(new AttributeModifier(LEVEL_BOOST, "Horde level", grow, AttributeModifier.Operation.MULTIPLY_BASE));
            }
        }
        if (wasFull || getHealth() > getMaxHealth()) {
            setHealth(getMaxHealth());
        }
    }

    private void callReinforcements(ServerLevel level, int count, EnemyKind[] kinds) {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.5F, 0.7F);
        for (int i = 0; i < count; i++) {
            double a = getRandom().nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(getX() + Math.cos(a) * 4);
            int z = (int) Math.floor(getZ() + Math.sin(a) * 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - getY()) > 6) {
                y = (int) Math.floor(getY());
            }
            EntityType<? extends TycoonEnemy> type = com.tacztycoon.registry.ModEntities.enemy(kinds[getRandom().nextInt(kinds.length)]);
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
            onHit(living, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        return hit;
    }

    /** Elemental troopers' hits burn or chill (bullets go through EnemyEvents). */
    public void onHit(LivingEntity target, float damage) {
        if (kind == EnemyKind.SHOCK_TROOPER) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), this);
        } else if (kind == EnemyKind.SOUL_REAPER) {
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), this);
            heal(damage * 0.5F);
        } else if (kind == EnemyKind.BLAZE_TROOPER) {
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
