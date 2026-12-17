package com.dusklegion.shadow;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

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
        if (--recheck > 0) {
            return false;
        }
        recheck = 10;
        chosen = pick();
        return chosen != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (chosen == null || !Shadows.mayAttack(mob, chosen) || mob.distanceToSqr(chosen) > 40.0D * 40.0D) {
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
    private LivingEntity pick() {
        ServerPlayer owner = Shadows.ownerPlayer(mob);
        if (owner != null && owner.level() == mob.level()) {
            LivingEntity hurtBy = owner.getLastHurtByMob();
            if (hurtBy != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 200 && Shadows.mayAttack(mob, hurtBy)) {
                return hurtBy;
            }
            LivingEntity hit = owner.getLastHurtMob();
            if (hit != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 200 && Shadows.mayAttack(mob, hit)) {
                return hit;
            }
        }
        // hostiles near the caller (or near the shadow, with no caller about): those going for the caller's side first
        LivingEntity centre = owner != null && owner.level() == mob.level() && owner.distanceToSqr(mob) < 48.0D * 48.0D ? owner : mob;
        AABB box = centre.getBoundingBox().inflate(16.0D, 6.0D, 16.0D);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Mob m : mob.level().getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && Shadows.mayAttack(mob, m)
                && !Shadows.isShadow(m))) {
            double score = m.distanceToSqr(mob);
            LivingEntity t = m.getTarget();
            if (t != null && (t == owner || Shadows.allied(t, mob))) {
                score *= 0.25D; // already fighting our side
            }
            if (score < bestScore && mob.getSensing().hasLineOfSight(m) || (score < bestScore && m.distanceToSqr(mob) < 36.0D)) {
                best = m;
                bestScore = score;
            }
        }
        return best;
    }
}
