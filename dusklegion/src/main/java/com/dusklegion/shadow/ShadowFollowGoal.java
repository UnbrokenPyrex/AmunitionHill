package com.dusklegion.shadow;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

import java.util.EnumSet;

/** With nothing to fight, a shadow keeps close to its caller, and catches up through the dark if left far behind. */
public class ShadowFollowGoal extends Goal {
    private final PathfinderMob mob;
    private ServerPlayer owner;
    private int repath;

    public ShadowFollowGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        owner = Shadows.ownerPlayer(mob);
        return owner != null && owner.level() == mob.level() && !owner.isSpectator() && mob.getTarget() == null
                && mob.distanceToSqr(owner) > 7.0D * 7.0D;
    }

    @Override
    public boolean canContinueToUse() {
        return owner != null && owner.isAlive() && owner.level() == mob.level() && mob.getTarget() == null
                && mob.distanceToSqr(owner) > 3.5D * 3.5D;
    }

    @Override
    public void start() {
        repath = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        mob.getLookControl().setLookAt(owner, 10.0F, mob.getMaxHeadXRot());
        if (--repath > 0) {
            return;
        }
        repath = 10;
        if (mob.distanceToSqr(owner) > 26.0D * 26.0D) {
            teleportNear(mob, owner);
        } else {
            mob.getNavigation().moveTo(owner, 1.25D);
        }
    }

    /** Step out of the dark beside the caller: a free spot within a few blocks. */
    public static boolean teleportNear(net.minecraft.world.entity.Mob mob, ServerPlayer owner) {
        BlockPos base = owner.blockPosition();
        for (int i = 0; i < 16; i++) {
            int dx = mob.getRandom().nextInt(7) - 3, dz = mob.getRandom().nextInt(7) - 3;
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                continue;
            }
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos p = base.offset(dx, dy, dz);
                if (WalkNodeEvaluator.getBlockPathTypeStatic(mob.level(), p.mutable()) == BlockPathTypes.WALKABLE
                        && mob.level().noCollision(mob, mob.getBoundingBox().move(p.getX() + 0.5D - mob.getX(), p.getY() - mob.getY(),
                        p.getZ() + 0.5D - mob.getZ()))) {
                    Legion.puff(mob, false);
                    mob.moveTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, mob.getYRot(), mob.getXRot());
                    mob.getNavigation().stop();
                    Legion.puff(mob, true);
                    return true;
                }
            }
        }
        return false;
    }
}
