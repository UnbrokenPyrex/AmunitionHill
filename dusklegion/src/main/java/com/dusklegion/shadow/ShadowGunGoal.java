package com.dusklegion.shadow;

import com.dusklegion.compat.TycoonBridge;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumSet;

/**
 * A shadow its caller handed a TaCZ gun fights with it: it keeps a shooting distance (closer when it cannot see its
 * target, back when too close, stepping sideways in between) and fires TaCZ Tycoon's short bursts. TaCZ Tycoon's own
 * armed undead keep their own way of fighting.
 */
public class ShadowGunGoal extends Goal {
    private final PathfinderMob mob;
    private int strafe;
    private boolean left;
    private int repath;

    public ShadowGunGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Holding a gun, and not one of TaCZ Tycoon's armed undead (they have their own gunfighting). */
    public static boolean armed(Mob mob) {
        return TycoonBridge.isGun(mob.getMainHandItem())
                && !"tacztycoon".equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()).getNamespace()));
    }

    /** Give it the goal now (it was just handed a gun). */
    public static void equip(Mob mob) {
        if (!(mob instanceof PathfinderMob pm)) {
            return;
        }
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) {
            if (w.getGoal() instanceof ShadowGunGoal) {
                return;
            }
        }
        mob.goalSelector.addGoal(1, new ShadowGunGoal(pm));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && armed(mob) && !Mind.riddenByOwner(mob);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void stop() {
        TycoonBridge.armedRest(mob);
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) {
            return;
        }
        double d = mob.distanceTo(t);
        boolean see = mob.getSensing().hasLineOfSight(t);
        boolean deadeye = Callings.of(mob) == Calling.DEADEYE;
        double far = deadeye ? 24.0D : 16.0D, near = deadeye ? 9.0D : 5.0D;
        mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        if (!see || d > far) {
            if (--repath <= 0) {
                repath = 10;
                mob.getNavigation().moveTo(t, 1.15D);
            }
        } else if (d < near) {
            Vec3 away = mob.position().subtract(t.position()).normalize().scale(4.0D);
            if (--repath <= 0) {
                repath = 10;
                mob.getNavigation().moveTo(mob.getX() + away.x, mob.getY(), mob.getZ() + away.z, 1.2D);
            }
        } else {
            mob.getNavigation().stop();
            if (--strafe <= 0) {
                strafe = 20 + mob.getRandom().nextInt(30);
                left = mob.getRandom().nextBoolean();
            }
            mob.getMoveControl().strafe(0.0F, left ? 0.4F : -0.4F);
        }
        if (see && d < 48.0D) {
            TycoonBridge.armedTick(mob, t);
        }
    }
}
