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
        // a Mender fights only what comes close (or strikes it), and goes back to its work once that is gone
        if (!Shadows.isTransient(mob) && Callings.of(mob) == Calling.MENDER && chosen.distanceToSqr(mob) > 10.0D * 10.0D
                && mob.tickCount - mob.getLastHurtByMobTimestamp() > 100) {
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
        Calling calling = Shadows.isTransient(mob) ? Calling.REAVER : Callings.of(mob);
        if (stance == Stance.STAND_DOWN) {
            return null;
        }
        boolean mender = calling == Calling.MENDER;
        if (owner != null && post == null && !mender) {
            LivingEntity hit = owner.getLastHurtMob();
            if (hit != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 200 && Shadows.mayAttack(mob, hit)) {
                return hit;
            }
        }
        // hostiles round the caller (or the post, or the shadow itself with no caller about): those going for our side first
        double r = mender ? 7.0D : stance == Stance.HUNT ? 32.0D : post != null ? 20.0D : 16.0D;
        Vec3 c = mender ? mob.position() : post != null ? post
                : owner != null && owner.distanceToSqr(mob) < 48.0D * 48.0D ? owner.position() : mob.position();
        AABB box = new AABB(c.x - r, c.y - 8.0D, c.z - r, c.x + r, c.y + 8.0D, c.z + r);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Mob m : mob.level().getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && Shadows.mayAttack(mob, m)
                && !Shadows.isShadow(m))) {
            double score = m.distanceToSqr(mob);
            LivingEntity t = m.getTarget();
            boolean onUs = t != null && (t == owner || Shadows.allied(t, mob));
            if (onUs) {
                score *= 0.25D; // already fighting our side
            }
            // each calling has its own eye: the shield for what goes for its side, the knife for shooters and the weak and
            // what goes for them, the marksman for the strongest
            switch (calling) {
                case BULWARK -> score *= onUs && t != mob ? 0.4D : 1.0D;
                case STALKER -> {
                    boolean shoots = m instanceof net.minecraft.world.entity.monster.RangedAttackMob
                            || String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(m.getMainHandItem().getItem())).startsWith("tacz:");
                    boolean onSoft = t instanceof Mob tm && Shadows.isShadow(tm) && !Shadows.isTransient(tm)
                            && (Callings.of(tm) == Calling.MENDER || Callings.of(tm) == Calling.DEADEYE || Callings.of(tm) == Calling.ARCANIST);
                    score *= (shoots ? 0.3D : 1.0D) * (onSoft ? 0.3D : 1.0D) * (0.4D + 0.6D * m.getHealth() / Math.max(1.0F, m.getMaxHealth()));
                }
                case DEADEYE -> score *= m.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING) ? 0.3D : 40.0D / (40.0D + m.getMaxHealth());
                default -> {
                }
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
