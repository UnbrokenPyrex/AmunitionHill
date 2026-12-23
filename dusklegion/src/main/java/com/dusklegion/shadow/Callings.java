package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.nature.Arts;
import com.dusklegion.registry.DLParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What each calling does in a fight (see {@link Calling}), and how it changes blows given and taken. Ticked from a
 * shadow's {@link Mind}; the numbers are a fifth better for a shadow in its own calling.
 */
public final class Callings {
    /** Foes marked by a Deadeye (the legion's blows on them land a quarter harder) and hexed by an Arcanist (+15%). */
    private static final Map<UUID, Long> MARKED = new HashMap<>();
    private static final Map<UUID, Long> DEATH_MARKED = new HashMap<>();
    private static final Map<UUID, Long> HEXED = new HashMap<>();
    /** Allies under a Herald's banner (+15% given, -10% taken) and inside an Aegis (half taken). */
    private static final Map<UUID, Long> BANNER = new HashMap<>();
    private static final Map<UUID, Long> AEGIS = new HashMap<>();
    private static boolean cleaving;
    private static int logged;

    private Callings() {
    }

    // -------------------------------------------------------------------------------------------- which calling

    public static Calling of(Mob mob) {
        CompoundTag t = mob.getPersistentData().getCompound(Shadows.KEY);
        if (t.contains("Calling")) {
            return Calling.byIndex(t.getInt("Calling"));
        }
        Calling c = Calling.natural(mob);
        set(mob, c);
        return c;
    }

    public static void set(Mob mob, Calling c) {
        CompoundTag t = mob.getPersistentData().getCompound(Shadows.KEY);
        t.putInt("Calling", c.ordinal());
        if (!t.contains("Natural")) {
            t.putInt("Natural", Calling.natural(mob).ordinal());
        }
        mob.getPersistentData().put(Shadows.KEY, t);
    }

    /** In the calling it took to by nature: a fifth better at it. */
    public static boolean ownCalling(Mob mob) {
        CompoundTag t = mob.getPersistentData().getCompound(Shadows.KEY);
        return t.contains("Natural") && t.getInt("Natural") == of(mob).ordinal();
    }

    private static float aff(Mob mob) {
        return ownCalling(mob) ? 1.2F : 1.0F;
    }

    /** The calling a record answers to: the one set, else the one its kind takes to. */
    public static Calling ofRecord(LegionRecord r) {
        return r.calling >= 0 ? Calling.byIndex(r.calling) : Calling.natural(r.type);
    }

    public static float threatOf(Mob m) {
        Calling c = of(m);
        float v = c.threat * aff(m);
        Mind.State s = Mind.peek(m);
        if (c == Calling.REAVER && s != null && s.frenzyUntil > m.level().getGameTime()) {
            v *= 1.5F;
        }
        return v;
    }

    // ------------------------------------------------------------------------------------------------- the tick

    public static void tick(Mob mob, Mind.State s, ServerPlayer owner, @Nullable LivingEntity t, long now, ServerLevel level) {
        if (mob.tickCount % 5 != 0 || owner.level() != level) {
            return;
        }
        Calling c = of(mob);
        switch (c) {
            case BULWARK -> bulwark(mob, s, owner, t, now, level);
            case REAVER -> reaver(mob, s, t, now, level);
            case DEADEYE -> deadeye(mob, s, owner, t, now, level);
            case MENDER -> mender(mob, s, owner, now, level);
            case ARCANIST -> arcanist(mob, s, owner, t, now, level);
            case STALKER -> {
            }
            case HERALD -> herald(mob, s, owner, now, level);
        }
    }

    private static List<Mob> foesNear(Mob mob, Vec3 c, double r, @Nullable LivingEntity also) {
        List<Mob> out = new ArrayList<>();
        for (LivingEntity e : Arts.foes(mob, c, r, also)) {
            if (e instanceof Mob m) {
                out.add(m);
            }
        }
        return out;
    }

    // the shield
    private static void bulwark(Mob mob, Mind.State s, ServerPlayer owner, @Nullable LivingEntity t, long now, ServerLevel level) {
        // Intercept: whatever just struck its caller is challenged, and the Bulwark steps through the dark to it
        LivingEntity hitter = owner.getLastHurtByMob();
        if (hitter instanceof Mob hm && owner.tickCount - owner.getLastHurtByMobTimestamp() < 10 && now >= s.interceptAt
                && Shadows.mayAttack(mob, hm) && mob.distanceTo(hm) < 14.0D) {
            s.interceptAt = now + 100L;
            Threat.taunt(hm, mob, 80, now);
            Shadows.setTarget(mob, hm);
            if (mob.distanceTo(hm) > 3.0D) {
                Mind.leap(mob, hm, false, level);
            }
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, hm.getX(), hm.getY() + hm.getBbHeight() + 0.4D, hm.getZ(), 1, 0, 0, 0, 0);
            log("{}'s bulwark intercepts a {} going for them", owner.getScoreboardName(), hm.getType().getDescriptionId());
        }
        // its caller is down to a few hearts (or knocked out): everything round them is challenged, and it goes to stand over them
        if (owner.getHealth() < owner.getMaxHealth() * 0.3F && now >= s.interceptAt && Arts.inFight(owner)) {
            List<Mob> round = foesNear(mob, owner.position(), 10.0D, null);
            if (!round.isEmpty()) {
                s.interceptAt = now + 300L;
                for (Mob m : round) {
                    Threat.taunt(m, mob, 100, now);
                }
                if (mob.distanceTo(owner) > 4.0D) {
                    ShadowFollowGoal.teleportNear(mob, owner);
                }
                Arts.ring(level, owner.position(), 3.0D, ParticleTypes.SOUL, 24);
                log("{}'s bulwark stands over its fallen caller ({} challenged)", owner.getScoreboardName(), round.size());
            }
        }
        if (t == null || now < s.tauntAt) {
            return;
        }
        double r = 7.0D * (ownCalling(mob) ? 1.15D : 1.0D) * Legion.hordeBoost(owner);
        List<Mob> near = foesNear(mob, mob.position(), r, t);
        boolean wanted = false;
        for (Mob m : near) {
            wanted |= m.getTarget() != mob;
        }
        if (!wanted) {
            return;
        }
        s.tauntAt = now + 140L;
        int n = 0;
        for (Mob m : near) {
            if (n++ >= 10) {
                break;
            }
            Threat.taunt(m, mob, 80, now);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() + 0.4D, m.getZ(), 1, 0, 0, 0, 0);
        }
        Vec3 c = mob.position();
        for (int k = 1; k <= 4; k++) {
            double rr = r * k / 4.0D;
            Arts.later(level, k * 2, () -> Arts.ring(level, c, rr, ParticleTypes.SOUL, (int) (rr * 6)));
        }
        mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 0, true, false));
        log("{}'s bulwark challenges {} foes", owner.getScoreboardName(), Math.min(n, 10));
    }

    // the blade
    private static void reaver(Mob mob, Mind.State s, @Nullable LivingEntity t, long now, ServerLevel level) {
        boolean frenzy = s.frenzyUntil > now;
        if (frenzy) {
            level.sendParticles(DLParticles.EMBER.get(), mob.getX(), mob.getY() + mob.getBbHeight() * 0.6D, mob.getZ(), 2,
                    mob.getBbWidth() * 0.4D, mob.getBbHeight() * 0.3D, mob.getBbWidth() * 0.4D, 0.02D);
        }
        if (t == null && !frenzy) {
            s.rage = Math.max(0.0F, s.rage - 3.0F);
        }
        if (!frenzy && s.rage >= 100.0F && t != null) {
            frenzy(mob, s, now, level, 160);
        }
    }

    /** Full rage: a war-cry that pulls the foes round it onto it, then eight seconds of cleaving, quick, life-drinking strokes. */
    static void frenzy(Mob mob, Mind.State s, long now, ServerLevel level, int ticks) {
        s.rage = 0.0F;
        s.frenzyUntil = now + ticks;
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, true, false));
        for (Mob m : foesNear(mob, mob.position(), 5.0D * Legion.hordeBoost(Shadows.ownerPlayer(mob)), mob.getTarget())) {
            Threat.taunt(m, mob, 60, now);
        }
        Arts.burst(level, mob.position().add(0, mob.getBbHeight() * 0.6D, 0), DLParticles.EMBER.get(), 30, 0.5D);
        Arts.ring(level, mob.position(), 2.5D, ParticleTypes.SWEEP_ATTACK, 10);
        log("a reaver of {} goes into a frenzy", ownerName(mob));
    }

    // the marksman
    private static void deadeye(Mob mob, Mind.State s, ServerPlayer owner, @Nullable LivingEntity t, long now, ServerLevel level) {
        if (t == null) {
            return;
        }
        double d = mob.distanceTo(t);
        boolean see = mob.getSensing().hasLineOfSight(t);
        if (now >= s.lanceAt && see && d > 3.5D && d < 28.0D) {
            boolean native_ = Shadows.ranged(mob);
            s.lanceAt = now + (native_ ? 60L : 40L);
            s.lances++;
            boolean crit = s.lances % 3 == 0;
            float dmg = Arts.base(mob) * 1.1F * aff(mob) * (crit ? 2.0F : 1.0F);
            lance(mob, t, dmg, crit, level);
        }
        if (now >= s.markAt) {
            // the strongest foe in sight is marked for the whole legion
            LivingEntity best = null;
            for (Mob m : foesNear(mob, mob.position(), 24.0D, t)) {
                if (mob.getSensing().hasLineOfSight(m) && (best == null || m.getMaxHealth() > best.getMaxHealth())) {
                    best = m;
                }
            }
            if (best != null) {
                s.markAt = now + 200L;
                MARKED.put(best.getUUID(), now + 160L);
                best.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0, true, false));
                Arts.ring(level, best.position().add(0, best.getBbHeight() + 0.5D, 0), 0.6D, ParticleTypes.END_ROD, 8);
                log("{}'s deadeye marks a {}", owner.getScoreboardName(), best.getType().getDescriptionId());
            }
        }
    }

    /** A lance of shadow, eye to target: a line of cold fire and the hit. */
    public static void lance(Mob mob, LivingEntity t, float dmg, boolean crit, ServerLevel level) {
        Vec3 from = mob.getEyePosition();
        Vec3 to = t.position().add(0, t.getBbHeight() * 0.6D, 0);
        Arts.trail(level, from, to, ParticleTypes.SOUL_FIRE_FLAME, 3);
        Arts.magic(mob, t, dmg);
        if (crit) {
            level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 14, 0.3D, 0.3D, 0.3D, 0.3D);
        }
    }

    // the healer
    private static void mender(Mob mob, Mind.State s, ServerPlayer owner, long now, ServerLevel level) {
        if (now >= s.healAt) {
            LivingEntity worst = null;
            float frac = 0.95F;
            for (LivingEntity a : Arts.allies(mob, owner, 12.0D)) {
                float f = a.getHealth() / Math.max(1.0F, a.getMaxHealth());
                if (f < frac) {
                    frac = f;
                    worst = a;
                }
            }
            if (worst != null) {
                s.healAt = now + 40L;
                int rank = Shadows.rank(mob);
                float amount = (worst == owner ? 2.0F + rank * 0.5F : 2.0F + rank * 0.8F) * aff(mob);
                heal(mob, worst, amount, level, now);
            }
        }
        if (now >= s.waveAt) {
            List<LivingEntity> hurt = new ArrayList<>();
            for (LivingEntity a : Arts.allies(mob, owner, 8.0D)) {
                if (a.getHealth() < a.getMaxHealth() * 0.8F) {
                    hurt.add(a);
                }
            }
            if (hurt.size() >= 2) {
                s.waveAt = now + 400L;
                float amount = (3.0F + Shadows.rank(mob)) * aff(mob);
                for (LivingEntity a : hurt) {
                    heal(mob, a, amount, level, now);
                }
                Arts.ring(level, mob.position(), 4.0D, ParticleTypes.HAPPY_VILLAGER, 24);
                log("{}'s mender sends out a mending wave ({} healed)", owner.getScoreboardName(), hurt.size());
            }
        }
    }

    /** Knit an ally's wounds: a green thread to it. Foes nearby take it amiss (a healer draws some hatred). */
    public static void heal(Mob mender, LivingEntity a, float amount, ServerLevel level, long now) {
        if (amount <= 0.0F) {
            return;
        }
        a.heal(amount);
        Arts.trail(level, mender.position().add(0, mender.getBbHeight() * 0.6D, 0), a.position().add(0, a.getBbHeight() * 0.6D, 0),
                ParticleTypes.HAPPY_VILLAGER, 2);
        level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight() + 0.2D, a.getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
        for (Mob m : foesNear(mender, mender.position(), 10.0D, null)) {
            if (Threat.tracked(m)) {
                Threat.add(m, mender, amount * 0.4F / Math.max(0.1F, threatOf(mender)), now);
            }
        }
    }

    /** Last rites: a Mender near a shadow about to fall pulls it back at a third of its health, once a minute. */
    public static boolean rescue(Mob dying, long now) {
        if (!(dying.level() instanceof ServerLevel level)) {
            return false;
        }
        for (LivingEntity a : Arts.allies(dying, Shadows.ownerPlayer(dying), 14.0D)) {
            if (a instanceof Mob m && m != dying && Shadows.isShadow(m) && !Shadows.isTransient(m) && of(m) == Calling.MENDER) {
                Mind.State s = Mind.state(m);
                if (now >= s.ritesAt) {
                    s.ritesAt = now + 1200L;
                    dying.setHealth(Math.max(1.0F, dying.getMaxHealth() * 0.33F));
                    dying.removeAllEffects();
                    Arts.trail(level, m.position().add(0, m.getBbHeight() * 0.6D, 0), dying.position().add(0, dying.getBbHeight() * 0.6D, 0),
                            ParticleTypes.SOUL, 3);
                    Arts.burst(level, dying.position().add(0, dying.getBbHeight() * 0.5D, 0), ParticleTypes.TOTEM_OF_UNDYING, 30, 0.4D);
                    ServerPlayer owner = Shadows.ownerPlayer(dying);
                    LegionRecord mr = Legion.recordOf(m), dr = Legion.recordOf(dying);
                    if (owner != null && mr != null && dr != null) {
                        owner.displayClientMessage(Component.translatable("message.dusklegion.last_rites", mr.label(), dr.label())
                                .withStyle(ChatFormatting.AQUA), true);
                    }
                    log("a mender of {} pulls a falling shadow back (last rites)", ownerName(dying));
                    return true;
                }
            }
        }
        return false;
    }

    // the caster
    private static void arcanist(Mob mob, Mind.State s, ServerPlayer owner, @Nullable LivingEntity t, long now, ServerLevel level) {
        if (now >= s.empowerAt && (t != null || Arts.inFight(owner))) {
            int n = 0;
            for (LivingEntity a : Arts.allies(mob, owner, 10.0D)) {
                if (a != mob && (a == owner || a instanceof Mob am && am.getTarget() != null) && n < 3) {
                    n++;
                    a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0, true, true));
                    a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 0, true, true));
                    Arts.trail(level, mob.position().add(0, mob.getBbHeight() * 0.7D, 0), a.position().add(0, a.getBbHeight() * 0.6D, 0),
                            ParticleTypes.ENCHANT, 3);
                }
            }
            if (n > 0) {
                s.empowerAt = now + 160L;
            }
        }
        if (t == null) {
            return;
        }
        if (now >= s.hexAt && mob.distanceTo(t) < 16.0D && mob.getSensing().hasLineOfSight(t)) {
            s.hexAt = now + 120L;
            hex(t, 100, now);
            Arts.trail(level, mob.getEyePosition(), t.position().add(0, t.getBbHeight() * 0.6D, 0), ParticleTypes.WITCH, 3);
        }
        if (now >= s.novaAt) {
            // a dark nova on the thickest knot of foes: marked on the ground first
            Mob centre = null;
            int most = 1;
            List<Mob> all = foesNear(mob, mob.position(), 16.0D, t);
            for (Mob m : all) {
                int k = 0;
                for (Mob o : all) {
                    k += o != m && o.distanceToSqr(m) < 3.5D * 3.5D ? 1 : 0;
                }
                if (k > most) {
                    most = k;
                    centre = m;
                }
            }
            if (centre != null) {
                s.novaAt = now + 300L;
                Vec3 c = centre.position();
                float dmg = Arts.base(mob) * 1.5F * aff(mob);
                com.dusklegion.boss.Telegraph.circle(level, c, 3.5F, 20, 0xB070FF);
                Arts.later(level, 20, () -> {
                    for (LivingEntity e : Arts.foes(mob, c, 3.5D, null)) {
                        Arts.magic(mob, e, dmg);
                        Arts.push(e, c, 0.4D, 0.55D);
                    }
                    Arts.burst(level, c.add(0, 0.6D, 0), ParticleTypes.REVERSE_PORTAL, 60, 1.2D);
                    Arts.ring(level, c, 3.5D, ParticleTypes.WITCH, 30);
                });
                log("{}'s arcanist drops a dark nova on {} foes", owner.getScoreboardName(), most + 1);
            }
        }
    }

    public static void hex(LivingEntity t, int ticks, long now) {
        HEXED.put(t.getUUID(), now + ticks);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1));
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
    }

    // the banner
    private static void herald(Mob mob, Mind.State s, ServerPlayer owner, long now, ServerLevel level) {
        if (now < s.auraAt) {
            return;
        }
        s.auraAt = now + 40L;
        int n = 0;
        for (LivingEntity a : Arts.allies(mob, owner, 10.0D * aff(mob))) {
            BANNER.put(a.getUUID(), now + 60L);
            n++;
        }
        if (n > 1 && (mob.getTarget() != null || Arts.inFight(owner))) {
            level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY() + mob.getBbHeight() + 0.3D, mob.getZ(), 4, 0.15D, 0.4D, 0.15D, 0.01D);
            Arts.ring(level, mob.position(), 10.0D, DLParticles.EMBER.get(), 24);
        }
    }

    public static void banner(LivingEntity a, long until) {
        BANNER.put(a.getUUID(), until);
    }

    public static void aegis(LivingEntity a, long until) {
        AEGIS.put(a.getUUID(), until);
    }

    public static void mark(LivingEntity t, long until, boolean death) {
        (death ? DEATH_MARKED : MARKED).put(t.getUUID(), until);
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) Math.max(1L, until - t.level().getGameTime()), 0, true, false));
    }

    private static boolean active(Map<UUID, Long> map, LivingEntity e, long now) {
        Long until = map.get(e.getUUID());
        if (until == null) {
            return false;
        }
        if (until < now) {
            map.remove(e.getUUID());
            return false;
        }
        return true;
    }

    // ----------------------------------------------------------------------------------------- blows given and taken

    /** A blow from one of the legion's side: the blade's frenzy, the knife's back-stab, the banner, the marks on the victim. */
    public static float outgoing(LivingEntity attacker, LivingEntity victim, float amount, long now) {
        float m = 1.0F;
        if (attacker instanceof Mob mob && Shadows.isShadow(mob) && !Shadows.isTransient(mob)) {
            Calling c = of(mob);
            Mind.State s = Mind.peek(mob);
            if (c == Calling.REAVER && s != null && s.frenzyUntil > now) {
                m *= 1.6F * aff(mob);
            } else if (c == Calling.STALKER) {
                Vec3 look = victim.getLookAngle();
                Vec3 to = attacker.position().subtract(victim.position());
                if (look.x * to.x + look.z * to.z < 0.0D) {
                    m *= 1.5F * aff(mob);
                }
                if (active(DEATH_MARKED, victim, now)) {
                    m *= 2.0F;
                }
            }
        }
        if (active(BANNER, attacker, now)) {
            m *= 1.15F;
        }
        if (active(MARKED, victim, now)) {
            m *= 1.25F;
        }
        if (active(DEATH_MARKED, victim, now)) {
            m *= 1.5F;
        }
        if (active(HEXED, victim, now)) {
            m *= 1.15F;
        }
        return amount * m;
    }

    /** A blow landing on one of the legion's side. */
    public static float incoming(LivingEntity victim, float amount, long now) {
        float m = 1.0F;
        if (victim instanceof Mob mob && Shadows.isShadow(mob) && !Shadows.isTransient(mob) && of(mob) == Calling.BULWARK) {
            m *= ownCalling(mob) ? 0.55F : 0.65F;
        }
        if (active(BANNER, victim, now)) {
            m *= 0.9F;
        }
        if (active(AEGIS, victim, now)) {
            m *= 0.5F;
        }
        return amount * m;
    }

    /** After a blow lands: rage for a Reaver (and in a frenzy a cleave and a drink of the wound). */
    public static void dealt(Mob mob, LivingEntity victim, float dealt, long now) {
        if (of(mob) != Calling.REAVER || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        Mind.State s = Mind.state(mob);
        if (s.frenzyUntil > now) {
            mob.heal(dealt * 0.15F * (s.whirlUntil > now ? 2.0F : 1.0F));
            if (!cleaving) {
                cleaving = true;
                try {
                    int n = 0;
                    for (LivingEntity e : Arts.foes(mob, victim.position(), 3.0D, null)) {
                        if (e != victim && n++ < 2) {
                            Arts.strike(mob, e, dealt * 0.5F);
                            level.sendParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 1, 0, 0, 0, 0);
                        }
                    }
                } finally {
                    cleaving = false;
                }
            }
        } else {
            s.rage = Math.min(100.0F, s.rage + 9.0F * aff(mob));
        }
    }

    public static void taken(Mob mob, float amount) {
        if (of(mob) == Calling.REAVER) {
            Mind.State s = Mind.state(mob);
            if (s.frenzyUntil <= mob.level().getGameTime()) {
                s.rage = Math.min(100.0F, s.rage + 6.0F + amount);
            }
        }
    }

    /** A Stalker slips aside from one blow in four that it sees coming (melee only). */
    public static boolean dodge(Mob mob, DamageSource src) {
        if (of(mob) != Calling.STALKER || src.getDirectEntity() == null || src.getDirectEntity() != src.getEntity()
                || mob.getRandom().nextFloat() >= (ownCalling(mob) ? 0.3F : 0.25F) || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        Vec3 away = Arts.flat(mob.position().subtract(src.getDirectEntity().position()));
        Vec3 side = new Vec3(-away.z, 0, away.x).scale(mob.getRandom().nextBoolean() ? 0.6D : -0.6D);
        mob.setDeltaMovement(side.x, 0.25D, side.z);
        mob.hasImpulse = true;
        level.sendParticles(DLParticles.ASH.get(), mob.getX(), mob.getY() + mob.getBbHeight() * 0.5D, mob.getZ(), 10,
                mob.getBbWidth() * 0.4D, mob.getBbHeight() * 0.3D, mob.getBbWidth() * 0.4D, 0.02D);
        return true;
    }

    /** A Stalker that takes a life blinks on to the next foe at once. */
    public static void killed(Mob mob) {
        if (of(mob) != Calling.STALKER || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        LivingEntity next = null;
        double best = 100.0D;
        for (LivingEntity e : Arts.foes(mob, mob.position(), 10.0D, null)) {
            double d = e.distanceToSqr(mob);
            if (d < best) {
                best = d;
                next = e;
            }
        }
        if (next != null) {
            Shadows.setTarget(mob, next);
            Mind.leap(mob, next, false, level);
        }
    }

    public static void forget(UUID id) {
        MARKED.remove(id);
        DEATH_MARKED.remove(id);
        HEXED.remove(id);
        BANNER.remove(id);
        AEGIS.remove(id);
    }

    public static void clear() {
        MARKED.clear();
        DEATH_MARKED.clear();
        HEXED.clear();
        BANNER.clear();
        AEGIS.clear();
    }

    static String ownerName(Mob mob) {
        ServerPlayer o = Shadows.ownerPlayer(mob);
        return o == null ? "?" : o.getScoreboardName();
    }

    static void log(String fmt, Object... args) {
        if (logged++ < 60) {
            DuskLegion.LOGGER.info("Dusk Legion: " + fmt, args);
        }
    }
}
