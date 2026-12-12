package com.tacztycoon.entity.enemy;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Keeps a gunfighting distance from the target (closing in when it can't see it, backing off when too close,
 * strafing in between) and fires TaCZ bursts at it. Swaps to a rifle-butt swing at point-blank range.
 * <p>
 * Every burst is telegraphed, so dodging is a skill rather than luck: the mob stops and aims (a red laser and a rising
 * whine), then the aim locks with a muzzle flash and a chirp {@link #LOCK} ticks before the first shot. The burst goes
 * where the target was at the lock and then follows it only slowly, so stepping aside at the flash, or breaking line of
 * sight while it aims, beats it; standing still does not.
 */
public class GunAttackGoal extends Goal {
    private final TycoonEnemy mob;
    private int burstLeft;
    private int pause;
    private int reload;
    private int seeTime;
    private int strafeTime;
    private boolean strafeLeft;
    private boolean strafeBack;
    private int meleeCooldown;
    private int repath;
    /** Aim phase: ticks left, -1 when not aiming. */
    private int aimLeft = -1;
    private boolean firing;
    @javax.annotation.Nullable
    private Vec3 lockedAim;
    /** Where the burst is aimed right now: starts at the lock and creeps toward the target. */
    @javax.annotation.Nullable
    private Vec3 sweep;
    /** Ticks between the lock (flash and chirp) and the first shot. */
    public static final int LOCK = 8;
    /** How fast a burst follows a moving target, in blocks per tick (walking is about 0.22, sprinting 0.28). */
    private static final double SWEEP_SPEED = 0.12D;

    public GunAttackGoal(TycoonEnemy mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && mob.hasGun();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        burstLeft = burst();
        pause = 10 + mob.getRandom().nextInt(20);
        seeTime = 0;
        mob.setAggressive(true);
    }

    @Override
    public void stop() {
        cancelAim();
        mob.setAggressive(false);
        mob.getNavigation().stop();
        EnemyGuns.aim(mob, false);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** Where to aim for a clear shot (the chest, else the head), or null when no shot gets through without hitting a block. */
    @javax.annotation.Nullable
    private Vec3 clearShot(LivingEntity target) {
        Vec3 from = mob.getEyePosition();
        Vec3 chest = target.position().add(0, target.getBbHeight() * 0.6D, 0);
        if (clear(from, chest)) {
            return chest;
        }
        Vec3 head = target.getEyePosition();
        return clear(from, head) ? head : null;
    }

    private boolean clear(Vec3 from, Vec3 to) {
        // OUTLINE: the full shape of every block, so bars, fences, panes and leaves count as cover
        return mob.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, mob)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private int burst() {
        EnemyKind k = mob.kind();
        return k.burstMin + mob.getRandom().nextInt(k.burstMax - k.burstMin + 1);
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            return;
        }
        EnemyKind k = mob.kind();
        double dist = mob.distanceTo(target);
        // a shot needs a clear line from the muzzle to the target: seeing the target through iron bars, fences or leaves
        // (which TaCZ bullets fly through) is not enough, so walls with bars or fence windows protect the defenders
        Vec3 aim = mob.getSensing().hasLineOfSight(target) ? clearShot(target) : null;
        boolean sees = aim != null;
        seeTime = sees ? Math.min(seeTime + 1, 100) : Math.max(seeTime - 1, -60);
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // movement: walk in until it can see and is in range, then hold the band and strafe
        if (!sees || dist > k.maxRange) {
            if (--repath <= 0) {
                mob.getNavigation().moveTo(target, 1.05D);
                repath = 10;
            }
            strafeTime = 0;
        } else {
            mob.getNavigation().stop();
            if (++strafeTime >= 25 + mob.getRandom().nextInt(20)) {
                strafeTime = 0;
                if (mob.getRandom().nextFloat() < 0.35F) {
                    strafeLeft = !strafeLeft;
                }
            }
            strafeBack = dist < k.minRange;
            boolean forward = dist > k.maxRange * 0.75D;
            mob.getMoveControl().strafe(strafeBack ? -0.6F : (forward ? 0.4F : 0.0F), strafeLeft ? 0.45F : -0.45F);
            mob.lookAt(target, 30.0F, 30.0F);
        }

        // point blank: buttstroke
        if (meleeCooldown > 0) {
            meleeCooldown--;
        }
        if (dist < 2.2D + mob.getBbWidth() / 2 && meleeCooldown == 0 && aim != null) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(target);
            meleeCooldown = 20;
        }

        ItemStack gun = mob.getMainHandItem();
        if (reload > 0) {
            cancelAim();
            if (--reload == 0) {
                EnemyGuns.refill(gun);
                mob.redraw();
            }
            return;
        }
        if (!sees || seeTime < 6 || dist > k.maxRange + 6.0D || mob.suppressed() > 0) {
            // out of sight (you took cover) or pinned down: the aim is lost and has to start over
            cancelAim();
            EnemyGuns.aim(mob, false);
            return;
        }
        EnemyGuns.aim(mob, true);
        if (pause > 0) {
            pause--;
            return;
        }
        ServerLevel sl = (ServerLevel) mob.level();
        if (!firing) {
            if (aimLeft < 0) {
                // raise the gun: the laser and the whine start
                aimLeft = Math.max(LOCK + 4, (int) Math.round(k.windup() * TycoonConfig.COMMON.aimTimeScale.get()));
                lockedAim = null;
                sl.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), ModSounds.ENEMY_AIM.get(), SoundSource.HOSTILE,
                        (float) Math.max(1.0D, k.maxRange / 16.0D), 0.9F + mob.getRandom().nextFloat() * 0.2F);
            }
            // stand still while aiming
            mob.getNavigation().stop();
            mob.getMoveControl().strafe(0.0F, 0.0F);
            Vec3 muzzle = Telegraph.muzzle(mob);
            if (aimLeft > LOCK) {
                if (aimLeft % 2 == 0) {
                    Telegraph.laser(sl, muzzle, aim, false);
                }
            } else {
                if (lockedAim == null) {
                    lockedAim = aim;
                    Telegraph.glint(sl, muzzle);
                    sl.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), ModSounds.ENEMY_LOCK.get(), SoundSource.HOSTILE,
                            (float) Math.max(1.0D, k.maxRange / 16.0D), 1.0F);
                }
                if (aimLeft % 2 == 0) {
                    Telegraph.laser(sl, muzzle, lockedAim, true);
                }
            }
            if (--aimLeft > 0) {
                return;
            }
            aimLeft = -1;
            firing = true;
            sweep = lockedAim;
        }
        // the burst: starts where the target was at the lock, then follows it slowly
        Vec3 toward = aim.subtract(sweep);
        double step = toward.length();
        sweep = step <= SWEEP_SPEED ? aim : sweep.add(toward.scale(SWEEP_SPEED / step));
        Vec3 from = mob.getEyePosition();
        Vec3 d = sweep.subtract(from);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, flat) * Mth.RAD_TO_DEG);
        // a small, fixed spread: where the burst lands is decided by the lock, not by dice
        float err = k.spread * mob.spreadFactor() * 0.3F;
        yaw += (float) mob.getRandom().triangle(0.0D, err);
        pitch += (float) mob.getRandom().triangle(0.0D, err * 0.7D);
        String result = EnemyGuns.shoot(mob, pitch, yaw);
        switch (result) {
            case "SUCCESS" -> {
                mob.onShot();
                if (--burstLeft <= 0) {
                    burstLeft = burst();
                    pause = k.pauseMin + mob.getRandom().nextInt(k.pauseMax - k.pauseMin + 1);
                    cancelAim();
                }
            }
            case "NO_AMMO" -> {
                reload = 45 + mob.getRandom().nextInt(20);
                cancelAim();
                mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.HOSTILE, 0.8F, 0.8F);
            }
            case "NEED_BOLT" -> EnemyGuns.bolt(mob);
            case "NOT_DRAW", "NOT_GUN", "ERROR" -> {
                mob.redraw();
                pause = 10;
                cancelAim();
            }
            default -> {
                // cooling down, drawing, bolting: try again next tick
            }
        }
    }

    private void cancelAim() {
        aimLeft = -1;
        firing = false;
        lockedAim = null;
        sweep = null;
    }
}
