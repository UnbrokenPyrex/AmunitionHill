package com.dusklegion.shadow;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * For creatures that never fought (a cow, a villager-shaped thing, a fish): a shadow of one still closes in and strikes,
 * for damage drawn from its size and rank.
 */
public class ShadowStrikeGoal extends Goal {
    private final PathfinderMob mob;
    private int cooldown;
    private int repath;

    public ShadowStrikeGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive();
    }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) {
            return;
        }
        mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        if (--repath <= 0) {
            repath = 8;
            mob.getNavigation().moveTo(t, 1.3D);
        }
        if (cooldown > 0) {
            cooldown--;
        }
        double reach = mob.getBbWidth() * 0.5D + t.getBbWidth() * 0.5D + 1.1D;
        if (cooldown == 0 && mob.distanceToSqr(t) <= reach * reach) {
            cooldown = 20;
            mob.swing(InteractionHand.MAIN_HAND);
            float dmg = (2.0F + mob.getMaxHealth() * 0.12F);
            t.hurt(mob.damageSources().mobAttack(mob), Math.min(dmg, 30.0F));
        }
    }
}
