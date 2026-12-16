package com.tacztycoon.entity.enemy;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Lost its target (it hid for long enough that the mob forgot it): go to where it was last seen and look around for a
 * few seconds before giving up. Not in horde waves, which are told where their players are.
 */
public class SearchGoal extends Goal {
    private final TycoonEnemy mob;
    private Vec3 spot = Vec3.ZERO;
    private int ticks;
    private int looking;

    public SearchGoal(TycoonEnemy mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        Vec3 last = mob.lastSeenPos();
        return TycoonConfig.COMMON.enemyTactics.get() && mob.getTarget() == null && mob.wave() == null && mob.hasGun()
                && last != null && mob.level().getGameTime() - mob.lastSeenTick() < 600L;
    }

    @Override
    public boolean canContinueToUse() {
        return mob.getTarget() == null && mob.lastSeenPos() != null && ticks < 240;
    }

    @Override
    public void start() {
        spot = mob.lastSeenPos();
        ticks = 0;
        looking = 0;
        mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0D);
        Tactics.log("hunt", "{} lost its target and goes to search where it last saw it ({})", mob.kind().id, Tactics.at(spot));
    }

    @Override
    public void tick() {
        ticks++;
        double dx = mob.getX() - spot.x, dz = mob.getZ() - spot.z;
        boolean there = dx * dx + dz * dz < 4.0D || (ticks > 20 && mob.getNavigation().isDone());
        if (!there) {
            if (ticks % 20 == 0) {
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0D);
            }
            return;
        }
        // look round the corners
        if (looking++ % 25 == 0) {
            double a = mob.getRandom().nextDouble() * Math.PI * 2.0D;
            mob.getLookControl().setLookAt(mob.getX() + Math.cos(a) * 8.0D, mob.getEyeY(), mob.getZ() + Math.sin(a) * 8.0D);
        }
        if (looking > 90) {
            mob.forgetSighting();
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        if (mob.getTarget() == null) {
            mob.forgetSighting();
        }
    }
}
