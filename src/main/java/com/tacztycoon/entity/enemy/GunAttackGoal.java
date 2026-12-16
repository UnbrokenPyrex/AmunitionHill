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
 * <p>
 * With enemies.tactics on, it also fights like a squad: after a burst it may duck behind cover (a spot its target cannot
 * see), reload there and step out to the side to shoot again; in a squad of three or more, one in three calls out and goes
 * round the side; and when it loses sight of its target it moves up to where it last saw it rather than straight at it.
 */
public class GunAttackGoal extends Goal {
    /** ENGAGE: hold the fighting distance and shoot. FLANK: go round the side. COVER/HOLD/PEEK: duck, wait, step out. */
    private enum State { ENGAGE, FLANK, COVER, HOLD, PEEK }

    private final TycoonEnemy mob;
    private State state = State.ENGAGE;
    private int stateTicks;
    @javax.annotation.Nullable
    private Tactics.Cover cover;
    @javax.annotation.Nullable
    private net.minecraft.core.BlockPos flankPos;
    /** Half way round, to keep the flank wide of the target; null once passed (or not needed). */
    @javax.annotation.Nullable
    private net.minecraft.core.BlockPos flankVia;
    private Vec3 squadCentre = Vec3.ZERO;
    private int squadSize;
    private boolean flankLeft;
    private int roleCheck;
    private int flankCooldown = 60;
    private int coverCooldown;
    private boolean coverWanted;
    private int hold;
    private int searchLog;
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
        state = State.ENGAGE;
        roleCheck = 5 + Math.floorMod(mob.getId(), 20);
    }

    @Override
    public void stop() {
        cancelAim();
        if (state == State.FLANK) {
            Tactics.log("flankstop", "{} stopped fighting while flanking (target {})", mob.kind().id,
                    mob.getTarget() == null ? "none" : mob.getTarget().isAlive() ? "alive, gun " + mob.hasGun() : "dead");
        }
        state = State.ENGAGE;
        cover = null;
        flankPos = null;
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
        if (mob.getSensing().hasLineOfSight(target)) {
            mob.sawTarget(target);
        }
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        boolean tactics = TycoonConfig.COMMON.enemyTactics.get();
        boolean low = mob.getHealth() < mob.getMaxHealth() * 0.35F;
        if (coverCooldown > 0) {
            coverCooldown--;
        }
        if (flankCooldown > 0) {
            flankCooldown--;
        }
        if (pause > 0) {
            pause--;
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

        // reloading goes on whatever else it is doing (in cover, ideally)
        ItemStack gun = mob.getMainHandItem();
        if (reload > 0 && --reload == 0) {
            EnemyGuns.refill(gun);
            mob.redraw();
        }

        if (tactics) {
            if (mob.consumeCoverRequest() && k.coverFactor() > 0.0D) {
                coverWanted = true; // shot at: get out of the line of fire
            }
            if (--roleCheck <= 0) {
                roleCheck = 20;
                considerFlank(target, dist);
            }
            if (state == State.FLANK && flankTick(target, dist)) {
                return;
            }
            if ((state == State.COVER || state == State.HOLD || state == State.PEEK) && coverTick(target, sees, gun)) {
                return;
            }
            if (state == State.ENGAGE && coverWanted && coverCooldown <= 0 && !firing && aimLeft < 0) {
                coverWanted = false;
                coverCooldown = 40;
                Tactics.Cover c = Tactics.findCover(mob, target, 8);
                if (c != null) {
                    cover = c;
                    enter(State.COVER);
                    cancelAim();
                    EnemyGuns.aim(mob, false);
                    return;
                }
            }
        } else if (state != State.ENGAGE) {
            enter(State.ENGAGE);
        }

        // movement: walk in until it can see and is in range, then hold the band and strafe
        if (!sees || dist > k.maxRange) {
            if (--repath <= 0) {
                Vec3 last = mob.lastSeenPos();
                long ago = mob.level().getGameTime() - mob.lastSeenTick();
                if (tactics && !sees && mob.wave() == null && last != null && ago < 300L && mob.position().distanceToSqr(last) > 4.0D) {
                    // lost sight: move up to where it last saw the target, rather than homing in on it
                    mob.getNavigation().moveTo(last.x, last.y, last.z, 1.05D);
                    if (searchLog++ == 0) {
                        Tactics.log("search", "{} lost sight of its target and moves up to where it last saw it ({})", k.id, Tactics.at(last));
                    }
                } else {
                    mob.getNavigation().moveTo(target, 1.05D);
                }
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
            strafeBack = dist < k.minRange * (low ? 1.5D : 1.0D);
            boolean forward = !low && dist > k.maxRange * 0.75D;
            mob.getMoveControl().strafe(strafeBack ? -0.6F : (forward ? 0.4F : 0.0F), strafeLeft ? 0.45F : -0.45F);
            mob.lookAt(target, 30.0F, 30.0F);
        }

        if (reload > 0) {
            cancelAim();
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
                    afterBurst(target);
                }
            }
            case "NO_AMMO" -> {
                reload = 45 + mob.getRandom().nextInt(20);
                cancelAim();
                coverWanted = k.coverFactor() > 0.0D; // reload behind cover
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

    private void enter(State next) {
        state = next;
        stateTicks = 0;
    }

    /** Chance to duck back into cover once a burst is done. */
    private void afterBurst(LivingEntity target) {
        if (!TycoonConfig.COMMON.enemyTactics.get()) {
            return;
        }
        EnemyKind k = mob.kind();
        double chance = TycoonConfig.COMMON.enemyCoverChance.get() * k.coverFactor()
                * (mob.wave() != null ? 0.6D : 1.0D) * (mob.getHealth() < mob.getMaxHealth() * 0.35F ? 1.6D : 1.0D);
        if (mob.getRandom().nextDouble() >= chance) {
            return;
        }
        // back to the same cover if it still hides it, else look for a new one
        if (cover != null && mob.position().distanceToSqr(Vec3.atBottomCenterOf(cover.pos())) < 64.0D
                && Tactics.coverAt(mob.level(), cover.pos(), target, mob)) {
            enter(State.COVER);
        } else {
            cover = null;
            coverWanted = true;
        }
    }

    private boolean atCover() {
        Vec3 c = Vec3.atBottomCenterOf(cover.pos());
        double dx = mob.getX() - c.x, dz = mob.getZ() - c.z;
        return dx * dx + dz * dz < 0.45D && Math.abs(mob.getY() - c.y) < 1.2D;
    }

    /** Cover: run to it, wait (reloading if the magazine is low), then step out to shoot. True while it is busy with that. */
    private boolean coverTick(LivingEntity target, boolean sees, ItemStack gun) {
        stateTicks++;
        EnemyKind k = mob.kind();
        if (cover == null) {
            enter(State.ENGAGE);
            return false;
        }
        switch (state) {
            case COVER -> {
                cancelAim();
                EnemyGuns.aim(mob, false);
                if (atCover()) {
                    mob.getNavigation().stop();
                    enter(State.HOLD);
                    hold = 25 + mob.getRandom().nextInt(30);
                    int left = gun.hasTag() ? gun.getTag().getInt("GunCurrentAmmoCount") : 0;
                    if (reload == 0 && left < EnemyGuns.magazine(gun) / 2) {
                        reload = 40 + mob.getRandom().nextInt(15);
                        hold = Math.max(hold, reload + 5);
                        mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON,
                                net.minecraft.sounds.SoundSource.HOSTILE, 0.8F, 0.8F);
                    }
                    Tactics.log("cover", "{} took cover at {} ({} blocks from its target, out of its sight{})", k.id,
                            Tactics.at(cover.pos()), Math.round(mob.distanceTo(target)), reload > 0 ? ", reloading" : "");
                    return true;
                }
                boolean moving = true;
                if (stateTicks == 1 || stateTicks % 10 == 0 || (stateTicks % 5 == 0 && mob.getNavigation().isDone())) {
                    Vec3 c = Vec3.atBottomCenterOf(cover.pos());
                    moving = mob.getNavigation().moveTo(c.x, c.y, c.z, 1.25D);
                }
                if (stateTicks > 80 || !moving) {
                    cover = null;
                    enter(State.ENGAGE);
                    return false;
                }
                return true;
            }
            case HOLD -> {
                cancelAim();
                EnemyGuns.aim(mob, false);
                mob.getNavigation().stop();
                mob.getMoveControl().strafe(0.0F, 0.0F);
                if (stateTicks > 5 && stateTicks % 5 == 0 && !Tactics.coverAt(mob.level(), cover.pos(), target, mob)) {
                    // the target moved round and can see it here: fight, and find better cover next time
                    cover = null;
                    coverWanted = true;
                    coverCooldown = 10;
                    enter(State.ENGAGE);
                    return false;
                }
                if (--hold > 0 || reload > 0) {
                    return true;
                }
                enter(State.PEEK);
                pause = Math.min(pause, 4);
                return true;
            }
            case PEEK -> {
                if (sees) {
                    mob.getNavigation().stop();
                    enter(State.ENGAGE);
                    Tactics.log("peek", "{} stepped out of cover to shoot", k.id);
                    return false;
                }
                cancelAim();
                if (stateTicks == 1 || stateTicks % 10 == 0) {
                    Vec3 to = cover.peek() != null ? cover.peek() : target.position();
                    mob.getNavigation().moveTo(to.x, to.y, to.z, 1.1D);
                }
                if (stateTicks > 60) {
                    enter(State.ENGAGE);
                    return false;
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Once a second: if this mob is one of its squad's flankers, pick a spot round the side and go. */
    private void considerFlank(LivingEntity target, double dist) {
        EnemyKind k = mob.kind();
        if (state != State.ENGAGE || flankCooldown > 0 || !TycoonConfig.COMMON.enemyFlanking.get() || !k.canFlank()
                || reload > 0 || firing || aimLeft >= 0 || dist < 8.0D) {
            return;
        }
        Tactics.Role role = Tactics.role(mob, target);
        if (!role.flanker()) {
            flankCooldown = 40;
            return;
        }
        flankCooldown = 200;
        net.minecraft.core.BlockPos spot = Tactics.flankSpot(mob, target, role.centre(), role.left());
        if (spot == null) {
            return;
        }
        flankPos = spot;
        flankVia = Tactics.flankWaypoint(mob, target, spot);
        flankLeft = role.left();
        squadCentre = role.centre();
        squadSize = role.size();
        cancelAim();
        EnemyGuns.aim(mob, false);
        enter(State.FLANK);
        Tactics.callout(mob);
        Tactics.log("flank", "{} flanks {} with a squad of {}, heading for {}", k.id, flankLeft ? "left" : "right", squadSize,
                Tactics.at(flankPos));
    }

    /** Going round the side: it does not stop to shoot until it gets there (or the target closes in). */
    private boolean flankTick(LivingEntity target, double dist) {
        stateTicks++;
        if (flankPos == null) {
            enter(State.ENGAGE);
            return false;
        }
        Vec3 spot = Vec3.atBottomCenterOf(flankPos);
        double dx = mob.getX() - spot.x, dz = mob.getZ() - spot.z;
        Vec3 goal = spot;
        if (flankVia != null) {
            Vec3 via = Vec3.atBottomCenterOf(flankVia);
            double vx = mob.getX() - via.x, vz = mob.getZ() - via.z;
            if (vx * vx + vz * vz < 9.0D || dx * dx + dz * dz < vx * vx + vz * vz) {
                flankVia = null; // round the bend: straight on to the spot
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.25D);
            } else {
                goal = via;
            }
        }
        if (dx * dx + dz * dz < 6.25D) {
            Tactics.log("flanked", "{} reached its flank, {} degrees round from its squad", mob.kind().id,
                    Math.round(Tactics.flankAngle(target.position(), squadCentre, mob.position())));
            flankPos = null;
            flankCooldown = 600;
            enter(State.ENGAGE);
            return false;
        }
        boolean moving = true;
        if (stateTicks == 1 || stateTicks % 20 == 0 || (stateTicks % 5 == 0 && mob.getNavigation().isDone())) {
            // a long way round comes as partial paths: keep asking until there is none at all
            moving = mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.25D);
        }
        // only a target right on top of it makes it stop and fight on the way
        if (dist < 4.5D || stateTicks > 300 || !moving) {
            Tactics.log("flankfail", "{} gave up its flank after {} ticks, {} blocks short ({})", mob.kind().id, stateTicks,
                    Math.round(Math.sqrt(dx * dx + dz * dz)), dist < 4.5D ? "its target is close" : !moving ? "no path" : "too long");
            flankPos = null;
            flankCooldown = 300;
            enter(State.ENGAGE);
            return false;
        }
        cancelAim();
        EnemyGuns.aim(mob, false);
        return true;
    }

    private void cancelAim() {
        aimLeft = -1;
        firing = false;
        lockedAim = null;
        sweep = null;
    }
}
