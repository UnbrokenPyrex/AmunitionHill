package com.dusklegion.shadow;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;

/**
 * Riding a shadow. Horses (and anything else Minecraft lets a rider steer) are steered by the game itself once tamed and
 * saddled; every other mount - a hoglin, a ravager, a polar bear, a llama - is steered here from the rider's keys:
 * it turns the way its rider looks and walks or runs with forward and back, and steps up a full block.
 */
public final class Mounts {
    private Mounts() {
    }

    /** Make a shadow ready to carry its caller. */
    public static void prepare(Mob mob, ServerPlayer rider) {
        if (mob instanceof AbstractHorse h && h.isSaddleable()) {
            h.setTamed(true);
            if (!h.isSaddled()) {
                h.equipSaddle(null);
            }
        }
        mob.setMaxUpStep(1.05F);
        mob.getNavigation().stop();
        Shadows.setTarget(mob, null);
    }

    public static void mount(Mob mob, ServerPlayer rider) {
        prepare(mob, rider);
        rider.startRiding(mob, true);
    }

    /** One tick of carrying its caller (mounts the game does not steer). */
    static void drive(Mob mob, ServerPlayer rider) {
        if (Mind.vanillaRideable(mob)) {
            return;
        }
        mob.getNavigation().stop();
        float yaw = rider.getYRot();
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        double fwd = Mth.clamp(rider.zza, -1.0F, 1.0F);
        double side = Mth.clamp(rider.xxa, -1.0F, 1.0F) * 0.6D;
        if (fwd < 0.0D) {
            fwd *= 0.45D;
        }
        double base = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double sp = Mth.clamp(base * 2.2D, 0.16D, 0.42D);
        double rad = yaw * Math.PI / 180.0D;
        double sin = Math.sin(rad), cos = Math.cos(rad);
        Vec3 v = new Vec3(side * cos - fwd * sin, 0.0D, fwd * cos + side * sin).scale(sp);
        Vec3 cur = mob.getDeltaMovement();
        mob.setDeltaMovement(v.x, cur.y, v.z);
        mob.setMaxUpStep(1.05F);
        mob.hasImpulse = true;
        if (mob.isInLava() && rider.isPassenger()) {
            rider.clearFire();
        }
    }
}
