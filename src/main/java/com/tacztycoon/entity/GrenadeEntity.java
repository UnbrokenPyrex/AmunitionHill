package com.tacztycoon.entity;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.item.GrenadeItem;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A thrown hand grenade: bounces off blocks and goes off when its fuse runs out. */
public class GrenadeEntity extends ThrowableItemProjectile {
    private static final int SMOKE_TICKS = 240;

    private int age;
    private int smokeLeft = -1;
    /** A fire support marker's smoke colour (0xRRGGBB), or -1 for a smoke grenade's screen. */
    private int markerRgb = -1;

    public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
        super(type, level);
    }

    public GrenadeEntity(Level level, LivingEntity thrower) {
        super(ModEntities.GRENADE.get(), thrower, level);
    }

    public GrenadeEntity(Level level, double x, double y, double z) {
        super(ModEntities.GRENADE.get(), x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.byName("frag_grenade");
    }

    public GrenadeItem.Kind kind() {
        return getItem().getItem() instanceof GrenadeItem g ? g.kind() : GrenadeItem.Kind.FRAG;
    }

    @Override
    protected float getGravity() {
        return 0.05F;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        Vec3 v = getDeltaMovement();
        Direction d = hit.getDirection();
        double x = v.x;
        double y = v.y;
        double z = v.z;
        switch (d.getAxis()) {
            case X -> {
                x = -x * 0.35;
                y *= 0.7;
                z *= 0.7;
            }
            case Y -> {
                y = -y * 0.3;
                x *= 0.6;
                z *= 0.6;
            }
            case Z -> {
                z = -z * 0.35;
                y *= 0.7;
                x *= 0.7;
            }
        }
        if (d == Direction.UP && Math.abs(y) < 0.08) {
            y = 0;
        }
        if (v.lengthSqr() > 0.04 && !level().isClientSide) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.NEUTRAL, 0.5F, 1.4F);
        }
        setDeltaMovement(x, y, z);
        Vec3 at = hit.getLocation();
        setPos(at.x + d.getStepX() * 0.06, at.y + d.getStepY() * 0.06, at.z + d.getStepZ() * 0.06);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        setDeltaMovement(getDeltaMovement().scale(-0.15));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result); // never discard on impact (unlike a snowball)
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (smokeLeft < 0 && tickCount % 3 == 0) {
                level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 0, 0.01, 0);
            }
            return;
        }
        if (smokeLeft >= 0) {
            smoke();
            return;
        }
        age++;
        // an enemy's grenade marks its blast area on the ground while the fuse burns: get out of the ring
        if (getOwner() instanceof com.tacztycoon.entity.enemy.TycoonEnemy && age % 4 == 0 && age > 6) {
            com.tacztycoon.entity.enemy.Telegraph.ring((ServerLevel) level(), position(), switch (kind()) {
                case FRAG -> 4.5D;
                case INCENDIARY -> 4.0D;
                default -> 5.0D;
            });
        }
        if (age >= kind().fuse) {
            detonate(kind());
        }
    }

    private Level.ExplosionInteraction blockInteraction() {
        return TycoonConfig.COMMON.grenadesBreakBlocks.get() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
    }

    private void detonate(GrenadeItem.Kind kind) {
        ServerLevel level = (ServerLevel) level();
        switch (kind) {
            case FRAG -> {
                level.explode(this, damageSources().explosion(this, getOwner()), null, getX(), getY(0.1), getZ(), 3.2F, false, blockInteraction());
                discard();
            }
            case INCENDIARY -> {
                level.explode(this, damageSources().explosion(this, getOwner()), null, getX(), getY(0.1), getZ(), 1.2F, false, Level.ExplosionInteraction.NONE);
                level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.3, getZ(), 80, 1.6, 0.4, 1.6, 0.05);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 1.0F, 0.8F);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.0))) {
                    if (e.distanceToSqr(this) <= 16.0) {
                        e.setSecondsOnFire(8);
                    }
                }
                if (TycoonConfig.COMMON.incendiaryPlacesFire.get()) {
                    BlockPos center = blockPosition();
                    for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 1, 2))) {
                        if (pos.distSqr(center) <= 6.5 && level.isEmptyBlock(pos) && level.random.nextFloat() < 0.7F
                                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
                        }
                    }
                }
                discard();
            }
            case MANA -> {
                // a burst of raw mana: it tears at what is hostile within five blocks (gate creatures most), marks and
                // slows it, and mends whoever threw it a little
                level.sendParticles(ParticleTypes.FLASH, getX(), getY() + 0.3, getZ(), 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.3, getZ(), 90, 1.8, 0.6, 1.8, 0.12);
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45F, 0.9F, 1.0F), 1.6F),
                        getX(), getY() + 0.5, getZ(), 70, 2.2, 0.8, 2.2, 0.0);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 2.5F, 0.6F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 0.7F, 1.7F);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0))) {
                    if (e == getOwner() || e.distanceToSqr(this) > 25.0 || !(e instanceof net.minecraft.world.entity.monster.Enemy)
                            || e.getPersistentData().contains("dusklegion_shadow")) {
                        continue;
                    }
                    float dmg = 10.0F + (com.tacztycoon.enchant.GunEnchantEvents.gateCreature(e) ? 8.0F : 0.0F);
                    e.hurt(damageSources().indirectMagic(this, getOwner()), dmg);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                }
                if (getOwner() instanceof LivingEntity thrower && thrower.distanceToSqr(this) < 64.0) {
                    thrower.heal(4.0F);
                }
                // the thrower's Dusk Legion shadows in the burst drink it in: mended, and quicker for a moment
                Entity thrownBy = getOwner();
                for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6.0),
                        s -> s.isAlive() && com.tacztycoon.compat.DuskShadows.ownedBy(s, thrownBy))) {
                    ally.heal(Math.max(4.0F, ally.getMaxHealth() * 0.2F));
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0));
                    level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + ally.getBbHeight() * 0.6, ally.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
                }
                discard();
            }
            case FLASHBANG -> {
                level.sendParticles(ParticleTypes.FLASH, getX(), getY() + 0.2, getZ(), 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.2, getZ(), 30, 0.3, 0.3, 0.3, 0.25);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 3.0F, 1.6F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.0F, 1.8F);
                Vec3 at = position().add(0, 0.2, 0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16.0))) {
                    double dist = e.distanceTo(this);
                    if (dist > 16.0) {
                        continue;
                    }
                    HitResult sight = level.clip(new ClipContext(e.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
                    if (sight.getType() != HitResult.Type.MISS) {
                        continue;
                    }
                    float f = (float) (1.0 - dist / 16.0);
                    int ticks = 40 + (int) (120 * f);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0), getOwner());
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, e instanceof Player ? 0 : 3), getOwner());
                    if (e instanceof Player) {
                        e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, ticks + 40, 0), getOwner());
                    } else {
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1), getOwner());
                        if (e instanceof Mob mob) {
                            mob.setTarget(null);
                            mob.getNavigation().stop();
                        }
                    }
                }
                discard();
            }
            case CRYO -> {
                // flash-freezes everything nearby
                level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.4, getZ(), 120, 2.0, 0.8, 2.0, 0.08);
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()), getX(), getY() + 0.3, getZ(), 40, 1.2, 0.4, 1.2, 0.2);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.2F, 0.6F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.POWDER_SNOW_PLACE, SoundSource.NEUTRAL, 1.0F, 0.5F);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0))) {
                    if (e.distanceToSqr(this) > 25.0 || spared(e) || behindWall(e)) {
                        continue;
                    }
                    e.hurt(damageSources().freeze(), 4.0F);
                    if (e.canFreeze()) {
                        e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze() + 160));
                    }
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 2), getOwner());
                    e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 120, 1), getOwner());
                }
                discard();
            }
            case SHOCK -> {
                // an EMP-style burst: chain lightning to everything in range, stunning mobs
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.4, getZ(), 120, 2.2, 1.0, 2.2, 0.6);
                level.sendParticles(ParticleTypes.FLASH, getX(), getY() + 0.3, getZ(), 1, 0, 0, 0, 0);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, 1.0F, 1.6F);
                Vec3 at = position().add(0, 0.3, 0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0))) {
                    if (e.distanceToSqr(this) > 25.0 || spared(e) || behindWall(e)) {
                        continue;
                    }
                    Vec3 to = e.position().add(0, e.getBbHeight() * 0.6, 0);
                    Vec3 d = to.subtract(at);
                    int steps = Math.max(3, (int) (d.length() * 3));
                    for (int i = 0; i <= steps; i++) {
                        Vec3 p = at.add(d.scale(i / (double) steps));
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
                    }
                    Entity owner = getOwner();
                    e.hurt(owner == null ? damageSources().magic() : damageSources().indirectMagic(this, owner),
                            e.isInWaterRainOrBubble() ? 9.0F : 6.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4), owner);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1), owner);
                    if (e instanceof Mob mob) {
                        mob.getNavigation().stop();
                    }
                }
                discard();
            }
            case AIRSTRIKE, ARTILLERY, SUPPLY -> {
                markerRgb = kind == GrenadeItem.Kind.AIRSTRIKE ? 0xE8281E : kind == GrenadeItem.Kind.ARTILLERY ? 0xF08A18 : 0x3ED84A;
                smokeLeft = 220;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0F, 1.2F);
                com.tacztycoon.support.FireSupport.call(level, kind, position(), getOwner());
            }
            case SMOKE -> {
                smokeLeft = SMOKE_TICKS;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0F, 0.6F);
            }
        }
    }

    /** The thrower's own pets, allies and (unless the config says otherwise) other players are spared area effects. */
    /** True when a solid wall stands between the blast and this entity: the frost and the arcs do not go through it. */
    private boolean behindWall(LivingEntity e) {
        return level().clip(new net.minecraft.world.level.ClipContext(position().add(0, 0.3, 0), e.position().add(0, e.getBbHeight() * 0.6, 0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
                .getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private boolean spared(LivingEntity e) {
        Entity owner = getOwner();
        if (owner == null) {
            return false;
        }
        if (e == owner) {
            return false; // a grenade at your feet still gets you
        }
        if (e.isAlliedTo(owner) || (e instanceof net.minecraft.world.entity.TamableAnimal pet && owner instanceof LivingEntity lo && pet.isOwnedBy(lo))
                || com.tacztycoon.compat.DuskShadows.ownedBy(e, owner)) {
            return true;
        }
        return e instanceof Player && !TycoonConfig.COMMON.elementsHitPlayers.get();
    }

    private void smoke() {
        ServerLevel level = (ServerLevel) level();
        smokeLeft--;
        if (markerRgb >= 0) {
            // a tall column of coloured signal smoke, seen from far off; no smoke screen
            com.tacztycoon.support.FireSupport.signalSmoke(level, position().add(0.0D, 0.25D, 0.0D), markerRgb, smokeLeft % 2 == 0 ? 2 : 1);
            if (smokeLeft <= 0) {
                discard();
            }
            return;
        }
        if (smokeLeft % 2 == 0) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3, getZ(), 4, 1.4, 0.6, 1.4, 0.012);
        }
        if (smokeLeft % 20 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0))) {
                if (e.distanceToSqr(this) <= 25.0) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, true, false));
                    if (e instanceof Mob mob) {
                        mob.setTarget(null);
                    }
                }
            }
        }
        if (smokeLeft <= 0) {
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Age", age);
        tag.putInt("Smoke", smokeLeft);
        tag.putInt("Marker", markerRgb);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        age = tag.getInt("Age");
        smokeLeft = tag.contains("Smoke") ? tag.getInt("Smoke") : -1;
        markerRgb = tag.contains("Marker") ? tag.getInt("Marker") : -1;
    }
}
