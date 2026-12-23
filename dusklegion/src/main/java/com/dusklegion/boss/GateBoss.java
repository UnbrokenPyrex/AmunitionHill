package com.dusklegion.boss;

import com.dusklegion.DuskLegion;
import com.dusklegion.gate.DungeonRun;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.shadow.Shadows;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A gate's master, fought like a souls boss rather than a mob: it closes in, picks a move to suit the distance and its
 * phase, winds it up with a warning on the ground (where it will land), strikes, and then stands open for a moment.
 * Below its phase thresholds it stops, rages (it cannot be hurt for those seconds) and comes back with harder moves.
 * Hitting it while it recovers wears down its poise; break that and it staggers to a knee, taking more damage.
 * <p>
 * The client plays each move's animation from its start (the move's id and a counter are synced). As one of a caller's
 * shadows it keeps its moves, aimed at its caller's foes (no warnings then, and it never hurts players or other shadows).
 */
public abstract class GateBoss extends Monster {
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(GateBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SERIAL = SynchedEntityData.defineId(GateBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GateBoss.class, EntityDataSerializers.INT);
    /** The colours it wears ("" for its own): a master of another kind of gate in the same body. */
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(GateBoss.class, EntityDataSerializers.STRING);
    /** Shared moves (a boss's own are 1..40). */
    public static final int STAGGER = 60, RAGE = 61, SPAWN = 62;
    public static final int MAX_MOVES = 64;

    /** Client: one animation state per move, the idle loop. */
    public final AnimationState[] anims = new AnimationState[MAX_MOVES];
    public final AnimationState idle = new AnimationState();

    @Nullable
    protected BossAttack current;
    protected int moveTick;
    protected Vec3 aim = Vec3.ZERO;
    protected float aimYaw;
    private final Map<Integer, Integer> cooldowns = new HashMap<>();
    protected int pause = 40;
    protected float poise;
    private int poiseCalm;
    private int rageTick = -1;
    /** The first sight of a foe: it rises and roars before it fights (-1: not now). */
    private int introTick = -1;
    private boolean introduced;
    private int staggerTick = -1;
    private int lastMoveId = -1;
    @Nullable
    private ServerBossEvent ownBar;

    protected GateBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        for (int i = 0; i < MAX_MOVES; i++) {
            this.anims[i] = new AnimationState();
        }
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.poise = poiseMax();
    }

    // ------------------------------------------------------------------------------------------- what a boss defines

    /** Every move it knows (all phases). */
    protected abstract List<BossAttack> moves();

    /** Run a move: {@code t} is 0 at its start (send the warnings), then counts every tick until it ends. */
    protected abstract void perform(BossAttack a, int t, @Nullable LivingEntity target);

    /** Health fractions at which it rages into its next phase (high to low). */
    protected float[] phases() {
        return new float[]{0.5F};
    }

    /** How much punishment it takes in its openings before it staggers. */
    protected float poiseMax() {
        return 40.0F;
    }

    /** The distance it likes to fight from. */
    protected float reach() {
        return 3.5F;
    }

    /** Its warning colour. */
    public int color() {
        return Telegraph.RED;
    }

    protected SoundEvent rageSound() {
        return SoundEvents.RAVAGER_ROAR;
    }

    /** It just raged into {@code phase}. */
    protected void onRage(int phase) {
    }

    /** A boss that moves its own way (floating, keeping its distance) does it here and returns true. */
    protected boolean drift(LivingEntity target, double dist) {
        return false;
    }

    /** Speed of its walk while closing in (a fraction of its movement speed). */
    protected double chaseSpeed() {
        return 1.0D;
    }

    // ------------------------------------------------------------------------------------------- the shape of the fight

    public String skin() {
        return this.entityData.get(SKIN);
    }

    public void setSkin(String skin) {
        this.entityData.set(SKIN, skin == null ? "" : skin);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MOVE, 0);
        this.entityData.define(SERIAL, 0);
        this.entityData.define(PHASE, 0);
        this.entityData.define(SKIN, "");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BossAttackGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 6, true, false, null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, Shadows::isShadow));
    }

    public int move() {
        return this.entityData.get(MOVE);
    }

    public int phase() {
        return this.entityData.get(PHASE);
    }

    /** Ticks into the current move, on the client (from when its animation began). */
    public float moveAge(float partial) {
        return this.tickCount - this.clientMoveStart + partial;
    }

    private int clientMoveStart;

    protected void startMove(int id) {
        this.lastMoveId = id;
        this.moveTick = 0;
        this.entityData.set(MOVE, id);
        this.entityData.set(SERIAL, this.entityData.get(SERIAL) + 1);
    }

    protected void endMove() {
        this.current = null;
        this.entityData.set(MOVE, 0);
        this.entityData.set(SERIAL, this.entityData.get(SERIAL) + 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == SERIAL && this.level().isClientSide) {
            int id = this.entityData.get(MOVE);
            for (AnimationState s : this.anims) {
                s.stop();
            }
            this.clientMoveStart = this.tickCount;
            if (id > 0 && id < MAX_MOVES) {
                this.anims[id].start(this.tickCount);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.idle.startIfStopped(this.tickCount);
            clientTick();
        }
    }

    /** Client-side effects (embers, glows). */
    protected void clientTick() {
    }

    public boolean shadow() {
        return Shadows.isShadow(this);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (++this.poiseCalm > 120) {
            this.poise = Math.min(poiseMax(), this.poise + 0.5F);
        }
        if (this.ownBar != null) {
            this.ownBar.setProgress(getHealth() / getMaxHealth());
        }
        if (this.rageTick >= 0) {
            rage();
            return;
        }
        if (this.introTick >= 0) {
            intro();
            return;
        }
        if (this.staggerTick >= 0) {
            if (++this.staggerTick >= 60) {
                this.staggerTick = -1;
                this.poise = poiseMax();
                this.pause = 10;
                endMove();
            }
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.isSpectator() || target instanceof Player pl && pl.isCreative() && !shadow())) {
            target = null;
        }
        if (this.current != null) {
            BossAttack a = this.current;
            this.moveTick++;
            perform(a, this.moveTick, target);
            if (this.current == a && this.moveTick >= a.total()) {
                this.cooldowns.put(a.id(), this.tickCount + a.cooldown());
                this.pause = 8 + this.random.nextInt(14) - phase() * 4;
                endMove();
            }
            return;
        }
        if (target == null) {
            return;
        }
        if (!this.introduced && !shadow()) {
            this.introduced = true;
            this.introTick = 0;
            this.getNavigation().stop();
            faceTo(target.position());
            startMove(SPAWN);
            return;
        }
        float[] ph = phases();
        int phase = phase();
        if (!shadow() && phase < ph.length && getHealth() / getMaxHealth() <= ph[phase]) {
            this.rageTick = 0;
            this.getNavigation().stop();
            startMove(RAGE);
            return;
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double dist = Math.sqrt(distanceToSqr(target)) - target.getBbWidth() * 0.5D;
        if (--this.pause <= 0) {
            BossAttack a = choose((float) dist);
            if (a != null) {
                begin(a, target);
                return;
            }
        }
        if (drift(target, dist)) {
            return;
        }
        if (dist > reach() * 0.8D) {
            this.getNavigation().moveTo(target, chaseSpeed());
        } else {
            this.getNavigation().stop();
            // circle the target a little while it waits for an opening
            if (this.tickCount % 40 < 20) {
                this.getMoveControl().strafe(0.0F, this.tickCount % 80 < 40 ? 0.4F : -0.4F);
            }
        }
    }

    @Nullable
    private BossAttack choose(float dist) {
        List<BossAttack> fit = new ArrayList<>();
        int total = 0;
        for (BossAttack a : moves()) {
            if (a.phase() > phase() || dist < a.min() || dist > a.max() || this.cooldowns.getOrDefault(a.id(), 0) > this.tickCount) {
                continue;
            }
            int w = a.id() == this.lastMoveId ? Math.max(1, a.weight() / 3) : a.weight();
            fit.add(new BossAttack(a.id(), a.windup(), a.active(), a.recovery(), a.cooldown(), a.min(), a.max(), a.phase(), w));
            total += w;
        }
        if (fit.isEmpty()) {
            return null;
        }
        int roll = this.random.nextInt(total);
        for (BossAttack a : fit) {
            roll -= a.weight();
            if (roll < 0) {
                for (BossAttack real : moves()) {
                    if (real.id() == a.id()) {
                        return real;
                    }
                }
            }
        }
        return null;
    }

    /** Start a move now (the admin command can force one). */
    public void begin(BossAttack a, @Nullable LivingEntity target) {
        this.current = a;
        this.getNavigation().stop();
        if (target != null) {
            this.aim = target.position();
            faceTo(target.position());
        } else {
            this.aim = position().add(Vec3.directionFromRotation(0.0F, getYRot()).scale(4.0D));
        }
        startMove(a.id());
        if (this.logged < 60) {
            this.logged++;
            DuskLegion.LOGGER.info("Dusk Legion boss: {} begins move {} (phase {})", getName().getString(), a.id(), phase() + 1);
        }
        perform(a, 0, target);
    }

    private int logged;

    /** Its name for the System's windows: a gate's own name for it, or the key the client translates. */
    public String nameKey() {
        return hasCustomName() ? getCustomName().getString() : getType().getDescriptionId();
    }

    public boolean force(int id) {
        for (BossAttack a : moves()) {
            if (a.id() == id) {
                this.rageTick = -1;
                this.staggerTick = -1;
                this.introTick = -1;
                this.introduced = true;
                begin(a, getTarget());
                return true;
            }
        }
        return false;
    }

    /** Turn to face a spot (body, head and the yaw its moves are aimed along). */
    protected void faceTo(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4D) {
            return;
        }
        this.aimYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        setYRot(this.aimYaw);
        this.yBodyRot = this.aimYaw;
        this.yHeadRot = this.aimYaw;
    }

    /** Keep tracking the target until tick {@code lock} of the wind-up, then commit. */
    protected void track(@Nullable LivingEntity target, int t, int lock) {
        if (target != null && t <= lock) {
            this.aim = target.position();
            faceTo(this.aim);
        } else {
            setYRot(this.aimYaw);
            this.yBodyRot = this.aimYaw;
            this.yHeadRot = this.aimYaw;
        }
    }

    /** The unit vector it faces along its aim. */
    protected Vec3 forward() {
        double r = Math.toRadians(this.aimYaw);
        return new Vec3(-Math.sin(r), 0.0D, Math.cos(r));
    }

    // ------------------------------------------------------------------------------------------- rage and stagger

    private void rage() {
        int t = this.rageTick++;
        ServerLevel sl = (ServerLevel) level();
        if (t == 0) {
            this.entityData.set(PHASE, phase() + 1);
            playSound(rageSound(), 2.0F, 0.6F);
            if (!shadow()) {
                Telegraph.ring(sl, position(), 0.5F, 9.0F, 50, color());
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) < 40.0D * 40.0D) {
                        com.dusklegion.network.DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.BOSS_RAGE,
                                nameKey(), "", phase()));
                    }
                }
            }
            DuskLegion.LOGGER.info("Dusk Legion boss: {} rages into phase {}", getName().getString(), phase() + 1);
        }
        if (t % 5 == 0) {
            sl.sendParticles(DLParticles.EMBER.get(), getX(), getY() + getBbHeight() * 0.6D, getZ(), 16, getBbWidth() * 0.6D, getBbHeight() * 0.4D,
                    getBbWidth() * 0.6D, 0.08D);
        }
        if (t == 50) {
            // the burst: everything close is thrown back
            for (LivingEntity e : victims(getBoundingBox().inflate(9.0D, 3.0D, 9.0D))) {
                double d = e.distanceTo(this);
                if (d < 9.0D && e.onGround()) {
                    hurtOne(e, 0.6F, 1.2D);
                }
            }
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5D, getZ(), 6, 2.0D, 0.3D, 2.0D, 0.0D);
            playSound(SoundEvents.GENERIC_EXPLODE, 1.2F, 0.6F);
        }
        if (t >= 60) {
            this.rageTick = -1;
            this.pause = 10;
            this.poise = poiseMax();
            onRage(phase());
            endMove();
        }
    }

    /** It rises: a roar, embers, and nothing hurts it until it has its feet. */
    private void intro() {
        int t = this.introTick++;
        ServerLevel sl = (ServerLevel) level();
        if (t == 0) {
            playSound(rageSound(), 1.6F, 0.8F);
            DuskLegion.LOGGER.info("Dusk Legion boss: {} rises to fight", getName().getString());
        }
        if (t % 4 == 0) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2D, getZ(), 6, getBbWidth() * 0.7D, 0.1D, getBbWidth() * 0.7D, 0.02D);
        }
        if (t >= 46) {
            this.introTick = -1;
            this.pause = 6;
            endMove();
        }
    }

    public boolean raging() {
        return this.rageTick >= 0 || this.introTick >= 0 || move() == RAGE || move() == SPAWN;
    }

    public boolean staggered() {
        return this.staggerTick >= 0 || move() == STAGGER;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (raging() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (!level().isClientSide && amount > 0.0F) {
            boolean open = this.current != null && this.current.recovering(this.moveTick);
            this.poise -= amount * (open ? 1.5F : 0.35F);
            this.poiseCalm = 0;
            if (staggered()) {
                amount *= 1.3F;
            } else if (this.poise <= 0.0F && !shadow()) {
                stagger();
            }
        }
        return super.hurt(source, amount);
    }

    /** A move cut short (a stagger): put back whatever it changed. */
    protected void onInterrupt() {
    }

    public void stagger() {
        onInterrupt();
        this.current = null;
        this.staggerTick = 0;
        this.getNavigation().stop();
        startMove(STAGGER);
        playSound(SoundEvents.SHIELD_BREAK, 1.4F, 0.6F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() * 0.6D, getZ(), 30, 0.6D, 0.6D, 0.6D, 0.3D);
        }
        DuskLegion.LOGGER.info("Dusk Legion boss: {} staggers", getName().getString());
    }

    // ------------------------------------------------------------------------------------------- hurting things

    /** May this boss's blows hurt {@code e}? A wild boss: anyone but its gate's creatures. A shadow: only its caller's foes. */
    protected boolean canHit(LivingEntity e) {
        if (e == this || !e.isAlive() || e.isSpectator() || e instanceof Player pl && pl.isCreative()) {
            return false;
        }
        if (shadow()) {
            return !(e instanceof Player) && !Shadows.isShadow(e) && (e instanceof net.minecraft.world.entity.monster.Enemy || e == getTarget());
        }
        return !e.getPersistentData().contains(DungeonRun.TAG) && !(e instanceof GateBoss);
    }

    protected List<LivingEntity> victims(AABB box) {
        return level().getEntitiesOfClass(LivingEntity.class, box, this::canHit);
    }

    protected float damage(float mult) {
        double base = getAttributeValue(Attributes.ATTACK_DAMAGE);
        return (float) (base * mult);
    }

    /** Hurt one: {@code mult} of its attack damage, thrown back {@code knock} away from the boss. */
    protected void hurtOne(LivingEntity e, float mult, double knock) {
        if (e.hurt(damageSources().mobAttack(this), damage(mult)) && knock > 0.0D) {
            double dx = e.getX() - getX(), dz = e.getZ() - getZ();
            double len = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz));
            e.push(dx / len * knock, 0.25D + knock * 0.15D, dz / len * knock);
            e.hurtMarked = true;
        }
    }

    protected int hitCircle(Vec3 c, float r, float mult, double knock) {
        int n = 0;
        for (LivingEntity e : victims(new AABB(c.x - r, c.y - 1.0D, c.z - r, c.x + r, c.y + 3.0D, c.z + r))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (dx * dx + dz * dz <= (r + e.getBbWidth() * 0.5D) * (r + e.getBbWidth() * 0.5D)) {
                hurtOne(e, mult, knock);
                n++;
            }
        }
        return n;
    }

    protected int hitCone(Vec3 c, float yaw, float r, float halfDeg, float mult, double knock) {
        int n = 0;
        double fy = Math.toRadians(yaw);
        double fx = -Math.sin(fy), fz = Math.cos(fy);
        double cos = Math.cos(Math.toRadians(halfDeg));
        for (LivingEntity e : victims(new AABB(c.x - r, c.y - 1.0D, c.z - r, c.x + r, c.y + 3.5D, c.z + r))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d <= r + e.getBbWidth() * 0.5D && (d < 0.8D || (dx * fx + dz * fz) / d >= cos)) {
                hurtOne(e, mult, knock);
                n++;
            }
        }
        return n;
    }

    protected int hitLine(Vec3 c, float yaw, float length, float width, float mult, double knock) {
        int n = 0;
        double fy = Math.toRadians(yaw);
        double fx = -Math.sin(fy), fz = Math.cos(fy);
        AABB box = new AABB(c, c.add(fx * length, 0.0D, fz * length)).inflate(width, 3.0D, width).move(0.0D, 1.0D, 0.0D);
        for (LivingEntity e : victims(box)) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            double along = dx * fx + dz * fz;
            double side = Math.abs(-dx * fz + dz * fx);
            if (along >= -0.5D && along <= length && side <= width / 2.0D + e.getBbWidth() * 0.5D) {
                hurtOne(e, mult, knock);
                n++;
            }
        }
        return n;
    }

    /** Between two radii; {@code grounded}: only those on the ground (a shockwave you can jump). */
    protected int hitBand(Vec3 c, float inner, float outer, boolean grounded, float mult, double knock) {
        int n = 0;
        for (LivingEntity e : victims(new AABB(c.x - outer, c.y - 1.0D, c.z - outer, c.x + outer, c.y + 3.0D, c.z + outer))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d >= inner - e.getBbWidth() * 0.5D && d <= outer + e.getBbWidth() * 0.5D && (!grounded || e.onGround() || e.getY() - c.y < 0.6D)) {
                hurtOne(e, mult, knock);
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------------------------------- warnings (wild only)

    protected void warnCircle(Vec3 c, float r, int ticks) {
        if (!shadow() && level() instanceof ServerLevel sl) {
            Telegraph.circle(sl, c, r, ticks, color());
        }
    }

    protected void warnCone(Vec3 c, float yaw, float r, float halfDeg, int ticks) {
        if (!shadow() && level() instanceof ServerLevel sl) {
            Telegraph.cone(sl, c, yaw, r, halfDeg, ticks, color());
        }
    }

    protected void warnLine(Vec3 c, float yaw, float length, float width, int ticks) {
        if (!shadow() && level() instanceof ServerLevel sl) {
            Telegraph.line(sl, c, yaw, length, width, ticks, color());
        }
    }

    protected void warnRing(Vec3 c, float from, float to, int ticks) {
        if (!shadow() && level() instanceof ServerLevel sl) {
            Telegraph.ring(sl, c, from, to, ticks, color());
        }
    }

    protected void warnDonut(Vec3 c, float inner, float outer, int ticks) {
        if (!shadow() && level() instanceof ServerLevel sl) {
            Telegraph.donut(sl, c, inner, outer, ticks, color());
        }
    }

    protected void burst(net.minecraft.core.particles.ParticleOptions p, Vec3 at, int n, double spread, double speed) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(p, at.x, at.y + 0.2D, at.z, n, spread, 0.2D, spread, speed);
        }
    }

    protected void sound(SoundEvent s, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------------------------------------- the rest

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    /** Outside a gate (summoned by command) it shows its own bar. */
    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!shadow() && !getPersistentData().contains(DungeonRun.TAG)) {
            if (this.ownBar == null) {
                this.ownBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            }
            this.ownBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.ownBar != null) {
            this.ownBar.removePlayer(player);
        }
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (this.ownBar != null) {
            this.ownBar.setName(getDisplayName());
        }
    }

    @Override
    protected void tickDeath() {
        // a slow fall to ash rather than a flip and a puff
        ++this.deathTime;
        if (level() instanceof ServerLevel sl && this.deathTime % 3 == 0) {
            sl.sendParticles(DLParticles.ASH.get(), getX(), getY() + getBbHeight() * 0.5D, getZ(), 12, getBbWidth() * 0.5D, getBbHeight() * 0.4D,
                    getBbWidth() * 0.5D, 0.03D);
            sl.sendParticles(DLParticles.EMBER.get(), getX(), getY() + getBbHeight() * 0.5D, getZ(), 4, getBbWidth() * 0.5D, getBbHeight() * 0.4D,
                    getBbWidth() * 0.5D, 0.03D);
        }
        if (this.deathTime >= 40 && !level().isClientSide()) {
            level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Skin", skin());
        tag.putInt("BossPhase", phase());
        tag.putBoolean("BossIntroduced", this.introduced);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSkin(tag.getString("Skin"));
        this.entityData.set(PHASE, tag.getInt("BossPhase"));
        this.introduced = tag.getBoolean("BossIntroduced");
    }

    /** Claims movement and looking while it has a target, so no wandering goal pulls it away mid-fight. */
    static final class BossAttackGoal extends Goal {
        private final GateBoss boss;

        BossAttackGoal(GateBoss boss) {
            this.boss = boss;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.boss.getTarget() != null || this.boss.current != null || this.boss.raging() || this.boss.staggered();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }
}
