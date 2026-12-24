package com.dusklegion.beast;

import com.dusklegion.registry.DLEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.List;

/**
 * One of a gate's beasts. Each kind fights in its own way ({@link BeastKind.Skill}), and every trick it has is shown
 * before it lands: a bolt is aimed along a thin line for a moment before it flies, a breath is drawn, a charge is wound
 * up, a roar gathers frost round it. Step out of the line, break its sight, get out of the ring.
 */
public class GateBeast extends Monster implements GeoEntity {
    /** 0 nothing, 1 winding up a trick (its cast pose), 2 breathing or charging. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(GateBeast.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("death");
    private static final RawAnimation ATTACK = RawAnimation.begin().then("attack", Animation.LoopType.PLAY_ONCE);
    private static final RawAnimation CAST_LOOP = RawAnimation.begin().thenLoop("cast");
    private static final RawAnimation ATTACK_LOOP = RawAnimation.begin().thenLoop("attack");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Set during construction (registerGoals runs inside the super constructor): no initialiser, on purpose. */
    private BeastKind kind;
    private boolean calledUp;

    public GateBeast(EntityType<? extends GateBeast> type, Level level) {
        super(type, level);
        BeastKind k = kind();
        if (k.move == BeastKind.Move.FLY) {
            this.moveControl = new FlyingMoveControl(this, 20, true);
            this.navigation = new FlyingPathNavigation(this, level);
            ((FlyingPathNavigation) this.navigation).setCanOpenDoors(false);
            ((FlyingPathNavigation) this.navigation).setCanFloat(true);
            this.setNoGravity(true);
        }
        this.xpReward = 5 + (int) (k.health / 6.0D);
    }

    public BeastKind kind() {
        if (kind == null) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(getType());
            BeastKind k = key == null ? null : BeastKind.byId(key.getPath());
            kind = k == null ? BeastKind.BONE_THRALL : k;
        }
        return kind;
    }

    public static AttributeSupplier.Builder attributes(BeastKind k) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, k.health).add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.MOVEMENT_SPEED, k.speed).add(Attributes.FLYING_SPEED, k.speed * 1.6D).add(Attributes.ARMOR, k.armor)
                .add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.KNOCKBACK_RESISTANCE, k.width >= 1.0F ? 0.6D : 0.1D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTION, 0);
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    void setAction(int a) {
        this.entityData.set(ACTION, a);
    }

    @Override
    protected void registerGoals() {
        BeastKind k = kind();
        if (k.move == BeastKind.Move.GROUND) {
            this.goalSelector.addGoal(0, new FloatGoal(this));
        }
        this.goalSelector.addGoal(2, new FightGoal(this));
        this.goalSelector.addGoal(6, k.move == BeastKind.Move.FLY ? new WaterAvoidingRandomFlyingGoal(this, 0.8D)
                : new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, GateBeast.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ------------------------------------------------------------------------------------------------------------- body

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return kind().move != BeastKind.Move.FLY && super.causeFallDamage(dist, mult, src);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (kind().move != BeastKind.Move.FLY) {
            super.checkFallDamage(y, onGround, state, pos);
        }
    }

    @Override
    public MobType getMobType() {
        return switch (kind()) {
            case GRAVE_WRAITH, CRYPT_WARDEN, BONE_THRALL, ROTTING_DEAD, BLOOD_NOBLE -> MobType.UNDEAD;
            case HIVE_WASP, DEEP_CRAWLER -> MobType.ARTHROPOD;
            default -> MobType.UNDEFINED;
        };
    }

    @Override
    public boolean fireImmune() {
        return kind() == BeastKind.EMBER_FIEND || kind() == BeastKind.CINDER_DRAKE || super.fireImmune();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return kind().ambient;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return kind().hurt;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return kind().death;
    }

    @Override
    protected float getSoundVolume() {
        return kind().width >= 1.0F ? 1.2F : 0.8F;
    }

    @Override
    public float getVoicePitch() {
        float base = kind().height < 1.0F ? 1.35F : kind().height > 2.3F ? 0.75F : 1.0F;
        return base + (this.random.nextFloat() - 0.5F) * 0.15F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            ambientParticles();
        }
    }

    private void ambientParticles() {
        if (this.random.nextInt(4) != 0 || isDeadOrDying()) {
            return;
        }
        ParticleOptions p = switch (kind()) {
            case EMBER_FIEND, CINDER_DRAKE -> ParticleTypes.SMALL_FLAME;
            case GRAVE_WRAITH -> ParticleTypes.SOUL;
            case FROST_YETI -> ParticleTypes.SNOWFLAKE;
            case STAR_SPAWN -> ParticleTypes.REVERSE_PORTAL;
            case GATE_OOZE -> ParticleTypes.ITEM_SLIME;
            case WATCHER_DRONE, IRON_STRIDER -> action() > 0 ? ParticleTypes.ELECTRIC_SPARK : null;
            case SHADE_STALKER -> ParticleTypes.SMOKE;
            case HOLLOW_CULTIST, CRYPT_WARDEN -> action() > 0 ? ParticleTypes.WITCH : null;
            default -> null;
        };
        if (p != null) {
            level().addParticle(p, getRandomX(0.5D), getRandomY(), getRandomZ(0.5D), 0.0D, 0.02D, 0.0D);
        }
    }

    // ------------------------------------------------------------------------------------------------------------- blows

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("action", "attack");
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity le) {
            switch (kind()) {
                case GRAVE_WRAITH -> {
                    le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), this);
                    heal(2.0F);
                }
                case GATE_BAT, BLOOD_NOBLE -> heal((float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F);
                case HIVE_WASP -> le.addEffect(new MobEffectInstance(MobEffects.POISON, 70, 0), this);
                case PLAGUE_RAT -> {
                    le.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 0), this);
                    if (this.random.nextInt(3) == 0) {
                        le.addEffect(new MobEffectInstance(MobEffects.POISON, 50, 0), this);
                    }
                }
                case ROTTING_DEAD -> le.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100, 0), this);
                case GATE_OOZE -> le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0), this);
                case EMBER_FIEND -> le.setSecondsOnFire(3);
                case FROST_YETI -> le.setTicksFrozen(Math.min(le.getTicksRequiredToFreeze() + 60, le.getTicksFrozen() + 50));
                case SHADE_STALKER -> le.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0), this);
                default -> {
                }
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        // a knight takes blows from the front on its shield, now and then
        if (kind() == BeastKind.GATE_KNIGHT && action() == 0 && src.getDirectEntity() != null && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
            Vec3 to = src.getDirectEntity().position().subtract(position()).normalize();
            Vec3 face = Vec3.directionFromRotation(0.0F, this.yBodyRot);
            if (to.x * face.x + to.z * face.z > 0.4D && this.random.nextFloat() < 0.5F) {
                amount *= 0.35F;
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
            }
        }
        boolean r = super.hurt(src, amount);
        // the warden calls up its thralls when it is half gone, once
        if (r && !level().isClientSide && kind() == BeastKind.CRYPT_WARDEN && !calledUp && getHealth() < getMaxHealth() * 0.5F && isAlive()) {
            calledUp = true;
            callUp((ServerLevel) level(), BeastKind.BONE_THRALL, 2);
        }
        if (r && !level().isClientSide && kind() == BeastKind.HIVE_WASP && !calledUp && isAlive() && this.random.nextInt(4) == 0) {
            calledUp = true;
            callUp((ServerLevel) level(), BeastKind.HIVE_WASP, 1);
        }
        return r;
    }

    private void callUp(ServerLevel level, BeastKind what, int n) {
        EntityType<?> type = DLEntities.BEASTS.get(what).get();
        for (int i = 0; i < n; i++) {
            Entity e = type.create(level);
            if (!(e instanceof Mob m)) {
                continue;
            }
            double ang = this.random.nextDouble() * Math.PI * 2.0D;
            Vec3 at = position().add(Math.cos(ang) * 1.8D, 0.0D, Math.sin(ang) * 1.8D);
            BlockPos bp = BlockPos.containing(at);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                at = position();
            }
            m.moveTo(at.x, at.y, at.z, this.random.nextFloat() * 360.0F, 0.0F);
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(bp), MobSpawnType.MOB_SUMMONED, null, null);
            m.setTarget(getTarget());
            level.addFreshEntity(m);
            com.dusklegion.gate.DungeonRun.adopt(level, this, m);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5D, at.z, 12, 0.3D, 0.5D, 0.3D, 0.02D);
        }
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 1.0F);
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (!level().isClientSide && kind() == BeastKind.GATE_OOZE) {
            AreaEffectCloud cloud = new AreaEffectCloud(level(), getX(), getY(), getZ());
            cloud.setRadius(2.6F);
            cloud.setRadiusOnUse(-0.3F);
            cloud.setWaitTime(10);
            cloud.setDuration(90);
            cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
            cloud.setFixedColor(0x6AB04A);
            cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            cloud.setOwner(this);
            level().addFreshEntity(cloud);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("CalledUp", calledUp);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        calledUp = tag.getBoolean("CalledUp");
    }

    // ------------------------------------------------------------------------------------------------------------- animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 4, this::base));
        controllers.add(new AnimationController<>(this, "action", 2, s -> PlayState.STOP).triggerableAnim("attack", ATTACK));
    }

    private PlayState base(AnimationState<GateBeast> s) {
        if (isDeadOrDying()) {
            return s.setAndContinue(DEATH);
        }
        if (action() > 0) {
            return s.setAndContinue(kind().hasCast() ? CAST_LOOP : ATTACK_LOOP);
        }
        boolean moving = s.isMoving() || (kind().move == BeastKind.Move.FLY && getDeltaMovement().lengthSqr() > 0.002D);
        return s.setAndContinue(moving ? WALK : IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ------------------------------------------------------------------------------------------------------------- fighting

    /** Fx along a line: a thin warning while it aims, the bolt itself when it lets go. */
    static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions p, double step) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 0.01D) {
            return;
        }
        Vec3 u = d.scale(1.0D / len);
        for (double t = 0.6D; t < len; t += step) {
            Vec3 at = from.add(u.scale(t));
            level.sendParticles(p, at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F), size);
    }

    /** Closes in and strikes; and, when its trick is ready and the moment right, uses it. */
    static final class FightGoal extends Goal {
        private final GateBeast mob;
        private int meleeCd;
        private int skillCd = 40;
        private int windup;
        private int channel;
        private int repath;
        private Vec3 aim = Vec3.ZERO;
        private Vec3 rushDir = Vec3.ZERO;
        private boolean leaping;

        FightGoal(GateBeast mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()));
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            windup = 0;
            channel = 0;
            leaping = false;
            mob.setAction(0);
            mob.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private BeastKind.Skill skill() {
            return mob.kind().skill;
        }

        @Override
        public void tick() {
            LivingEntity t = mob.getTarget();
            if (t == null || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            double d2 = mob.distanceToSqr(t);
            boolean see = mob.getSensing().hasLineOfSight(t);
            if (meleeCd > 0) {
                meleeCd--;
            }
            if (skillCd > 0) {
                skillCd--;
            }
            // a trick being wound up: stand, aim, show it; then let go
            if (windup > 0) {
                mob.getNavigation().stop();
                windup--;
                windupTick(level, t);
                if (windup == 0) {
                    release(level, t);
                }
                return;
            }
            if (channel > 0) {
                channel--;
                channelTick(level, t);
                if (channel == 0) {
                    mob.setAction(0);
                }
                return;
            }
            mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
            if (leaping) {
                if (mob.onGround() && mob.getDeltaMovement().y <= 0.0D) {
                    leaping = false;
                    if (mob.kind() == BeastKind.GATE_ORC) {
                        slam(level);
                    }
                } else if (d2 < reach(t) * 1.6D && meleeCd <= 0) {
                    mob.doHurtTarget(t);
                    meleeCd = 20;
                }
            }
            // keeping the distance it fights at
            boolean ranged = skill().ranged();
            double keep = ranged ? 7.0D : 0.0D;
            if (--repath <= 0) {
                repath = 8 + mob.getRandom().nextInt(6);
                if (ranged && see && d2 < 14.0D * 14.0D && d2 > keep * keep) {
                    mob.getNavigation().stop();
                } else if (ranged && see && d2 < 4.0D * 4.0D) {
                    // too close: back off a little
                    Vec3 away = mob.position().subtract(t.position()).normalize().scale(4.0D).add(mob.position());
                    mob.getNavigation().moveTo(away.x, away.y, away.z, 1.1D);
                } else {
                    mob.getNavigation().moveTo(flyTarget(t), 1.0D);
                }
            }
            if (d2 <= reach(t) && meleeCd <= 0 && see) {
                mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                mob.doHurtTarget(t);
                meleeCd = ranged ? 30 : 20;
                if (skill() == BeastKind.Skill.SHIELD_BASH && skillCd <= 0) {
                    bash(level, t);
                }
            }
            if (skillCd <= 0 && see) {
                tryTrick(level, t, d2);
            }
        }

        private net.minecraft.world.level.pathfinder.Path flyTarget(LivingEntity t) {
            if (mob.kind().move == BeastKind.Move.FLY) {
                return mob.getNavigation().createPath(t.getX(), t.getY() + 1.2D, t.getZ(), 0);
            }
            return mob.getNavigation().createPath(t, 0);
        }

        private double reach(LivingEntity t) {
            double w = mob.getBbWidth() * 2.0D;
            return w * w + t.getBbWidth() + 0.6D;
        }

        private void tryTrick(ServerLevel level, LivingEntity t, double d2) {
            double d = Math.sqrt(d2);
            switch (skill()) {
                case GRAVE_BOLT, CURSE_BOLT, FIRE_BOLT, VOID_BEAM, LASER -> {
                    if (d > 3.0D && d < 18.0D) {
                        startWindup(t, skill() == BeastKind.Skill.LASER ? 26 : skill() == BeastKind.Skill.VOID_BEAM ? 22 : 18);
                    }
                }
                case VOLLEY -> {
                    if (d > 4.0D && d < 16.0D) {
                        startWindup(t, 14);
                    }
                }
                case BLINK -> {
                    if (d > 4.0D && d < 16.0D) {
                        blink(level, t);
                    }
                }
                case LEAP -> {
                    if (d > 3.5D && d < 10.0D && mob.onGround()) {
                        leap(t);
                    }
                }
                case FROST_ROAR -> {
                    if (d < 5.0D) {
                        startWindup(t, 22);
                    }
                }
                case FIRE_BREATH -> {
                    if (d < 8.0D) {
                        startWindup(t, 16);
                    }
                }
                case CHARGE -> {
                    if (d > 5.0D && d < 14.0D && mob.onGround()) {
                        startWindup(t, 20);
                    }
                }
                default -> {
                }
            }
        }

        private void startWindup(LivingEntity t, int ticks) {
            windup = ticks;
            aim = t.getEyePosition();
            mob.setAction(1);
            mob.getNavigation().stop();
            SoundEvent s = switch (skill()) {
                case FIRE_BOLT, FIRE_BREATH -> SoundEvents.BLAZE_SHOOT;
                case LASER, CHARGE -> SoundEvents.BEACON_ACTIVATE;
                case FROST_ROAR -> SoundEvents.POLAR_BEAR_WARNING;
                case VOLLEY -> SoundEvents.CROSSBOW_LOADING_MIDDLE;
                case VOID_BEAM -> SoundEvents.ENDERMAN_STARE;
                default -> SoundEvents.EVOKER_PREPARE_ATTACK;
            };
            mob.playSound(s, 1.0F, 1.0F);
        }

        private Vec3 eye() {
            return mob.getEyePosition();
        }

        private void windupTick(ServerLevel level, LivingEntity t) {
            // the aim drifts after its target, slowly: a sidestep late in the wind-up still gets you out of the line
            aim = aim.lerp(t.getEyePosition(), 0.18D);
            mob.getLookControl().setLookAt(aim.x, aim.y, aim.z, 20.0F, 20.0F);
            switch (skill()) {
                case GRAVE_BOLT, CURSE_BOLT, FIRE_BOLT, VOID_BEAM, LASER, VOLLEY -> {
                    if (windup % 2 == 0) {
                        line(level, eye(), aim, dust(boltColor(), 0.5F), 0.7D);
                    }
                }
                case FROST_ROAR -> {
                    for (int i = 0; i < 6; i++) {
                        double a = mob.getRandom().nextDouble() * Math.PI * 2.0D;
                        level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX() + Math.cos(a) * 5.0D, mob.getY() + 0.2D, mob.getZ() + Math.sin(a) * 5.0D,
                                1, 0.0D, 0.0D, 0.0D, 0.0D);
                    }
                }
                case FIRE_BREATH -> level.sendParticles(ParticleTypes.SMOKE, eye().x, eye().y, eye().z, 3, 0.2D, 0.2D, 0.2D, 0.01D);
                case CHARGE -> {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getY() + 0.6D, mob.getZ(), 4, 0.5D, 0.3D, 0.5D, 0.05D);
                    if (windup % 4 == 0) {
                        Vec3 dir = flat(aim.subtract(mob.position()));
                        line(level, mob.position().add(0, 0.15D, 0), mob.position().add(dir.scale(12.0D)).add(0, 0.15D, 0), dust(0xF0C040, 0.7F), 0.8D);
                    }
                }
                default -> {
                }
            }
        }

        private int boltColor() {
            return switch (skill()) {
                case GRAVE_BOLT -> 0x9AF0E0;
                case CURSE_BOLT -> 0xB070FF;
                case FIRE_BOLT -> 0xFF7A20;
                case VOID_BEAM -> 0x40F0C0;
                case LASER -> 0xFF2020;
                default -> 0xE0D0A0;
            };
        }

        private static Vec3 flat(Vec3 v) {
            Vec3 f = new Vec3(v.x, 0.0D, v.z);
            return f.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : f.normalize();
        }

        private void release(ServerLevel level, LivingEntity t) {
            mob.triggerAnim("action", "attack");
            BeastKind.Skill sk = skill();
            float dmg = (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
            skillCd = 60 + mob.getRandom().nextInt(40);
            switch (sk) {
                case GRAVE_BOLT, CURSE_BOLT, FIRE_BOLT, VOID_BEAM, LASER -> {
                    mob.setAction(0);
                    Vec3 from = eye();
                    Vec3 dir = aim.subtract(from).normalize();
                    Vec3 end = from.add(dir.scale(20.0D));
                    net.minecraft.world.phys.BlockHitResult wall = level.clip(new net.minecraft.world.level.ClipContext(from, end,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, mob));
                    end = wall.getLocation();
                    line(level, from, end, sk == BeastKind.Skill.FIRE_BOLT ? ParticleTypes.FLAME : sk == BeastKind.Skill.LASER
                            ? dust(0xFF3030, 1.2F) : sk == BeastKind.Skill.VOID_BEAM ? ParticleTypes.END_ROD : dust(boltColor(), 1.1F), 0.4D);
                    mob.playSound(sk == BeastKind.Skill.FIRE_BOLT ? SoundEvents.FIRECHARGE_USE : sk == BeastKind.Skill.LASER ? SoundEvents.BEACON_DEACTIVATE
                            : SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.2F);
                    AABB box = new AABB(from, end).inflate(0.6D);
                    for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != mob && e.isAlive() && hostileTo(e))) {
                        if (distToSegment(le.getBoundingBox().getCenter(), from, end) < 0.6D + le.getBbWidth() * 0.5D) {
                            boltHit(le, sk, dmg);
                        }
                    }
                }
                case VOLLEY -> {
                    mob.setAction(0);
                    for (int i = -1; i <= 1; i++) {
                        Arrow arrow = new Arrow(level, mob);
                        Vec3 dir = aim.subtract(eye());
                        double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                        Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(i * 0.12D * h);
                        arrow.shoot(dir.x + side.x, dir.y + h * 0.12D, dir.z + side.z, 1.7F, 3.0F);
                        arrow.setBaseDamage(dmg * 0.5D);
                        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                        level.addFreshEntity(arrow);
                    }
                    mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.0F, 1.0F);
                }
                case FROST_ROAR -> {
                    mob.setAction(0);
                    mob.playSound(SoundEvents.POLAR_BEAR_WARNING, 1.6F, 0.6F);
                    level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 60, 2.5D, 0.6D, 2.5D, 0.1D);
                    for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(5.0D), e -> e != mob && hostileTo(e))) {
                        if (le.distanceToSqr(mob) < 25.0D) {
                            le.hurt(mob.damageSources().mobAttack(mob), dmg * 0.6F);
                            le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), mob);
                            le.setTicksFrozen(Math.min(le.getTicksRequiredToFreeze() + 80, le.getTicksFrozen() + 100));
                        }
                    }
                }
                case FIRE_BREATH -> {
                    mob.setAction(2);
                    channel = 30;
                    mob.playSound(SoundEvents.ENDER_DRAGON_SHOOT, 1.0F, 1.2F);
                }
                case CHARGE -> {
                    mob.setAction(2);
                    channel = 22;
                    rushDir = flat(aim.subtract(mob.position()));
                    mob.playSound(SoundEvents.RAVAGER_ROAR, 0.8F, 1.4F);
                }
                default -> mob.setAction(0);
            }
        }

        private boolean hostileTo(LivingEntity e) {
            if (e == mob.getTarget()) {
                return true;
            }
            if (e instanceof Player p) {
                return !p.isCreative() && !p.isSpectator() && !com.dusklegion.shadow.Shadows.isShadow(mob);
            }
            // a shadow's tricks hit the creatures it fights, never its own side; a gate beast's hit shadows
            return com.dusklegion.shadow.Shadows.isShadow(mob) != com.dusklegion.shadow.Shadows.isShadow(e) && e instanceof Mob;
        }

        private void boltHit(LivingEntity le, BeastKind.Skill sk, float dmg) {
            DamageSource src = mob.damageSources().indirectMagic(mob, mob);
            switch (sk) {
                case GRAVE_BOLT -> {
                    le.hurt(src, dmg * 0.9F);
                    le.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), mob);
                }
                case CURSE_BOLT -> {
                    le.hurt(src, dmg * 0.8F);
                    le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), mob);
                    le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), mob);
                }
                case FIRE_BOLT -> {
                    le.hurt(mob.damageSources().mobAttack(mob), dmg * 0.9F);
                    le.setSecondsOnFire(4);
                }
                case VOID_BEAM -> {
                    le.hurt(src, dmg);
                    le.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 18, 0), mob);
                }
                case LASER -> {
                    le.hurt(mob.damageSources().mobAttack(mob), dmg * 1.1F);
                    le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), mob);
                }
                default -> {
                }
            }
        }

        private void channelTick(ServerLevel level, LivingEntity t) {
            float dmg = (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (skill() == BeastKind.Skill.FIRE_BREATH) {
                // turns slowly while it breathes: run round it
                Vec3 want = flat(t.position().subtract(mob.position()));
                Vec3 now = Vec3.directionFromRotation(0.0F, mob.getYRot());
                Vec3 dir = flat(now.lerp(want, 0.08D));
                float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
                mob.setYRot(yaw);
                mob.yBodyRot = yaw;
                mob.yHeadRot = yaw;
                Vec3 from = eye();
                for (int i = 0; i < 6; i++) {
                    double r = 0.5D + mob.getRandom().nextDouble() * 6.5D;
                    double spread = (mob.getRandom().nextDouble() - 0.5D) * 0.8D * (r / 6.0D);
                    Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(spread * 2.0D);
                    Vec3 p = from.add(dir.scale(r)).add(side).add(0, -r * 0.12D, 0);
                    level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.05D, 0.05D, 0.05D, 0.01D);
                }
                if (channel % 5 == 0) {
                    mob.playSound(SoundEvents.FIRE_AMBIENT, 1.0F, 0.8F);
                    for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(7.0D), e -> e != mob && hostileTo(e))) {
                        Vec3 to = le.position().subtract(mob.position());
                        double dist = to.length();
                        if (dist < 7.0D && dist > 0.1D) {
                            Vec3 fl = flat(to);
                            if (fl.x * dir.x + fl.z * dir.z > 0.72D) {
                                le.hurt(mob.damageSources().mobAttack(mob), dmg * 0.3F);
                                le.setSecondsOnFire(3);
                            }
                        }
                    }
                }
            } else if (skill() == BeastKind.Skill.CHARGE) {
                Vec3 v = rushDir.scale(0.55D);
                mob.setDeltaMovement(v.x, mob.getDeltaMovement().y, v.z);
                float yaw = (float) (Mth.atan2(rushDir.z, rushDir.x) * (180.0D / Math.PI)) - 90.0F;
                mob.setYRot(yaw);
                mob.yBodyRot = yaw;
                level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.1D, mob.getZ(), 2, 0.3D, 0.05D, 0.3D, 0.01D);
                for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(0.5D), e -> e != mob && hostileTo(e))) {
                    le.hurt(mob.damageSources().mobAttack(mob), dmg * 1.2F);
                    le.knockback(1.4D, -rushDir.x, -rushDir.z);
                    channel = 1;
                }
                if (mob.horizontalCollision && channel > 1) {
                    // it hits the wall and stands stunned a moment: the time to punish it
                    mob.playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.7F);
                    level.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + 0.8D, mob.getZ(), 16, 0.4D, 0.4D, 0.4D, 0.2D);
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 5, false, false));
                    channel = 1;
                }
            }
        }

        private void blink(ServerLevel level, LivingEntity t) {
            Vec3 back = Vec3.directionFromRotation(0.0F, t.getYRot()).scale(-2.0D);
            Vec3 to = t.position().add(back.x, 0.0D, back.z);
            BlockPos bp = BlockPos.containing(to);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty() || !level.getBlockState(bp.above()).getCollisionShape(level, bp.above()).isEmpty()
                    || level.getBlockState(bp.below()).getCollisionShape(level, bp.below()).isEmpty()) {
                skillCd = 20;
                return;
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 14, 0.3D, 0.6D, 0.3D, 0.02D);
            mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, mob.kind() == BeastKind.BLOOD_NOBLE ? 0.7F : 1.3F);
            mob.teleportTo(to.x, to.y, to.z);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, to.x, to.y + 1.0D, to.z, 14, 0.3D, 0.6D, 0.3D, 0.02D);
            mob.getLookControl().setLookAt(t, 90.0F, 90.0F);
            meleeCd = 6; // a beat to turn round, then the blow
            skillCd = 90 + mob.getRandom().nextInt(50);
        }

        private void leap(LivingEntity t) {
            Vec3 d = t.position().subtract(mob.position());
            Vec3 h = new Vec3(d.x, 0.0D, d.z).normalize().scale(Math.min(1.1D, 0.35D + d.horizontalDistance() * 0.09D));
            mob.setDeltaMovement(h.x, 0.48D, h.z);
            mob.triggerAnim("action", "attack");
            mob.playSound(mob.kind() == BeastKind.MARSH_FROG ? SoundEvents.FROG_LONG_JUMP : SoundEvents.RAVAGER_STEP, 1.0F, 1.2F);
            leaping = true;
            skillCd = 70 + mob.getRandom().nextInt(40);
        }

        private void slam(ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.1D, mob.getZ(), 20, 1.2D, 0.05D, 1.2D, 0.05D);
            mob.playSound(SoundEvents.GENERIC_EXPLODE, 0.5F, 1.4F);
            float dmg = (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
            for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(2.5D), e -> e != mob && hostileTo(e))) {
                le.hurt(mob.damageSources().mobAttack(mob), dmg * 0.6F);
                Vec3 away = le.position().subtract(mob.position());
                le.knockback(0.8D, -away.x, -away.z);
            }
        }

        private void bash(ServerLevel level, LivingEntity t) {
            Vec3 away = t.position().subtract(mob.position());
            t.knockback(1.3D, -away.x, -away.z);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), mob);
            mob.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.6F);
            level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 1.0D, t.getZ(), 10, 0.3D, 0.3D, 0.3D, 0.1D);
            skillCd = 80 + mob.getRandom().nextInt(40);
        }

        private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
            Vec3 ab = b.subtract(a);
            double len2 = ab.lengthSqr();
            double t = len2 < 1.0E-6D ? 0.0D : Mth.clamp(p.subtract(a).dot(ab) / len2, 0.0D, 1.0D);
            return p.distanceTo(a.add(ab.scale(t)));
        }
    }

    /** All the beasts of a list that are alive (used by the hazards and tests). */
    public static List<GateBeast> near(Level level, AABB box) {
        return level.getEntitiesOfClass(GateBeast.class, box);
    }
}
