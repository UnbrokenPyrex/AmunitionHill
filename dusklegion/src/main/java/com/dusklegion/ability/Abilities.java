package com.dusklegion.ability;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Stat;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.shadow.Legion;
import com.dusklegion.shadow.Shadows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Casting the legion's arts (server side), and the lasting parts of a few of them (the veil, the soft landing). */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Abilities {
    /** Player -> game time the Ashen Veil lifts. */
    private static final Map<UUID, Long> VEILED = new HashMap<>();
    /** Player -> game time until which a fall does no harm (after a Shadow Step). */
    private static final Map<UUID, Long> SOFT_LANDING = new HashMap<>();
    private static int logged;

    private Abilities() {
    }

    private static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    /** Hold-X-and-press-a-number: use the ability in that slot of the bar. */
    public static void cast(ServerPlayer player, int slot) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (slot < 0 || slot >= Ability.SLOTS || player.isSpectator() || !player.isAlive()) {
            return;
        }
        Ability a = Ability.byId(p.slots[slot]);
        if (a == null) {
            deny(player, slot, "empty", 0);
            return;
        }
        if (!a.unlocked(p.level)) {
            deny(player, slot, "locked", a.level);
            return;
        }
        long now = now(player);
        long ready = p.ready.getOrDefault(a.id, 0L);
        if (ready > now) {
            deny(player, slot, "cooling", (int) ((ready - now + 19) / 20));
            return;
        }
        if (!player.isCreative() && p.umbra < a.cost) {
            deny(player, slot, "no_umbra", a.cost);
            return;
        }
        String fail = perform(a, player, p);
        if (fail != null) {
            deny(player, slot, fail, 0);
            return;
        }
        if (!player.isCreative()) {
            p.umbra -= a.cost;
            com.dusklegion.progress.DailyQuest.count(player, com.dusklegion.progress.QuestDef.Kind.UMBRA, null, a.cost);
        }
        com.dusklegion.progress.DailyQuest.count(player, com.dusklegion.progress.QuestDef.Kind.ABILITY, null, 1);
        int cd = a.cooldown(p);
        p.ready.put(a.id, now + cd);
        DuskData.dirty(player.server);
        Ascension.sync(player);
        DLNetwork.sendTo(player, new EventPacket(EventPacket.CAST, a.ordinal(), slot, cd, ""));
        if (logged++ < 20) {
            DuskLegion.LOGGER.info("Dusk Legion: {} used {} (cooldown {} s)", player.getScoreboardName(), a.id, cd / 20);
        }
    }

    private static void deny(ServerPlayer player, int slot, String why, int n) {
        if (logged++ < 20) {
            DuskLegion.LOGGER.info("Dusk Legion: {} could not use slot {}: {}", player.getScoreboardName(), slot + 1, why);
        }
        DLNetwork.sendTo(player, new EventPacket(EventPacket.CAST_DENIED, slot, n, 0.0F, why));
    }

    /** Does the thing; null if it worked, else the reason it could not (nothing is spent then). */
    @Nullable
    private static String perform(Ability a, ServerPlayer player, Profile p) {
        ServerLevel level = player.serverLevel();
        return switch (a) {
            case SHADOW_STEP -> step(player, level);
            case RALLYING_MARK -> mark(player, level);
            case ASHEN_VEIL -> veil(player, level, p);
            case EXCHANGE -> exchange(player, level, p);
            case DREAD_CRY -> cry(player, level, p);
            case UMBRAL_SURGE -> surge(player, level, p);
            case ARISE -> arise(player, level);
            case GRAVE_TIDE -> tide(player, level, p);
            case ECLIPSE -> eclipse(player, level, p);
        };
    }

    // ---------------------------------------------------------------------------------------------- the arts

    @Nullable
    private static String step(ServerPlayer player, ServerLevel level) {
        double reach = 12.0D;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double far = hit.getType() == HitResult.Type.MISS ? reach : Math.max(0.0D, hit.getLocation().distanceTo(eye) - 0.5D);
        Vec3 from = player.position();
        Vec3 to = null;
        for (double d = far; d >= 1.5D; d -= 0.5D) {
            Vec3 c = eye.add(look.scale(d));
            for (double up : new double[]{0.0D, 0.6D, 1.2D}) {
                Vec3 feet = new Vec3(c.x, c.y - player.getEyeHeight() + up, c.z);
                AABB box = player.getBoundingBox().move(feet.subtract(from));
                if (level.noCollision(player, box)) {
                    to = feet;
                    break;
                }
            }
            if (to != null) {
                break;
            }
        }
        if (to == null) {
            return "no_room";
        }
        trail(level, player, from.add(0, 1, 0), to.add(0, 1, 0));
        puff(level, player, from, false);
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        SOFT_LANDING.put(player.getUUID(), now(player) + 60L);
        puff(level, player, to, true);
        sound(level, from, SoundEvents.ENDERMAN_TELEPORT, 0.35F, 0.6F);
        sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 0.35F, 0.75F);
        return null;
    }

    /** Arise: the whole legion rises round its caller for thirty seconds, past the field limit. */
    @Nullable
    private static String arise(ServerPlayer player, ServerLevel level) {
        int n = com.dusklegion.shadow.Legion.arise(player);
        if (n == 0) {
            return "no_legion";
        }
        level.sendParticles(DLParticles.EMBER.get(), player.getX(), player.getY() + 0.1D, player.getZ(), 120, 4.0D, 0.1D, 4.0D, 0.08D);
        level.sendParticles(DLParticles.ASH.get(), player.getX(), player.getY() + 1.0D, player.getZ(), 80, 3.0D, 1.0D, 3.0D, 0.03D);
        player.displayClientMessage(Component.translatable("message.dusklegion.arise", n), true);
        return null;
    }

    @Nullable
    private static String mark(ServerPlayer player, ServerLevel level) {
        LivingEntity target = sighted(player, level, 48.0D);
        if (target == null) {
            return "no_target";
        }
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0, false, false));
        player.setLastHurtMob(target);
        int turned = 0;
        for (Mob shadow : shadowsOut(player, level, 64.0D)) {
            if (Shadows.mayAttack(shadow, target)) {
                com.dusklegion.shadow.Mind.command(shadow, target, now(player));
                turned++;
            }
        }
        level.sendParticles(DLParticles.EMBER.get(), target.getX(), target.getY() + target.getBbHeight() + 0.3D, target.getZ(), 24,
                target.getBbWidth() * 0.6D, 0.2D, target.getBbWidth() * 0.6D, 0.02D);
        sound(level, target.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 0.45F, 1.3F);
        player.displayClientMessage(Component.translatable("message.dusklegion.marked", target.getDisplayName(), turned), true);
        return null;
    }

    @Nullable
    private static String veil(ServerPlayer player, ServerLevel level, Profile p) {
        int ticks = 120 + 2 * p.stat(Stat.FOCUS);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0, false, false, true));
        VEILED.put(player.getUUID(), now(player) + ticks);
        for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40.0D), m -> m.getTarget() == player)) {
            Shadows.setTarget(m, null);
        }
        others(level, player, DLParticles.ASH.get(), player.getX(), player.getY() + 1.0D, player.getZ(), 50, 0.5D, 0.9D, 0.5D, 0.02D);
        others(level, player, ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.8D, player.getZ(), 16, 0.4D, 0.6D, 0.4D, 0.01D);
        // what the caster sees: ash curling off their own edges, low and to the sides
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(DLParticles.ASH.get(), false,
                player.getX(), player.getY() + 0.2D, player.getZ(), 1.2F, 0.1F, 1.2F, 0.01F, 24));
        sound(level, player.position(), SoundEvents.PHANTOM_FLAP, 0.45F, 0.5F);
        return null;
    }

    @Nullable
    private static String exchange(ServerPlayer player, ServerLevel level, Profile p) {
        Mob best = null;
        double bestDot = 0.80D;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (Mob s : shadowsOut(player, level, 40.0D)) {
            Vec3 to = s.position().add(0, s.getBbHeight() * 0.5D, 0).subtract(eye);
            double dot = look.dot(to.normalize());
            if (dot > bestDot) {
                bestDot = dot;
                best = s;
            }
        }
        if (best == null) {
            return "no_shadow";
        }
        Vec3 me = player.position();
        Vec3 it = best.position();
        puff(level, player, me, false);
        puff(level, player, it, false);
        best.teleportTo(me.x, me.y, me.z);
        best.getNavigation().stop();
        player.teleportTo(it.x, it.y, it.z);
        player.resetFallDistance();
        trail(level, player, me.add(0, 1, 0), it.add(0, 1, 0));
        sound(level, me, SoundEvents.ENDERMAN_TELEPORT, 0.35F, 1.25F);
        sound(level, it, SoundEvents.ENDERMAN_TELEPORT, 0.35F, 1.4F);
        return null;
    }

    @Nullable
    private static String cry(ServerPlayer player, ServerLevel level, Profile p) {
        double r = 10.0D + 0.1D * p.stat(Stat.DOMINION);
        int ticks = 120 + 4 * p.stat(Stat.DOMINION);
        int hit = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r),
                e -> e instanceof Enemy && e.isAlive() && !Shadows.isShadow(e) && e.distanceToSqr(player) <= r * r)) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
            e.knockback(0.9D, player.getX() - e.getX(), player.getZ() - e.getZ());
            e.hurtMarked = true;
            hit++;
        }
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2.0D / 40.0D;
            level.sendParticles(ParticleTypes.SCULK_SOUL, player.getX() + Math.cos(a) * 2.5D, player.getY() + 0.6D,
                    player.getZ() + Math.sin(a) * 2.5D, 1, Math.cos(a) * 0.3D, 0.02D, Math.sin(a) * 0.3D, 0.25D);
        }
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2.0D / 32.0D;
            level.sendParticles(DLParticles.ASH.get(), player.getX() + Math.cos(a) * 4.0D, player.getY() + 0.4D, player.getZ() + Math.sin(a) * 4.0D,
                    2, 0.3D, 0.3D, 0.3D, 0.03D);
        }
        sound(level, player.position(), SoundEvents.RAVAGER_ROAR, 0.45F, 0.55F);
        player.displayClientMessage(Component.translatable("message.dusklegion.cried", hit), true);
        return null;
    }

    @Nullable
    private static String surge(ServerPlayer player, ServerLevel level, Profile p) {
        List<Mob> out = shadowsOut(player, level, 48.0D);
        if (out.isEmpty()) {
            return "no_shadow";
        }
        for (Mob s : out) {
            s.heal(s.getMaxHealth() * 0.5F);
            s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1, false, true));
            s.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0, false, true));
            s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0, false, true));
            level.sendParticles(DLParticles.EMBER.get(), s.getX(), s.getY() + s.getBbHeight() * 0.5D, s.getZ(), 30, s.getBbWidth() * 0.5D,
                    s.getBbHeight() * 0.4D, s.getBbWidth() * 0.5D, 0.06D);
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 0.2D, player.getZ(), 24, 0.6D, 0.1D, 0.6D, 0.03D);
        sound(level, player.position(), SoundEvents.EVOKER_CAST_SPELL, 0.45F, 0.6F);
        player.displayClientMessage(Component.translatable("message.dusklegion.surged", out.size()), true);
        return null;
    }

    /** Hands of ash rise in a line, a block and a half at a time, holding and hurting what they reach. */
    @Nullable
    private static String tide(ServerPlayer player, ServerLevel level, Profile p) {
        Vec3 dir = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
        if (dir.lengthSqr() < 1.0E-4D) {
            dir = Vec3.directionFromRotation(0.0F, player.getYRot());
        }
        Vec3 step = dir.normalize().scale(1.5D);
        Vec3 start = player.position();
        float dmg = 6.0F + 0.25F * p.stat(Stat.MIGHT);
        int hold = 60 + 2 * p.stat(Stat.DOMINION);
        java.util.Set<Integer> struck = new java.util.HashSet<>();
        int[] count = {0};
        for (int i = 1; i <= 11; i++) {
            final Vec3 at = start.add(step.scale(i));
            final boolean last = i == 11;
            com.dusklegion.nature.Arts.later(level, i * 2, () -> {
                if (!player.isAlive()) {
                    return;
                }
                BlockPos ground = BlockPos.containing(at.x, at.y, at.z);
                // find the ground near the line's height
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos b = ground.offset(0, dy, 0);
                    if (level.getBlockState(b).isAir() && !level.getBlockState(b.below()).isAir()) {
                        ground = b;
                        break;
                    }
                }
                level.sendParticles(DLParticles.ASH.get(), at.x, ground.getY() + 0.3D, at.z, 14, 0.5D, 0.5D, 0.5D, 0.06D);
                level.sendParticles(ParticleTypes.SOUL, at.x, ground.getY() + 0.4D, at.z, 3, 0.4D, 0.2D, 0.4D, 0.02D);
                level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, ground.getY() + 0.1D, at.z, 2, 0.3D, 0.0D, 0.3D, 0.05D);
                if (level.random.nextInt(3) == 0) {
                    sound(level, at, SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 0.6F);
                }
                AABB box = new AABB(at.x - 1.8D, ground.getY() - 1.0D, at.z - 1.8D, at.x + 1.8D, ground.getY() + 3.0D, at.z + 1.8D);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e instanceof Enemy && e.isAlive() && !Shadows.isShadow(e) && !struck.contains(e.getId()))) {
                    struck.add(e.getId());
                    e.hurt(level.damageSources().indirectMagic(player, player), dmg);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold, 6, false, false));
                    level.sendParticles(DLParticles.EMBER.get(), e.getX(), e.getY() + 0.4D, e.getZ(), 12, 0.3D, 0.2D, 0.3D, 0.05D);
                    count[0]++;
                }
                if (last) {
                    player.displayClientMessage(Component.translatable("message.dusklegion.tide", count[0]), true);
                }
            });
        }
        sound(level, player.position(), SoundEvents.WARDEN_DIG, 0.4F, 1.2F);
        return null;
    }

    /** A dead sun for twelve seconds: a ring of pale fire round you each second, your shadows strengthened, hostiles shown. */
    @Nullable
    private static String eclipse(ServerPlayer player, ServerLevel level, Profile p) {
        double r = 16.0D;
        for (int s = 0; s < 12; s++) {
            final int sec = s;
            com.dusklegion.nature.Arts.later(level, s * 20, () -> {
                if (!player.isAlive() || player.level() != level) {
                    return;
                }
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI * 2.0D / 48.0D + sec * 0.1D;
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(a) * r, player.getY() + 0.2D,
                            player.getZ() + Math.sin(a) * r, 1, 0.05D, 0.15D, 0.05D, 0.01D);
                }
                level.sendParticles(DLParticles.EMBER.get(), player.getX(), player.getY() + 2.6D, player.getZ(), 6, 0.4D, 0.2D, 0.4D, 0.02D);
                for (Mob m : shadowsOut(player, level, 24.0D)) {
                    m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 30, 1, false, false));
                    m.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30, 1, false, false));
                }
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r),
                        e -> e instanceof Enemy && e.isAlive() && !Shadows.isShadow(e) && e.distanceToSqr(player) <= r * r)) {
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
                }
            });
        }
        sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 0.8F, 0.5F);
        sound(level, player.position(), SoundEvents.WITHER_AMBIENT, 0.3F, 0.5F);
        player.displayClientMessage(Component.translatable("message.dusklegion.eclipse"), true);
        return null;
    }

    // ---------------------------------------------------------------------------------------------- helpers

    /** Your shadows that are out, alive and within reach. */
    private static List<Mob> shadowsOut(ServerPlayer player, ServerLevel level, double reach) {
        List<Mob> out = new ArrayList<>();
        Profile p = DuskData.profile(player.server, player.getUUID());
        for (LegionRecord r : p.legion) {
            if (!r.deployed || r.entity == null) {
                continue;
            }
            Entity e = level.getEntity(r.entity);
            if (e instanceof Mob m && m.isAlive() && m.distanceToSqr(player) <= reach * reach) {
                out.add(m);
            }
        }
        return out;
    }

    /** The living thing in your sights (not yours, not a friend). */
    @Nullable
    private static LivingEntity sighted(ServerPlayer player, ServerLevel level, double reach) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(reach));
        BlockHitResult wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) {
            end = wall.getLocation();
        }
        AABB box = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.5D);
        java.util.function.Predicate<Entity> ok = e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator()
                && !Shadows.allied(player, e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, end, box, ok, 0.3F);
        if (hit != null && hit.getEntity() instanceof LivingEntity le) {
            return le;
        }
        // nothing exactly under the crosshair: the creature closest to it within a narrow cone, in plain view
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestDot = 0.965D;
        for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(reach), ok)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > reach || dist < 0.5D) {
                continue;
            }
            double dot = look.dot(to.scale(1.0D / dist));
            if (dot > bestDot && player.hasLineOfSight(e)) {
                bestDot = dot;
                best = (LivingEntity) e;
            }
        }
        return best;
    }

    /** Ash along a path, for everyone but the caster (from inside it, it is just a face full of ash). */
    private static void trail(ServerLevel level, ServerPlayer caster, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = (int) Math.max(4, d.length() * 3);
        for (int i = 0; i <= n; i++) {
            Vec3 c = a.add(d.scale(i / (double) n));
            others(level, caster, DLParticles.ASH.get(), c.x, c.y, c.z, 2, 0.15D, 0.3D, 0.15D, 0.01D);
            if (i % 3 == 0) {
                level.sendParticles(DLParticles.EMBER.get(), c.x, c.y, c.z, 1, 0.1D, 0.2D, 0.1D, 0.01D);
            }
        }
    }

    private static void puff(ServerLevel level, ServerPlayer caster, Vec3 at, boolean arriving) {
        others(level, caster, DLParticles.ASH.get(), at.x, at.y + 1.0D, at.z, arriving ? 30 : 20, 0.35D, 0.8D, 0.35D, 0.02D);
        others(level, caster, ParticleTypes.SQUID_INK, at.x, at.y + 0.9D, at.z, 6, 0.3D, 0.6D, 0.3D, 0.02D);
    }

    /** Particles for every player in the level except one. */
    private static void others(ServerLevel level, ServerPlayer except, net.minecraft.core.particles.ParticleOptions p, double x, double y,
                               double z, int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer sp : level.players()) {
            if (sp != except) {
                level.sendParticles(sp, p, false, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent ev, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, ev, SoundSource.PLAYERS, volume, pitch);
    }

    /** Equip an ability into a slot of the bar (or clear the slot). */
    public static void equip(ServerPlayer player, int slot, @Nullable Ability a) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (slot < 0 || slot >= Ability.SLOTS || (a != null && !a.unlocked(p.level))) {
            return;
        }
        if (a != null) {
            for (int i = 0; i < p.slots.length; i++) {
                if (a.id.equals(p.slots[i])) {
                    p.slots[i] = p.slots[slot]; // swap it with what was in the target slot
                }
            }
        }
        p.slots[slot] = a == null ? null : a.id;
        DuskData.dirty(player.server);
        Ascension.sync(player);
    }

    // ---------------------------------------------------------------------------------------------- lasting effects

    public static boolean veiled(Entity e) {
        Long until = VEILED.get(e.getUUID());
        return until != null && e.getServer() != null && until > e.getServer().overworld().getGameTime();
    }

    private static void unveil(ServerPlayer player) {
        if (VEILED.remove(player.getUUID()) != null) {
            player.removeEffect(MobEffects.INVISIBILITY);
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
    }

    /** The dead cannot pick out a veiled player. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof ServerPlayer sp && veiled(sp) && !Shadows.isShadow(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** The first blow from the veil lands half again as hard, and lifts the veil. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer sp && veiled(sp)) {
            event.setAmount(event.getAmount() * 1.5F);
            unveil(sp);
            sp.serverLevel().sendParticles(DLParticles.EMBER.get(), event.getEntity().getX(), event.getEntity().getY() + 1.0D,
                    event.getEntity().getZ(), 16, 0.3D, 0.4D, 0.3D, 0.05D);
        }
    }

    /** No fall damage just after a Shadow Step. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Long until = SOFT_LANDING.get(sp.getUUID());
            if (until != null && until > now(sp)) {
                event.setDamageMultiplier(0.0F);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VEILED.remove(event.getEntity().getUUID());
        SOFT_LANDING.remove(event.getEntity().getUUID());
    }
}
