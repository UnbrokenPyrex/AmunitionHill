package com.dusklegion.shadow;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * A shadow's choice of enemy, in order: whatever is hurting its caller, whatever its caller is fighting, a hostile
 * going for its caller or its legion, then the nearest hostile close by. Re-chosen every second, so a threat to the
 * caller always comes first.
 */
public class ShadowTargetGoal extends Goal {
    private final Mob mob;
    @Nullable
    private LivingEntity chosen;
    private int recheck;

    public ShadowTargetGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (--recheck > 0 || Mind.riddenByOwner(mob)) {
            return false;
        }
        recheck = 10;
        chosen = pick();
        return chosen != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (chosen == null || !Shadows.mayAttack(mob, chosen) || mob.distanceToSqr(chosen) > 48.0D * 48.0D || Mind.riddenByOwner(mob)) {
            return false;
        }
        // a guard does not chase far from its post
        Vec3 post = post();
        if (post != null && chosen.position().distanceToSqr(post) > 30.0D * 30.0D) {
            return false;
        }
        if (++recheck >= 20) {
            recheck = 0;
            LivingEntity better = pick();
            if (better != null && better != chosen && urgent(better)) {
                chosen = better;
                Shadows.setTarget(mob, chosen);
            }
        }
        return true;
    }

    @Override
    public void start() {
        Shadows.setTarget(mob, chosen);
    }

    @Override
    public void stop() {
        chosen = null;
        Shadows.setTarget(mob, null);
        recheck = 10;
    }

    /** Hurting or going for the caller: worth switching to. */
    private boolean urgent(LivingEntity e) {
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        return owner != null && (owner.getLastHurtByMob() == e || (e instanceof Mob m && m.getTarget() == owner));
    }

    @Nullable
    private Vec3 post() {
        com.dusklegion.data.Profile p = Shadows.profileOf(mob);
        if (p == null || p.stance() != Stance.GUARD || p.post == null || Shadows.ownerPlayer(mob) == null
                || !p.postDim.equals(mob.level().dimension().location().toString())) {
            return null;
        }
        return Vec3.atBottomCenterOf(p.post);
    }

    /**
     * By stance. Standing down: only what struck its caller or itself. Escort and Lurk: also what its caller fights and
     * hostiles within 16 blocks of the caller. Hunt: every hostile within 32. Guard: hostiles within 20 of its post.
     */
    @Nullable
    private LivingEntity pick() {
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        if (owner != null && owner.level() != mob.level()) {
            owner = null;
        }
        Stance stance = owner == null ? Stance.ESCORT : Mind.stanceOf(mob);
        Vec3 post = post();
        if (owner != null) {
            LivingEntity hurtBy = owner.getLastHurtByMob();
            if (hurtBy != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 200 && Shadows.mayAttack(mob, hurtBy)
                    && (post == null || hurtBy.position().distanceToSqr(post) < 28.0D * 28.0D)) {
                return hurtBy;
            }
        }
        LivingEntity self = mob.getLastHurtByMob();
        if (self != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100 && Shadows.mayAttack(mob, self)) {
            return self;
        }
        if (stance == Stance.STAND_DOWN) {
            return null;
        }
        if (owner != null && post == null) {
            LivingEntity hit = owner.getLastHurtMob();
            if (hit != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 200 && Shadows.mayAttack(mob, hit)) {
                return hit;
            }
        }
        // hostiles round the caller (or the post, or the shadow itself with no caller about): those going for our side first
        double r = stance == Stance.HUNT ? 32.0D : post != null ? 20.0D : 16.0D;
        Vec3 c = post != null ? post : owner != null && owner.distanceToSqr(mob) < 48.0D * 48.0D ? owner.position() : mob.position();
        AABB box = new AABB(c.x - r, c.y - 8.0D, c.z - r, c.x + r, c.y + 8.0D, c.z + r);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Mob m : mob.level().getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && Shadows.mayAttack(mob, m)
                && !Shadows.isShadow(m))) {
            double score = m.distanceToSqr(mob);
            LivingEntity t = m.getTarget();
            if (t != null && (t == owner || Shadows.allied(t, mob))) {
                score *= 0.25D; // already fighting our side
            }
            boolean reachable = stance == Stance.HUNT || mob.getSensing().hasLineOfSight(m) || m.distanceToSqr(mob) < 36.0D;
            if (score < bestScore && reachable) {
                best = m;
                bestScore = score;
            }
        }
        return best;
    }
}
