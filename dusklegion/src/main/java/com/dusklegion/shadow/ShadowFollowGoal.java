package com.dusklegion.shadow;

import com.dusklegion.data.Profile;
import com.dusklegion.nature.Natures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * What a shadow does with nothing to fight: it keeps to its caller (or to the post it guards) in its own way, by its
 * temper. A wolf keeps at heel; a zombie prowls behind and watches the flanks; a fox or a spider ranges ahead, nose to
 * the ground, and comes back; a cow or a sheep ambles about and grazes; a skeleton or a golem takes up a post and keeps
 * watch outward; a bat or a vex circles overhead. Each glances where its caller looks. Left far behind, it catches up
 * through the dark.
 */
public class ShadowFollowGoal extends Goal {
    private final PathfinderMob mob;
    private ServerPlayer owner;
    private int repath;
    private Vec3 spot;
    private long nextPick;
    private double sweep;

    public ShadowFollowGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        owner = Shadows.ownerPlayer(mob);
        if (owner == null || owner.level() != mob.level() || owner.isSpectator() || mob.getTarget() != null || Mind.riddenByOwner(mob)) {
            return false;
        }
        Mind.State s = Mind.peek(mob);
        return s == null || !s.busy() && s.dash <= 0;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        repath = 0;
        nextPick = 0;
        spot = null;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        Profile p = Shadows.profileOf(mob);
        Stance stance = p == null ? Stance.ESCORT : p.stance();
        Vec3 anchor = owner.position();
        if (stance == Stance.GUARD && p.post != null && p.postDim.equals(mob.level().dimension().location().toString())) {
            anchor = Vec3.atBottomCenterOf(p.post);
        } else if (mob.distanceToSqr(owner) > 28.0D * 28.0D) {
            teleportNear(mob, owner);
            return;
        }
        if (stance == Stance.GUARD && mob.position().distanceToSqr(anchor) > 30.0D * 30.0D) {
            BlockPos at = BlockPos.containing(anchor);
            mob.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, mob.getYRot(), mob.getXRot());
            Legion.puff(mob, true);
            return;
        }
        long now = mob.level().getGameTime();
        int slot = Math.floorMod(mob.getUUID().hashCode(), 8);
        String temper = Natures.of(mob).temper();
        double wide = stance == Stance.HUNT ? 1.7D : 1.0D;
        double ownerSpeed = owner.getDeltaMovement().horizontalDistance();
        boolean guarding = stance == Stance.GUARD;
        if (guarding && !"hover".equals(temper)) {
            temper = "sentinel";
        }
        Vec3 want = anchor;
        boolean lookOut = false;
        // its calling sets its place in the line while it walks with its caller: shields ahead, healers and marksmen behind
        Calling calling = Callings.of(mob);
        Vec3 line = guarding || stance == Stance.LURK || "hover".equals(temper) || "swim".equals(temper) ? null
                : lineSpot(calling, anchor, slot);
        if (line != null) {
            want = line;
            lookOut = calling == Calling.BULWARK || calling == Calling.DEADEYE || calling == Calling.ARCANIST;
        }
        switch (line != null ? "lined" : temper) {
            case "lined" -> {
            }
            case "heel" -> want = beside(anchor, slot, 1.8D);
            case "scout" -> {
                if (spot == null || now >= nextPick || mob.position().distanceToSqr(spot) < 2.0D) {
                    Vec3 look = owner.getLookAngle();
                    Vec3 ahead = new Vec3(look.x, 0, look.z).normalize();
                    double dist = (7.0D + mob.getRandom().nextDouble() * 7.0D) * wide;
                    double lat = (mob.getRandom().nextDouble() - 0.5D) * 10.0D * wide;
                    spot = anchor.add(ahead.scale(dist)).add(-ahead.z * lat, 0, ahead.x * lat);
                    nextPick = now + 80 + mob.getRandom().nextInt(80);
                }
                want = spot;
                lookOut = true;
            }
            case "graze" -> {
                if (spot == null || now >= nextPick || spot.distanceToSqr(anchor) > 100.0D) {
                    double a = mob.getRandom().nextDouble() * Math.PI * 2.0D;
                    double r = (2.5D + mob.getRandom().nextDouble() * 4.0D) * wide;
                    spot = anchor.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    nextPick = now + 100 + mob.getRandom().nextInt(120);
                }
                want = spot;
                if (mob.position().distanceToSqr(spot) < 2.5D && mob.getRandom().nextInt(120) == 0 && mob instanceof Sheep
                        && mob.level() instanceof ServerLevel sl) {
                    sl.broadcastEntityEvent(mob, (byte) 10); // the grazing animation (no grass is eaten)
                }
            }
            case "sentinel" -> {
                double a = slot * Math.PI / 4.0D;
                double r = (guarding ? 4.0D : 4.5D) * wide;
                want = anchor.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                lookOut = true;
            }
            case "hover" -> {
                double a = slot * Math.PI / 4.0D + now * 0.03D;
                want = anchor.add(Math.cos(a) * 3.2D, 2.6D + (slot % 3) * 0.6D, Math.sin(a) * 3.2D);
            }
            default -> {
                // stalk: a few steps behind while the caller moves; a loose ring facing outward while they stand
                if (ownerSpeed > 0.05D && !guarding) {
                    Vec3 back = new Vec3(-Math.sin(-owner.getYRot() * Math.PI / 180.0D), 0, -Math.cos(-owner.getYRot() * Math.PI / 180.0D));
                    Vec3 side = new Vec3(-back.z, 0, back.x);
                    want = anchor.add(back.scale(3.0D + (slot % 3))).add(side.scale((slot % 2 == 0 ? 1 : -1) * (1.0D + slot % 3)));
                } else {
                    double a = slot * Math.PI / 4.0D + 0.4D;
                    want = anchor.add(Math.cos(a) * 3.5D, 0, Math.sin(a) * 3.5D);
                    lookOut = true;
                }
            }
        }
        double far = mob.position().distanceToSqr(want);
        if (--repath <= 0) {
            repath = 10;
            if (far > 2.2D) {
                mob.getNavigation().moveTo(want.x, want.y, want.z, far > 64.0D ? 1.35D : 1.05D);
            }
        }
        // where to look: outward on watch, at its caller now and then, and where its caller looks when they look hard at something
        if (lookOut && far < 4.0D) {
            sweep += 0.02D;
            Vec3 out = want.subtract(anchor);
            double base = Math.atan2(out.z, out.x) + Math.sin(sweep + slot) * 0.6D;
            mob.getLookControl().setLookAt(mob.getX() + Math.cos(base) * 8.0D, mob.getEyeY(), mob.getZ() + Math.sin(base) * 8.0D, 10.0F, 20.0F);
        } else if (mob.getRandom().nextInt(4) == 0) {
            Vec3 gaze = owner.getEyePosition().add(owner.getLookAngle().scale(12.0D));
            mob.getLookControl().setLookAt(gaze.x, gaze.y, gaze.z, 10.0F, 20.0F);
        } else if (far > 4.0D) {
            mob.getLookControl().setLookAt(want.x, want.y + mob.getEyeHeight(), want.z, 10.0F, 20.0F);
        }
    }

    /** Where its calling puts it in the line round its caller (null: it keeps its own way). */
    private Vec3 lineSpot(Calling calling, Vec3 anchor, int slot) {
        double yaw = owner.getYRot() * Math.PI / 180.0D;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
        int lane = (slot % 3) - 1;
        switch (calling) {
            case BULWARK -> {
                return anchor.add(fwd.scale(3.0D)).add(side.scale(lane * 2.2D));
            }
            case MENDER -> {
                // to whoever of its side is hurt worst, standing a little behind them; else close behind its caller
                net.minecraft.world.entity.LivingEntity hurt = null;
                float worst = 0.9F;
                for (net.minecraft.world.entity.LivingEntity a : com.dusklegion.nature.Arts.allies(mob, owner, 16.0D)) {
                    float f = a.getHealth() / Math.max(1.0F, a.getMaxHealth());
                    if (a != mob && f < worst) {
                        worst = f;
                        hurt = a;
                    }
                }
                if (hurt != null) {
                    Vec3 back = anchor.subtract(hurt.position());
                    back = back.lengthSqr() < 1.0E-3D ? fwd.scale(-1.0D) : new Vec3(back.x, 0, back.z).normalize();
                    return hurt.position().add(back.scale(2.5D));
                }
                return anchor.add(fwd.scale(-1.8D)).add(side.scale(lane * 1.5D));
            }
            case DEADEYE, ARCANIST -> {
                return anchor.add(fwd.scale(-5.0D)).add(side.scale(lane * 3.0D));
            }
            case HERALD -> {
                return anchor.add(side.scale(slot % 2 == 0 ? 1.8D : -1.8D));
            }
            default -> {
                return null;
            }
        }
    }

    private Vec3 beside(Vec3 anchor, int slot, double r) {
        double yaw = owner.getYRot() * Math.PI / 180.0D;
        double a = yaw + (slot % 2 == 0 ? 1 : -1) * (Math.PI * 0.6D + (slot / 2) * 0.25D) + Math.PI / 2.0D;
        return anchor.add(Math.cos(a) * (r + (slot / 2) * 0.7D), 0, Math.sin(a) * (r + (slot / 2) * 0.7D));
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
