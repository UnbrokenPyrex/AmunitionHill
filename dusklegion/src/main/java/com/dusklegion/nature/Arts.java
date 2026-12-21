package com.dusklegion.nature;

import com.dusklegion.registry.DLParticles;
import com.dusklegion.shadow.Legion;
import com.dusklegion.shadow.Mind;
import com.dusklegion.shadow.Shadows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The fighting arts. A shadow uses its art by itself in a fight whenever it is ready and its foe is in reach; support
 * arts (mend, shell, howl) when its side needs them. Every blow goes through the friendly-fire rules (a shadow's damage
 * never lands on its own side), blasts break no blocks, and nothing here makes a sound of its own.
 */
public final class Arts {
    /** Seconds between uses, by art, when the creature gives none. */
    private static final Map<String, Integer> CD = Map.ofEntries(Map.entry("lunge", 5), Map.entry("pounce", 6), Map.entry("charge", 7),
            Map.entry("stomp", 7), Map.entry("toss", 6), Map.entry("ram", 7), Map.entry("venom", 6), Map.entry("wither", 6),
            Map.entry("snare", 7), Map.entry("grasp", 7), Map.entry("volley", 5), Map.entry("spit", 5), Map.entry("ember", 6),
            Map.entry("frost", 6), Map.entry("blast", 7), Map.entry("grenade", 10), Map.entry("blink", 5), Map.entry("howl", 20),
            Map.entry("roar", 9), Map.entry("taunt", 12), Map.entry("ink", 8), Map.entry("sonic", 7), Map.entry("beam", 7),
            Map.entry("fangs", 6), Map.entry("levitate", 5), Map.entry("drain", 7), Map.entry("hex", 6), Map.entry("spores", 8),
            Map.entry("mend", 12), Map.entry("shell", 18), Map.entry("tongue", 6), Map.entry("dive", 6), Map.entry("skulls", 8),
            Map.entry("breath", 14), Map.entry("frenzy", 6), Map.entry("quake", 8), Map.entry("puff", 7), Map.entry("kick", 6),
            Map.entry("peck", 5), Map.entry("scare", 10), Map.entry("gore", 6), Map.entry("trident", 5), Map.entry("mirror", 10),
            Map.entry("swarm", 15), Map.entry("suppress", 8), Map.entry("chain", 7));

    private static int logged;

    private Arts() {
    }

    /** Arts that look after the caller's side rather than strike a foe: usable without a target. */
    public static boolean support(Part art) {
        return art.is("mend") || art.is("shell") || art.is("howl");
    }

    /** Ticks until the art can be used again: rank takes off up to a quarter. */
    public static int cooldown(Mob mob, Part art) {
        double s = art.d("cd", CD.getOrDefault(art.id(), 8));
        return (int) Math.round(s * 20.0D * (1.0D - 0.06D * Shadows.rank(mob)));
    }

    /** Use the art now if it makes sense; true if it was used. */
    public static boolean tryUse(Mob mob, Part art, @Nullable LivingEntity t, @Nullable ServerPlayer owner, Mind.State s) {
        if (!(mob.level() instanceof ServerLevel level) || art.id().isEmpty()) {
            return false;
        }
        if (t != null && (!t.isAlive() || !Shadows.mayAttack(mob, t))) {
            return false;
        }
        boolean used;
        try {
            used = use(level, mob, art, t, owner, s);
        } catch (RuntimeException ex) {
            if (logged++ < 10) {
                com.dusklegion.DuskLegion.LOGGER.warn("Dusk Legion: a shadow's art {} failed: {}", art.id(), ex.toString());
            }
            return false;
        }
        if (used && logged++ < 150) {
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion: a shadow {} used its art {}", mob.getType().getDescriptionId(), art.id());
        }
        return used;
    }

    private static boolean use(ServerLevel level, Mob mob, Part a, @Nullable LivingEntity t, @Nullable ServerPlayer owner, Mind.State s) {
        float p = a.f("p", 1.0F);
        float base = base(mob) * p;
        double d = t == null ? 999.0D : mob.distanceTo(t);
        double reach = t == null ? 0.0D : mob.getBbWidth() * 0.5D + t.getBbWidth() * 0.5D + 1.6D;
        switch (a.id()) {
            // ------------------------------------------------------------------------------------------- moves
            case "lunge", "pounce" -> {
                if (t == null || d < 2.0D || d > 10.0D || !mob.onGround()) {
                    return false;
                }
                Vec3 dir = flat(t.position().subtract(mob.position()));
                double sp = Mth.clamp(d * 0.13D, 0.6D, 1.3D);
                mob.setDeltaMovement(dir.x * sp, 0.45D, dir.z * sp);
                mob.hasImpulse = true;
                s.dash(a.id(), t, 16, dir, base * 1.6F);
                trail(level, mob.position().add(0, 0.3, 0), mob.position().add(dir.scale(1.5)).add(0, 0.6, 0), DLParticles.ASH.get(), 4);
                return true;
            }
            case "charge", "ram" -> {
                if (t == null || d > (a.is("ram") ? 8.0D : 14.0D)) {
                    return false;
                }
                Vec3 dir = flat(t.position().subtract(mob.position()));
                s.dash(a.id(), t, a.is("ram") ? 9 : 11, dir, base * (a.is("ram") ? 1.3F : 1.5F));
                return true;
            }
            case "dive" -> {
                if (t == null || d > 18.0D) {
                    return false;
                }
                mob.setDeltaMovement(mob.getDeltaMovement().x * 0.3D, 0.9D, mob.getDeltaMovement().z * 0.3D);
                mob.hasImpulse = true;
                s.dash("dive", t, 12, Vec3.ZERO, base * 2.0F);
                return true;
            }
            case "kick" -> {
                if (t == null || d > reach + 0.6D) {
                    return false;
                }
                strike(mob, t, base * 1.3F);
                push(t, mob.position(), 1.8D, 0.45D);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 1, 0, 0, 0, 0);
                return true;
            }
            case "blink" -> {
                if (t == null || d > 20.0D) {
                    return false;
                }
                Vec3 behind = t.position().subtract(flat(t.getLookAngle()).scale(1.4D + t.getBbWidth() * 0.5D));
                if (!Legion.fits(mob, behind)) {
                    behind = t.position().add(flat(mob.position().subtract(t.position())).scale(1.2D + t.getBbWidth() * 0.5D));
                    if (!Legion.fits(mob, behind)) {
                        return false;
                    }
                }
                trail(level, mob.position().add(0, mob.getBbHeight() * 0.5, 0), behind.add(0, mob.getBbHeight() * 0.5, 0), DLParticles.ASH.get(), 3);
                Legion.puff(mob, false);
                face(mob, behind, t);
                mob.getNavigation().stop();
                Legion.puff(mob, true);
                strike(mob, t, base * 1.2F);
                later(level, 11, () -> {
                    if (mob.isAlive() && t.isAlive() && mob.distanceTo(t) < 5.0D) {
                        strike(mob, t, base * 1.0F);
                    }
                });
                return true;
            }
            case "tongue" -> {
                if (t == null || d > 8.0D || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                trail(level, mob.getEyePosition(), t.position().add(0, t.getBbHeight() * 0.5, 0), new DustParticleOptions(new Vector3f(0.75F, 0.25F, 0.35F), 1.0F), 4);
                boolean small = t.getBbWidth() <= 0.8F && t.getMaxHealth() <= 12.0F && !com.dusklegion.progress.Ascension.isBoss(t);
                if (small) {
                    magic(mob, t, 1000.0F);
                    level.sendParticles(DLParticles.ASH.get(), mob.getX(), mob.getEyeY(), mob.getZ(), 12, 0.2, 0.2, 0.2, 0.02);
                } else {
                    Vec3 pull = mob.position().subtract(t.position());
                    pull = flat(pull).scale(Math.min(1.4D, d * 0.2D));
                    t.setDeltaMovement(t.getDeltaMovement().add(pull.x, 0.25D, pull.z));
                    t.hurtMarked = true;
                    strike(mob, t, base * 0.8F);
                }
                return true;
            }
            // ------------------------------------------------------------------------------------------ melee
            case "toss" -> {
                if (t == null || d > reach + 0.4D) {
                    return false;
                }
                strike(mob, t, base * 1.2F);
                Vec3 away = flat(t.position().subtract(mob.position()));
                t.setDeltaMovement(away.x * 0.35D, 1.1D + 0.1D * p, away.z * 0.35D);
                t.hurtMarked = true;
                burst(level, t.position(), DLParticles.ASH.get(), 14, 0.4);
                return true;
            }
            case "venom", "peck" -> {
                if (t == null || d > reach + 0.4D) {
                    return false;
                }
                strike(mob, t, base * (a.is("peck") ? 0.8F : 1.0F));
                if (a.is("venom")) {
                    effect(t, MobEffects.POISON, 120, a.i("amp", 0));
                    burst(level, t.position().add(0, t.getBbHeight() * 0.6, 0), new DustParticleOptions(new Vector3f(0.4F, 0.75F, 0.2F), 1.0F), 10, 0.3);
                } else {
                    effect(t, MobEffects.BLINDNESS, 50, 0);
                    burst(level, t.getEyePosition(), ParticleTypes.CRIT, 8, 0.2);
                }
                return true;
            }
            case "wither" -> {
                if (t == null || d > reach + 0.6D) {
                    return false;
                }
                double r = a.d("r", 2.5D);
                Vec3 front = mob.position().add(flat(t.position().subtract(mob.position())).scale(1.2D));
                for (LivingEntity e : foes(mob, front, r, t)) {
                    strike(mob, e, base * 1.2F);
                    effect(e, MobEffects.WITHER, 100, 1);
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, mob.getY() + mob.getBbHeight() * 0.6, front.z, 3, 0.6, 0.1, 0.6, 0);
                burst(level, front.add(0, 1, 0), ParticleTypes.SMOKE, 16, 0.6);
                return true;
            }
            case "frenzy" -> {
                if (t == null || d > reach + 0.4D) {
                    return false;
                }
                for (int i = 0; i < 4; i++) {
                    later(level, i * 11, () -> {
                        if (mob.isAlive() && t.isAlive() && mob.distanceTo(t) < reach + 1.5D) {
                            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                            strike(mob, t, base * 0.8F);
                            level.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 1, 0.2, 0.2, 0.2, 0);
                        }
                    });
                }
                return true;
            }
            case "gore" -> {
                if (t == null || d > reach + 0.4D) {
                    return false;
                }
                strike(mob, t, base * 1.1F);
                for (int i = 1; i <= 4; i++) {
                    later(level, i * 20, () -> {
                        if (t.isAlive() && mob.isAlive()) {
                            magic(mob, t, Math.max(1.0F, base * 0.3F));
                            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
                        }
                    });
                }
                return true;
            }
            case "drain" -> {
                boolean ranged = Shadows.ranged(mob);
                if (t == null || d > (ranged ? 24.0D : reach + 0.4D) || ranged && !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                float dmg = base * 1.2F;
                if (magic(mob, t, dmg)) {
                    mob.heal(dmg * 0.5F);
                    if (owner != null && owner.distanceTo(mob) < 32.0D) {
                        owner.heal(Math.min(6.0F, dmg * 0.4F));
                        trail(level, t.position().add(0, t.getBbHeight() * 0.5, 0), owner.position().add(0, 1, 0), DLParticles.EMBER.get(), 3);
                    }
                }
                return true;
            }
            // ------------------------------------------------------------------------------------------- area
            case "stomp" -> {
                double r = a.d("r", 3.5D);
                List<LivingEntity> hit = foes(mob, mob.position(), r, t);
                if (hit.isEmpty()) {
                    return false;
                }
                for (LivingEntity e : hit) {
                    float fall = (float) Mth.clamp(1.0D - mob.distanceTo(e) / (r + 1.0D) * 0.5D, 0.5D, 1.0D);
                    strike(mob, e, base * 1.5F * fall);
                    push(e, mob.position(), 0.5D, 0.6D);
                    if ("fire".equals(a.s("fx", ""))) {
                        e.setSecondsOnFire(4);
                    }
                }
                ring(level, mob.position(), r, ground(level, mob.blockPosition()), 28);
                if ("fire".equals(a.s("fx", ""))) {
                    ring(level, mob.position(), r * 0.7, ParticleTypes.FLAME, 20);
                }
                return true;
            }
            case "roar", "scare" -> {
                double r = a.d("r", a.is("roar") ? 6.0D : 8.0D);
                List<LivingEntity> hit = foes(mob, mob.position(), r, t);
                if (hit.isEmpty()) {
                    return false;
                }
                for (LivingEntity e : hit) {
                    push(e, mob.position(), a.is("roar") ? 1.6D : 1.1D, 0.35D);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, a.is("roar") ? 3 : 1);
                    if (a.is("roar")) {
                        effect(e, MobEffects.WEAKNESS, 60, 0);
                        strike(mob, e, base * 0.5F);
                    } else if (e instanceof net.minecraft.world.entity.PathfinderMob pm) {
                        Vec3 away = e.position().add(flat(e.position().subtract(mob.position())).scale(8.0D));
                        pm.getNavigation().moveTo(away.x, away.y, away.z, 1.4D);
                    }
                }
                ring(level, mob.position().add(0, 0.6, 0), r * 0.6, ParticleTypes.POOF, 24);
                burst(level, mob.getEyePosition(), DLParticles.ASH.get(), 20, 0.5);
                return true;
            }
            case "ink", "spores", "puff" -> {
                double r = a.d("r", a.is("puff") ? 3.0D : 5.0D);
                List<LivingEntity> hit = foes(mob, mob.position(), r, t);
                if (hit.isEmpty()) {
                    return false;
                }
                boolean glow = "glowing".equals(a.s("fx", ""));
                for (LivingEntity e : hit) {
                    if (a.is("ink")) {
                        effect(e, MobEffects.BLINDNESS, 80, 0);
                        effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
                        if (glow) {
                            effect(e, MobEffects.GLOWING, 160, 0);
                        }
                    } else if (a.is("spores")) {
                        effect(e, MobEffects.WEAKNESS, 120, 1);
                        effect(e, MobEffects.MOVEMENT_SLOWDOWN, 80, 0);
                        effect(e, MobEffects.CONFUSION, 100, 0);
                    } else {
                        effect(e, MobEffects.POISON, 120, 1);
                        magic(mob, e, base * 0.5F);
                    }
                }
                ParticleOptions part = a.is("ink") ? (glow ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.SQUID_INK)
                        : a.is("spores") ? ParticleTypes.CRIMSON_SPORE : new DustParticleOptions(new Vector3f(0.55F, 0.8F, 0.3F), 1.2F);
                level.sendParticles(part, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 60, r * 0.4, 0.6, r * 0.4, 0.05);
                return true;
            }
            case "quake" -> {
                if (t == null || d > 12.0D) {
                    return false;
                }
                Vec3 dir = flat(t.position().subtract(mob.position()));
                Vec3 from = mob.position();
                Vec3 to = from.add(dir.scale(10.0D));
                for (LivingEntity e : foes(mob, from.add(dir.scale(5.0D)), 6.5D, t)) {
                    if (distToSegment(e.position(), from, to) < 1.6D + e.getBbWidth() * 0.5D) {
                        strike(mob, e, base * 1.4F);
                        e.setDeltaMovement(e.getDeltaMovement().add(0, 0.8D, 0));
                        e.hurtMarked = true;
                    }
                }
                for (int i = 1; i <= 10; i++) {
                    Vec3 c = from.add(dir.scale(i));
                    BlockPos bp = BlockPos.containing(c.x, c.y - 0.5, c.z);
                    later(level, i, () -> level.sendParticles(ground(level, bp.above()), c.x, c.y + 0.2, c.z, 10, 0.4, 0.3, 0.4, 0.15));
                }
                return true;
            }
            // ----------------------------------------------------------------------------------------- ranged
            case "volley", "spit", "ember", "skulls" -> {
                if (t == null || d > 26.0D || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                int n = a.i("n", 3);
                List<LivingEntity> targets = new ArrayList<>(foes(mob, t.position(), 5.0D, t));
                targets.remove(t);
                targets.add(0, t);
                for (int i = 0; i < n; i++) {
                    LivingEntity e = targets.get(i % targets.size());
                    int delay = i * 3;
                    later(level, delay, () -> {
                        if (!mob.isAlive() || !e.isAlive()) {
                            return;
                        }
                        Vec3 from = mob.getEyePosition();
                        Vec3 to = e.position().add(0, e.getBbHeight() * 0.6, 0);
                        switch (a.id()) {
                            case "volley" -> {
                                trail(level, from, to, ParticleTypes.CRIT, 2);
                                strike(mob, e, Math.max(base, 4.0F) * 0.8F);
                                if ("slowness".equals(a.s("fx", ""))) {
                                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 80, 1);
                                }
                            }
                            case "spit" -> {
                                trail(level, from, to, ParticleTypes.SPIT, 2);
                                strike(mob, e, Math.max(base, 3.0F) * 0.8F);
                                effect(e, MobEffects.WEAKNESS, 60, 0);
                            }
                            case "ember" -> {
                                trail(level, from, to, ParticleTypes.FLAME, 3);
                                strike(mob, e, Math.max(base, 3.0F) * 0.7F);
                                e.setSecondsOnFire(4);
                            }
                            default -> {
                                trail(level, from, to, ParticleTypes.SOUL_FIRE_FLAME, 3);
                                strike(mob, e, Math.max(base, 6.0F) * 0.8F);
                                effect(e, MobEffects.WITHER, 80, 1);
                                level.explode(mob, to.x, to.y, to.z, 0.8F, Level.ExplosionInteraction.NONE);
                            }
                        }
                    });
                }
                return true;
            }
            case "trident", "frost", "levitate", "snare" -> {
                if (t == null || d > (a.is("snare") ? 12.0D : 20.0D) || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                Vec3 from = mob.getEyePosition();
                Vec3 to = t.position().add(0, t.getBbHeight() * 0.6, 0);
                switch (a.id()) {
                    case "trident" -> {
                        trail(level, from, to, ParticleTypes.BUBBLE, 3);
                        trail(level, from, to, ParticleTypes.CRIT, 2);
                        strike(mob, t, Math.max(base, 6.0F) * 1.4F);
                        if (level.isRainingAt(t.blockPosition()) || t.isInWater()) {
                            magic(mob, t, base * 0.6F);
                            burst(level, to, ParticleTypes.ELECTRIC_SPARK, 20, 0.5);
                        }
                    }
                    case "frost" -> {
                        trail(level, from, to, ParticleTypes.SNOWFLAKE, 3);
                        double r = a.d("r", 0.0D);
                        for (LivingEntity e : r > 0 ? foes(mob, t.position(), r, t) : List.of(t)) {
                            strike(mob, e, Math.max(base, 4.0F));
                            e.setTicksFrozen(Math.max(e.getTicksFrozen(), 240));
                            effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
                        }
                        burst(level, to, ParticleTypes.SNOWFLAKE, 24, 0.6);
                    }
                    case "levitate" -> {
                        trail(level, from, to, ParticleTypes.END_ROD, 2);
                        magic(mob, t, base * 0.5F);
                        effect(t, MobEffects.LEVITATION, 40, 1);
                    }
                    default -> {
                        trail(level, from, to, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), 3);
                        strike(mob, t, base * 0.6F);
                        effect(t, MobEffects.MOVEMENT_SLOWDOWN, 70, 5);
                        effect(t, MobEffects.WEAKNESS, 70, 0);
                        burst(level, to, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), 20, 0.5);
                    }
                }
                return true;
            }
            case "grasp" -> {
                if (t == null || d > 14.0D) {
                    return false;
                }
                effect(t, MobEffects.MOVEMENT_SLOWDOWN, 55, 6);
                if ("hunger".equals(a.s("fx", ""))) {
                    effect(t, MobEffects.HUNGER, 120, 1);
                }
                level.sendParticles(ground(level, t.blockPosition()), t.getX(), t.getY() + 0.1, t.getZ(), 30, 0.5, 0.1, 0.5, 0.15);
                for (int i = 0; i < 3; i++) {
                    later(level, 8 + i * 15, () -> {
                        if (t.isAlive() && mob.isAlive()) {
                            magic(mob, t, Math.max(1.5F, base * 0.5F));
                            level.sendParticles(DLParticles.ASH.get(), t.getX(), t.getY() + 0.4, t.getZ(), 16, 0.35, 0.4, 0.35, 0.03);
                        }
                    });
                }
                return true;
            }
            case "hex" -> {
                if (t == null || d > 14.0D || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                arc(level, mob.getEyePosition(), t.position(), ParticleTypes.WITCH);
                later(level, 8, () -> {
                    if (!mob.isAlive()) {
                        return;
                    }
                    for (LivingEntity e : foes(mob, t.position(), 3.0D, t)) {
                        effect(e, MobEffects.POISON, 100, 0);
                        effect(e, MobEffects.WEAKNESS, 120, 0);
                        effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 0);
                        magic(mob, e, base * 0.6F);
                    }
                    level.sendParticles(ParticleTypes.WITCH, t.getX(), t.getY() + 0.5, t.getZ(), 40, 1.2, 0.4, 1.2, 0.1);
                });
                return true;
            }
            case "blast", "grenade" -> {
                if (t == null || d > 24.0D || d < 3.0D && a.is("grenade") || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                float power = Mth.clamp(1.4F * p, 1.0F, 4.0F);
                if (a.is("grenade")) {
                    Vec3 at = t.position();
                    arc(level, mob.getEyePosition(), at, ParticleTypes.SMOKE);
                    later(level, 14, () -> {
                        if (mob.isAlive()) {
                            level.explode(mob, at.x, at.y + 0.3, at.z, power, Level.ExplosionInteraction.NONE);
                        }
                    });
                } else {
                    trail(level, mob.getEyePosition(), t.position().add(0, t.getBbHeight() * 0.5, 0), DLParticles.EMBER.get(), 2);
                    level.explode(mob, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), power, Level.ExplosionInteraction.NONE);
                }
                return true;
            }
            case "sonic", "beam" -> {
                if (t == null || d > (a.is("sonic") ? 20.0D : 16.0D)) {
                    return false;
                }
                if (a.is("beam") && !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                if (a.is("sonic")) {
                    Vec3 from = mob.getEyePosition();
                    Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
                    trail(level, from, to, ParticleTypes.SONIC_BOOM, 1);
                    t.hurt(mob.damageSources().sonicBoom(mob), Math.min(base * 1.0F, 26.0F));
                    push(t, mob.position(), 1.6D, 0.4D);
                } else {
                    for (int i = 0; i < 5; i++) {
                        later(level, i * 4, () -> {
                            if (mob.isAlive() && t.isAlive()) {
                                trail(level, mob.getEyePosition(), t.position().add(0, t.getBbHeight() * 0.5, 0),
                                        new DustParticleOptions(new Vector3f(0.6F, 0.4F, 1.0F), 0.8F), 2);
                            }
                        });
                    }
                    later(level, 20, () -> {
                        if (mob.isAlive() && t.isAlive() && mob.distanceTo(t) < 20.0D) {
                            trail(level, mob.getEyePosition(), t.position().add(0, t.getBbHeight() * 0.5, 0), DLParticles.EMBER.get(), 3);
                            magic(mob, t, Math.min(base * 1.0F, 24.0F));
                            if ("mining_fatigue".equals(a.s("fx", ""))) {
                                effect(t, MobEffects.DIG_SLOWDOWN, 200, 2);
                                effect(t, MobEffects.WEAKNESS, 200, 1);
                            }
                        }
                    });
                }
                return true;
            }
            case "fangs" -> {
                if (t == null || d > 16.0D) {
                    return false;
                }
                Vec3 dir = flat(t.position().subtract(mob.position()));
                float yaw = (float) Math.toDegrees(Math.atan2(dir.z, dir.x));
                int n = (int) Math.min(12, Math.ceil(d / 1.25D) + 2);
                for (int i = 1; i <= n; i++) {
                    Vec3 c = mob.position().add(dir.scale(1.25D * i));
                    double y = groundY(level, c, t.getY());
                    level.addFreshEntity(new EvokerFangs(level, c.x, y, c.z, yaw, i, mob));
                }
                return true;
            }
            case "breath" -> {
                if (t == null || d > 24.0D) {
                    return false;
                }
                Vec3 c = t.position();
                trail(level, mob.getEyePosition(), c.add(0, 0.5, 0), ParticleTypes.DRAGON_BREATH, 2);
                for (int i = 0; i < 7; i++) {
                    later(level, i * 10, () -> {
                        if (!mob.isAlive()) {
                            return;
                        }
                        level.sendParticles(ParticleTypes.DRAGON_BREATH, c.x, c.y + 0.4, c.z, 40, 1.6, 0.3, 1.6, 0.01);
                        for (LivingEntity e : foes(mob, c, 3.2D, null)) {
                            magic(mob, e, Math.max(1.5F, base * 0.4F));
                        }
                    });
                }
                return true;
            }
            case "suppress" -> {
                if (t == null || d > 26.0D || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                for (int i = 0; i < 6; i++) {
                    later(level, i * 2, () -> {
                        if (mob.isAlive()) {
                            Vec3 spot = t.position().add((mob.getRandom().nextDouble() - 0.5D) * 6.0D, 0.6, (mob.getRandom().nextDouble() - 0.5D) * 6.0D);
                            trail(level, mob.getEyePosition(), spot, ParticleTypes.CRIT, 2);
                            level.sendParticles(ParticleTypes.SMOKE, spot.x, spot.y - 0.5, spot.z, 4, 0.1, 0.1, 0.1, 0.02);
                        }
                    });
                }
                for (LivingEntity e : foes(mob, t.position(), 4.0D, t)) {
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 1);
                    effect(e, MobEffects.WEAKNESS, 100, 0);
                    strike(mob, e, Math.max(2.0F, base * 0.5F));
                }
                return true;
            }
            case "chain" -> {
                if (t == null || d > 16.0D || !mob.getSensing().hasLineOfSight(t)) {
                    return false;
                }
                int n = a.i("n", 3);
                Set<LivingEntity> done = new HashSet<>();
                Vec3 from = mob.getEyePosition();
                LivingEntity cur = t;
                for (int i = 0; i < n && cur != null; i++) {
                    done.add(cur);
                    Vec3 to = cur.position().add(0, cur.getBbHeight() * 0.5, 0);
                    trail(level, from, to, ParticleTypes.ELECTRIC_SPARK, 4);
                    magic(mob, cur, Math.max(3.0F, base * 1.1F));
                    from = to;
                    LivingEntity next = null;
                    double best = 36.0D;
                    for (LivingEntity e : foes(mob, cur.position(), 6.0D, null)) {
                        if (!done.contains(e) && e.distanceToSqr(cur) < best) {
                            best = e.distanceToSqr(cur);
                            next = e;
                        }
                    }
                    cur = next;
                }
                return true;
            }
            case "mirror" -> {
                List<LivingEntity> hit = foes(mob, mob.position(), 8.0D, t);
                if (hit.isEmpty()) {
                    return false;
                }
                for (LivingEntity e : hit) {
                    effect(e, MobEffects.BLINDNESS, 80, 0);
                    if (e instanceof Mob m && m.getTarget() == mob) {
                        Shadows.setTarget(m, null);
                    }
                }
                mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 70, 0, false, false));
                for (int i = 0; i < 4; i++) {
                    double ang = i * Math.PI / 2.0D;
                    level.sendParticles(ParticleTypes.POOF, mob.getX() + Math.cos(ang) * 1.5, mob.getY() + 1, mob.getZ() + Math.sin(ang) * 1.5, 12, 0.2, 0.5, 0.2, 0.02);
                }
                return true;
            }
            case "swarm" -> {
                if (t == null || d > 16.0D) {
                    return false;
                }
                int n = a.i("n", 3);
                String type = a.s("mob", "minecraft:silverfish");
                int made = 0;
                for (int i = 0; i < n; i++) {
                    double ang = mob.getRandom().nextDouble() * Math.PI * 2.0D;
                    Vec3 at = t.position().add(Math.cos(ang) * 1.8D, 0.2D, Math.sin(ang) * 1.8D);
                    if (Legion.spawnTransient(level, mob, type, at, 200, t) != null) {
                        made++;
                    }
                }
                return made > 0;
            }
            // --------------------------------------------------------------------------------------- support
            case "howl" -> {
                if (t == null && (owner == null || !inFight(owner))) {
                    return false;
                }
                int amp = a.i("amp", 0);
                for (LivingEntity ally : allies(mob, owner, 16.0D)) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, amp, false, false, true));
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0, false, false, true));
                    level.sendParticles(DLParticles.EMBER.get(), ally.getX(), ally.getY() + ally.getBbHeight() * 0.6, ally.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
                }
                burst(level, mob.getEyePosition(), DLParticles.EMBER.get(), 24, 0.4);
                return true;
            }
            case "mend" -> {
                List<LivingEntity> hurt = new ArrayList<>();
                for (LivingEntity ally : allies(mob, owner, 10.0D)) {
                    if (ally.getHealth() < ally.getMaxHealth() * 0.85F) {
                        hurt.add(ally);
                    }
                }
                if (hurt.isEmpty()) {
                    return false;
                }
                for (LivingEntity ally : hurt) {
                    ally.heal(4.0F + ally.getMaxHealth() * 0.1F);
                    level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getBbHeight() + 0.2, ally.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
                }
                return true;
            }
            case "shell" -> {
                if (owner == null || owner.distanceTo(mob) > 24.0D) {
                    return false;
                }
                boolean danger = owner.getHealth() < owner.getMaxHealth() * 0.6F
                        || owner.tickCount - owner.getLastHurtByMobTimestamp() < 30 && owner.getLastHurtByMob() != null;
                if (!danger) {
                    return false;
                }
                owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1, false, false, true));
                owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1, false, false, true));
                ring(level, owner.position().add(0, 1, 0), 1.0D, ParticleTypes.ENCHANTED_HIT, 20);
                return true;
            }
            case "taunt" -> {
                List<LivingEntity> near = foes(mob, mob.position(), 12.0D, t);
                boolean worth = near.size() >= 2 || t instanceof Mob tm && owner != null && tm.getTarget() == owner;
                if (!worth) {
                    return false;
                }
                for (LivingEntity e : near) {
                    if (e instanceof Mob m) {
                        Shadows.setTarget(m, mob);
                    }
                }
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 1, false, false));
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 6, 0.4, 0.2, 0.4, 0.0);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    // ------------------------------------------------------------------------------------------ dashes (Mind ticks)

    /** One tick of a dash begun by an art: lunges land, charges trample, dives fall. */
    public static void dashTick(Mob mob, Mind.State s) {
        if (!(mob.level() instanceof ServerLevel level)) {
            s.dash = 0;
            return;
        }
        LivingEntity t = s.dashTarget;
        int age = s.dashLength - s.dash;
        s.dash--;
        switch (s.dashKind) {
            case "lunge", "pounce" -> {
                if (t != null && t.isAlive() && mob.distanceTo(t) < mob.getBbWidth() * 0.5D + t.getBbWidth() * 0.5D + 1.2D) {
                    strike(mob, t, s.dashDamage);
                    push(t, mob.position(), 0.6D, 0.2D);
                    if (s.dashKind.equals("pounce")) {
                        effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 6);
                        effect(t, MobEffects.WEAKNESS, 40, 0);
                    }
                    level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
                    s.dash = 0;
                }
            }
            case "charge", "ram" -> {
                double sp = s.dashKind.equals("ram") ? 0.85D : 0.75D;
                mob.setDeltaMovement(s.dashDir.x * sp, mob.getDeltaMovement().y, s.dashDir.z * sp);
                mob.hasImpulse = true;
                mob.getNavigation().stop();
                if (age % 2 == 0) {
                    level.sendParticles(ground(level, mob.blockPosition()), mob.getX(), mob.getY() + 0.1, mob.getZ(), 6, mob.getBbWidth() * 0.4, 0.1,
                            mob.getBbWidth() * 0.4, 0.1);
                }
                for (LivingEntity e : foes(mob, mob.position(), mob.getBbWidth() * 0.5D + 1.3D, t)) {
                    if (s.dashHit.add(e.getId())) {
                        strike(mob, e, s.dashDamage);
                        if (s.dashKind.equals("ram")) {
                            push(e, mob.position(), 2.2D, 0.5D);
                            if (e == t) {
                                s.dash = 0;
                            }
                        } else {
                            push(e, mob.position(), 0.9D, 0.35D);
                        }
                    }
                }
            }
            case "dive" -> {
                if (age == 8 && t != null && t.isAlive() && mob.distanceTo(t) < 24.0D) {
                    Vec3 top = t.position().add(0, t.getBbHeight() + 0.2D, 0);
                    trail(level, mob.position(), top, DLParticles.ASH.get(), 2);
                    if (Legion.fits(mob, top)) {
                        mob.moveTo(top.x, top.y, top.z, mob.getYRot(), mob.getXRot());
                    } else {
                        mob.moveTo(t.getX(), t.getY(), t.getZ(), mob.getYRot(), mob.getXRot());
                    }
                    for (LivingEntity e : foes(mob, t.position(), 2.5D, t)) {
                        strike(mob, e, e == t ? s.dashDamage : s.dashDamage * 0.5F);
                        push(e, t.position(), 0.5D, 0.4D);
                    }
                    burst(level, t.position().add(0, 0.5, 0), DLParticles.EMBER.get(), 24, 0.6);
                    s.dash = 0;
                }
            }
            default -> s.dash = 0;
        }
        if (s.dash <= 0) {
            s.dashTarget = null;
            s.dashHit.clear();
        }
    }

    // ------------------------------------------------------------------------------------------------- helpers

    /** The weight of a shadow's own blow: its attack damage, or one drawn from its size for creatures that never fought. */
    public static float base(Mob mob) {
        AttributeInstance a = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        double v = a != null ? a.getValue() : 0.0D;
        if (v < 2.0D) {
            v = 2.0D + mob.getMaxHealth() * 0.1D;
        }
        return (float) Mth.clamp(v, 3.0D, 20.0D);
    }

    /** Foes of this shadow around a point: hostiles, its target, and anything going for its side. Never another shadow. */
    public static List<LivingEntity> foes(Mob mob, Vec3 c, double r, @Nullable LivingEntity also) {
        List<LivingEntity> out = new ArrayList<>();
        AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (e == mob || !e.isAlive() || e.distanceToSqr(c) > r * r || !Shadows.mayAttack(mob, e)) {
                continue;
            }
            if (Shadows.isShadow(e) && e != also) {
                continue;
            }
            boolean hostile = e == also || e instanceof Enemy
                    || e instanceof Mob m && m.getTarget() != null && (Shadows.allied(m.getTarget(), mob) || m.getTarget().getUUID().equals(Shadows.owner(mob)));
            if (hostile) {
                out.add(e);
            }
        }
        return out;
    }

    /** The caller and its shadows within reach of this one. */
    public static List<LivingEntity> allies(Mob mob, @Nullable ServerPlayer owner, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(r))) {
            if (e.isAlive() && (e == owner || Shadows.isShadow(e) && Shadows.allied(e, mob))) {
                out.add(e);
            }
        }
        return out;
    }

    public static boolean inFight(ServerPlayer owner) {
        return owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && owner.getLastHurtByMob() != null
                || owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && owner.getLastHurtMob() != null;
    }

    public static boolean strike(Mob mob, LivingEntity t, float amount) {
        return t.hurt(mob.damageSources().mobAttack(mob), Math.min(amount, 30.0F));
    }

    public static boolean magic(Mob mob, LivingEntity t, float amount) {
        return t.hurt(mob.damageSources().indirectMagic(mob, mob), Math.min(amount, 1000.0F));
    }

    public static void effect(LivingEntity t, MobEffect e, int ticks, int amp) {
        t.addEffect(new MobEffectInstance(e, ticks, amp));
    }

    public static void push(LivingEntity t, Vec3 from, double h, double up) {
        Vec3 d = flat(t.position().subtract(from));
        double resist = 1.0D - Mth.clamp(t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D) * 0.7D;
        t.setDeltaMovement(t.getDeltaMovement().add(d.x * h * resist, up * resist, d.z * h * resist));
        t.hurtMarked = true;
    }

    public static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0.0D, v.z);
        return f.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : f.normalize();
    }

    private static void face(Mob mob, Vec3 at, LivingEntity t) {
        float yaw = (float) (Math.toDegrees(Math.atan2(t.getZ() - at.z, t.getX() - at.x)) - 90.0D);
        mob.moveTo(at.x, at.y, at.z, yaw, mob.getXRot());
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / Math.max(1.0E-6D, ab.lengthSqr()), 0.0D, 1.0D);
        Vec3 c = a.add(ab.scale(t));
        return Math.sqrt((p.x - c.x) * (p.x - c.x) + (p.z - c.z) * (p.z - c.z));
    }

    private static double groundY(ServerLevel level, Vec3 c, double near) {
        BlockPos.MutableBlockPos m = BlockPos.containing(c.x, near + 2, c.z).mutable();
        for (int i = 0; i < 6; i++) {
            BlockPos below = m.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                return m.getY();
            }
            m.move(0, -1, 0);
        }
        return near;
    }

    private static BlockParticleOption ground(ServerLevel level, BlockPos at) {
        BlockState st = level.getBlockState(at.below());
        if (st.isAir()) {
            st = Blocks.DIRT.defaultBlockState();
        }
        return new BlockParticleOption(ParticleTypes.BLOCK, st);
    }

    public static void trail(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions p, int perBlock) {
        double len = a.distanceTo(b);
        int n = (int) Math.min(80, Math.max(2, len * perBlock));
        for (int i = 0; i <= n; i++) {
            Vec3 c = a.lerp(b, i / (double) n);
            level.sendParticles(p, c.x, c.y, c.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    private static void arc(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions p) {
        double len = a.distanceTo(b);
        int n = (int) Math.min(40, Math.max(6, len * 2));
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            Vec3 c = a.lerp(b, f).add(0, Math.sin(f * Math.PI) * Math.min(4.0D, len * 0.25D), 0);
            int delay = (int) (f * 10);
            later(level, delay, () -> level.sendParticles(p, c.x, c.y, c.z, 1, 0.02, 0.02, 0.02, 0.0));
        }
    }

    public static void burst(ServerLevel level, Vec3 c, ParticleOptions p, int n, double spread) {
        level.sendParticles(p, c.x, c.y, c.z, n, spread, spread, spread, 0.05);
    }

    private static void ring(ServerLevel level, Vec3 c, double r, ParticleOptions p, int n) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0D / n;
            level.sendParticles(p, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.02);
        }
    }

    // ------------------------------------------------------------------------------------------------ later

    private record Task(ServerLevel level, long at, Runnable run) {
    }

    private static final List<Task> TASKS = new ArrayList<>();

    /** Run something a few ticks from now (the second blow of a blink, a beam's charge, a lingering cloud). */
    public static void later(ServerLevel level, int ticks, Runnable r) {
        if (ticks <= 0) {
            r.run();
            return;
        }
        TASKS.add(new Task(level, level.getGameTime() + ticks, r));
    }

    /** Called every server tick. */
    public static void runDue() {
        if (TASKS.isEmpty()) {
            return;
        }
        List<Task> due = new ArrayList<>();
        Iterator<Task> it = TASKS.iterator();
        while (it.hasNext()) {
            Task t = it.next();
            if (t.level.getGameTime() >= t.at) {
                due.add(t);
                it.remove();
            }
        }
        for (Task t : due) {
            try {
                t.run.run();
            } catch (RuntimeException ex) {
                if (logged++ < 10) {
                    com.dusklegion.DuskLegion.LOGGER.warn("Dusk Legion: a delayed art step failed: {}", ex.toString());
                }
            }
        }
    }

    public static void clear() {
        TASKS.clear();
    }
}
