package com.dusklegion.shadow;

import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.nature.Arts;
import com.dusklegion.nature.Nature;
import com.dusklegion.nature.Natures;
import com.dusklegion.registry.DLParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A shadow's own will, ticked on the server: it keeps to its caller's stance, steps through the dark onto foes out of
 * reach, uses its art when the moment is right, rises from the ground and sinks back into its caller's shadow, and
 * carries its caller when ridden.
 */
public final class Mind {
    private static final Map<UUID, State> STATES = new HashMap<>();

    private Mind() {
    }

    /** What a shadow is in the middle of. Not saved: a reloaded shadow simply starts fresh. */
    public static final class State {
        public long artReady;
        long leapReady;
        int rise;
        int riseLength;
        double riseTo;
        int sink;
        double sinkFrom;
        boolean hadNoGravity;
        public int dash;
        public int dashLength;
        public String dashKind = "";
        @Nullable
        public LivingEntity dashTarget;
        public Vec3 dashDir = Vec3.ZERO;
        public float dashDamage;
        public final Set<Integer> dashHit = new HashSet<>();
        public long lastFight;
        /** Ordered onto a target (Rallying Mark): fights even when its caller said to stand down. */
        public long commandedUntil;
        int stuck;
        /** Idle wandering: where it is headed, and when it picks again. */
        Vec3 idleSpot;
        long idleUntil;
        long whisperAt;
        boolean wasRidden;
        // its calling's rhythm: rage and frenzy, and when each of its calling's acts is ready again
        public float rage;
        public long frenzyUntil;
        public long tauntAt;
        public long interceptAt;
        public long lanceAt;
        public int lances;
        public long markAt;
        public long healAt;
        public long waveAt;
        public long ritesAt;
        public long empowerAt;
        public long hexAt;
        public long novaAt;
        public long auraAt;
        public long whirlUntil;

        public void dash(String kind, LivingEntity target, int ticks, Vec3 dir, float damage) {
            dashKind = kind;
            dashTarget = target;
            dash = ticks;
            dashLength = ticks;
            dashDir = dir;
            dashDamage = damage;
            dashHit.clear();
        }

        public boolean busy() {
            return rise > 0 || sink > 0;
        }
    }

    public static State state(Mob mob) {
        return STATES.computeIfAbsent(mob.getUUID(), k -> new State());
    }

    @Nullable
    public static State peek(Mob mob) {
        return STATES.get(mob.getUUID());
    }

    public static void forget(UUID id) {
        STATES.remove(id);
    }

    public static void clear() {
        STATES.clear();
    }

    /** The stance this shadow follows: its caller's, or Escort when the caller is away. */
    public static Stance stanceOf(Mob mob) {
        Profile p = Shadows.profileOf(mob);
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        return p == null || owner == null ? Stance.ESCORT : p.stance();
    }

    public static void tick(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        State s = state(mob);
        if (s.rise > 0) {
            riseTick(mob, s, level);
            return;
        }
        if (s.sink > 0) {
            sinkTick(mob, s, level);
            return;
        }
        long now = level.getGameTime();
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        if (owner != null && owner.level() != mob.level()) {
            owner = null;
        }
        Profile p = Shadows.profileOf(mob);
        Stance stance = owner == null || p == null ? Stance.ESCORT : p.stance();
        Nature n = Natures.of(mob);
        boolean ridden = owner != null && mob.getFirstPassenger() == owner;
        if (ridden) {
            Mounts.drive(mob, owner);
            if (mob.getTarget() != null) {
                Shadows.setTarget(mob, null);
            }
        } else if (s.wasRidden) {
            // its rider got off: in the Lurk stance it lingers a few seconds, then sinks
            LegionRecord held = Legion.recordOf(mob);
            if (held != null) {
                held.heldUntil = now + 200L;
            }
        }
        s.wasRidden = ridden;
        if (s.dash > 0) {
            Arts.dashTick(mob, s);
        }
        LivingEntity t = mob.getTarget();
        if (t != null && !t.isAlive()) {
            t = null;
        }
        // the little shadows an art calls up (a swarm) only bite: they never call swarms of their own
        boolean little = Shadows.isTransient(mob);
        if (t != null && little) {
            s.lastFight = now;
        } else if (t != null) {
            s.lastFight = now;
            if (!ridden && s.dash <= 0) {
                maybeLeap(mob, s, t, owner, stance, now, level);
            }
            if (now >= s.artReady && mob.tickCount % 4 == 0 && Arts.tryUse(mob, n.art(), t, owner, s)) {
                s.artReady = now + Arts.cooldown(mob, n.art());
            }
        } else if (!little && Arts.support(n.art()) && now >= s.artReady && mob.tickCount % 10 == 0 && Arts.tryUse(mob, n.art(), null, owner, s)) {
            s.artReady = now + Arts.cooldown(mob, n.art());
        }
        // its calling: the shield's Challenge, the blade's rage, the marksman's lance, the healer's touch, ...
        if (!little && owner != null && !ridden) {
            Callings.tick(mob, s, owner, t, now, level);
        }
        // creatures of the water swim through the air beside their caller
        if ("swim".equals(n.temper()) && !mob.isInWater() && !ridden) {
            airSwim(mob, s, owner, t);
        }
        if (owner == null || p == null) {
            return;
        }
        LegionRecord r = Legion.recordOf(mob);
        if (r != null && stance == Stance.LURK && !ridden && r.tempUntil == 0L && now >= r.heldUntil && t == null && s.dash <= 0
                && now - s.lastFight > 100 && mob.tickCount > 60 && Lurk.calm(owner, now)) {
            sink(mob);
        }
        // guard: a hurt caller is shielded
        if (t == null && owner.getHealth() < owner.getMaxHealth() * 0.35F && now - s.whisperAt > 1200 && Lurk.threatened(owner)
                && mob.distanceTo(owner) < 24.0D) {
            s.whisperAt = now;
            Whispers.say(owner, "guard", r == null ? mob.getName().getString() : r.label());
        }
    }

    // ------------------------------------------------------------------------------------------------- leaping

    private static void maybeLeap(Mob mob, State s, LivingEntity t, @Nullable ServerPlayer owner, Stance stance, long now, ServerLevel level) {
        if (now < s.leapReady || mob.isPassenger() || mob.isVehicle() || Shadows.owner(mob) == null) {
            return;
        }
        if (!stance.aggressive() && now > s.commandedUntil) {
            return;
        }
        double d = mob.distanceTo(t);
        boolean ranged = Shadows.ranged(mob);
        if (mob.getNavigation().isDone() && d > 4.0D) {
            s.stuck++;
        } else {
            s.stuck = 0;
        }
        boolean see = mob.getSensing().hasLineOfSight(t);
        boolean want = ranged ? d > 28.0D || !see && d > 6.0D || s.stuck > 40 : d > 7.0D || s.stuck > 25;
        if (!want) {
            return;
        }
        s.stuck = 0;
        s.leapReady = now + (leap(mob, t, ranged, level) ? Math.max(30, 70 - Shadows.rank(mob) * 8) : 20);
    }

    /** Step through the dark: out of the ground behind a foe (or, for a shooter, at a vantage some way off it). */
    public static boolean leap(Mob mob, LivingEntity t, boolean ranged, ServerLevel level) {
        Vec3 from = mob.position();
        Vec3 away = Arts.flat(from.subtract(t.position()));
        for (int i = 0; i < 10; i++) {
            Vec3 spot;
            if (ranged) {
                double ang = (i - 4) * 0.35D;
                Vec3 dir = new Vec3(away.x * Math.cos(ang) - away.z * Math.sin(ang), 0, away.x * Math.sin(ang) + away.z * Math.cos(ang));
                spot = t.position().add(dir.scale(9.0D + (i % 3)));
            } else {
                double ang = Math.PI + (i - 4) * 0.55D;
                Vec3 dir = new Vec3(away.x * Math.cos(ang) - away.z * Math.sin(ang), 0, away.x * Math.sin(ang) + away.z * Math.cos(ang));
                spot = t.position().add(dir.scale(t.getBbWidth() * 0.5D + mob.getBbWidth() * 0.5D + 0.9D));
            }
            Vec3 at = Legion.groundAt(level, mob, spot, t.getY());
            if (at == null) {
                continue;
            }
            if (ranged && !level.clip(new net.minecraft.world.level.ClipContext(at.add(0, mob.getEyeHeight(), 0), t.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, mob))
                    .getType().equals(net.minecraft.world.phys.HitResult.Type.MISS)) {
                continue;
            }
            Arts.trail(level, from.add(0, mob.getBbHeight() * 0.5D, 0), at.add(0, mob.getBbHeight() * 0.5D, 0), DLParticles.ASH.get(), 1);
            Legion.puff(mob, false);
            float yaw = (float) (Math.toDegrees(Math.atan2(t.getZ() - at.z, t.getX() - at.x)) - 90.0D);
            mob.moveTo(at.x, at.y, at.z, yaw, 0.0F);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.getNavigation().stop();
            mob.setDeltaMovement(Vec3.ZERO);
            Legion.puff(mob, true);
            return true;
        }
        return false;
    }

    // --------------------------------------------------------------------------------------------- rise and sink

    /** Begin rising out of the ground where it stands (it was just placed there). */
    public static void rise(Mob mob) {
        State s = state(mob);
        s.riseTo = mob.getY();
        s.riseLength = 10;
        s.rise = 10;
        s.hadNoGravity = mob.isNoGravity();
        mob.noPhysics = true;
        mob.setNoGravity(true);
        mob.setPos(mob.getX(), s.riseTo - mob.getBbHeight() * 0.9D, mob.getZ());
    }

    private static void riseTick(Mob mob, State s, ServerLevel level) {
        s.rise--;
        double f = 1.0D - s.rise / (double) s.riseLength;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.getNavigation().stop();
        mob.setPos(mob.getX(), s.riseTo - mob.getBbHeight() * 0.9D * (1.0D - f), mob.getZ());
        level.sendParticles(DLParticles.ASH.get(), mob.getX(), s.riseTo + 0.1D, mob.getZ(), 4, mob.getBbWidth() * 0.4D, 0.05D,
                mob.getBbWidth() * 0.4D, 0.02D);
        if (s.rise <= 0) {
            mob.setPos(mob.getX(), s.riseTo, mob.getZ());
            mob.noPhysics = false;
            mob.setNoGravity(s.hadNoGravity);
            level.sendParticles(DLParticles.EMBER.get(), mob.getX(), s.riseTo + 0.1D, mob.getZ(), 16, mob.getBbWidth() * 0.4D, 0.1D,
                    mob.getBbWidth() * 0.4D, 0.06D);
        }
    }

    /** Sink into the ground and back into the caller's shadow. */
    public static void sink(Mob mob) {
        State s = state(mob);
        if (s.busy()) {
            return;
        }
        s.sinkFrom = mob.getY();
        s.sink = 12;
        s.hadNoGravity = mob.isNoGravity();
        mob.noPhysics = true;
        mob.setNoGravity(true);
        mob.getNavigation().stop();
        Shadows.setTarget(mob, null);
        mob.ejectPassengers();
    }

    private static void sinkTick(Mob mob, State s, ServerLevel level) {
        s.sink--;
        double f = 1.0D - s.sink / 12.0D;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setPos(mob.getX(), s.sinkFrom - mob.getBbHeight() * f, mob.getZ());
        level.sendParticles(DLParticles.ASH.get(), mob.getX(), s.sinkFrom + 0.1D, mob.getZ(), 3, mob.getBbWidth() * 0.4D, 0.05D,
                mob.getBbWidth() * 0.4D, 0.01D);
        if (s.sink <= 0) {
            mob.noPhysics = false;
            mob.setNoGravity(s.hadNoGravity);
            mob.setPos(mob.getX(), s.sinkFrom, mob.getZ());
            LegionRecord r = Legion.recordOf(mob);
            if (r != null) {
                Legion.submerge(level, r, mob);
            } else {
                mob.discard();
            }
        }
    }

    // ----------------------------------------------------------------------------------------------- air swimming

    /** A fish, a squid or a dolphin out of the water moves through the air as if it were water. */
    private static void airSwim(Mob mob, State s, @Nullable ServerPlayer owner, @Nullable LivingEntity t) {
        mob.setNoGravity(true);
        Vec3 goal;
        if (t != null) {
            goal = t.position().add(0, t.getBbHeight() * 0.5D, 0);
        } else if (owner != null) {
            int slot = Math.floorMod(mob.getUUID().hashCode(), 6);
            double ang = owner.getYRot() * Math.PI / 180.0D + Math.PI * 0.5D + slot * 0.7D + mob.tickCount * 0.01D;
            goal = owner.position().add(Math.cos(ang) * 2.2D, 1.3D + (slot % 3) * 0.35D, Math.sin(ang) * 2.2D);
        } else {
            return;
        }
        Vec3 to = goal.subtract(mob.position());
        double d = to.length();
        if (owner != null && t == null && d > 24.0D) {
            ShadowFollowGoal.teleportNear(mob, owner);
            return;
        }
        double sp = t != null ? 0.32D : Mth.clamp(d * 0.08D, 0.0D, 0.3D);
        Vec3 v = d < 0.2D ? Vec3.ZERO : to.scale(sp / d);
        mob.setDeltaMovement(mob.getDeltaMovement().scale(0.5D).add(v.scale(0.5D)));
        if (v.lengthSqr() > 1.0E-4D) {
            float yaw = (float) (Math.toDegrees(Math.atan2(v.z, v.x)) - 90.0D);
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
        }
        if (t != null && d < mob.getBbWidth() * 0.5D + t.getBbWidth() * 0.5D + 1.0D && mob.tickCount % 20 == 0) {
            Arts.strike(mob, t, Arts.base(mob));
        }
    }

    /** For mount steering and the idle goal: is this one being ridden by its caller? */
    public static boolean riddenByOwner(Mob mob) {
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        return owner != null && mob.getFirstPassenger() == owner;
    }

    /** Ordered onto a target: it fights it even standing down. */
    public static void command(Mob mob, LivingEntity target, long now) {
        State s = state(mob);
        s.commandedUntil = now + 400L;
        Shadows.setTarget(mob, target);
    }

    static boolean vanillaRideable(Mob mob) {
        return mob instanceof AbstractHorse h && h.isSaddleable();
    }

    static BlockPos below(Mob mob) {
        return mob.blockPosition().below();
    }

    static boolean pathfinder(Mob mob) {
        return mob instanceof PathfinderMob;
    }
}
