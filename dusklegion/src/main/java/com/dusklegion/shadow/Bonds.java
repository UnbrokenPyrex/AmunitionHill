package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.nature.Arts;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.SystemPacket;
import com.dusklegion.registry.DLParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bond Arts: two shadows of the right callings, fighting within reach of each other, act as one (a thread of dark
 * between them, a breath, then the blow). Each one is found the first time a legion does it, and the System says so.
 * A legion does one at most every six seconds; each has its own wait.
 */
public final class Bonds {
    public enum Bond {
        ANVIL("anvil_and_hammer", Calling.BULWARK, Calling.REAVER, 600),
        PINNING("pinning_shot", Calling.BULWARK, Calling.DEADEYE, 600),
        AEGIS("aegis", Calling.BULWARK, Calling.MENDER, 900),
        PINCER("pincer", Calling.BULWARK, Calling.STALKER, 600),
        BLOOD_PACT("blood_pact", Calling.REAVER, Calling.MENDER, 900),
        FURY("unbound_fury", Calling.REAVER, Calling.ARCANIST, 700),
        HEXFIRE("hexfire_volley", Calling.ARCANIST, Calling.DEADEYE, 700),
        WELLSPRING("wellspring", Calling.MENDER, Calling.ARCANIST, 900),
        CROSSFIRE("crossfire", Calling.DEADEYE, Calling.DEADEYE, 600),
        DEATH_MARK("death_mark", Calling.STALKER, Calling.DEADEYE, 700),
        SHADOW_DANCE("shadow_dance", Calling.STALKER, Calling.STALKER, 700),
        CHARGE("legion_charge", Calling.HERALD, null, 1200),
        HOLD_LINE("hold_the_line", Calling.HERALD, Calling.BULWARK, 1000),
        REQUIEM("black_requiem", Calling.HERALD, Calling.ARCANIST, 1000);

        public final String id;
        public final Calling a;
        @Nullable
        public final Calling b;
        public final int cooldown;

        Bond(String id, Calling a, @Nullable Calling b, int cooldown) {
            this.id = id;
            this.a = a;
            this.b = b;
            this.cooldown = cooldown;
        }

        @Nullable
        public static Bond byId(String id) {
            for (Bond b : values()) {
                if (b.id.equals(id)) {
                    return b;
                }
            }
            return null;
        }

        /** Does the second of the pair need to be fighting too? (A Mender or an Arcanist works from behind.) */
        boolean bothFight() {
            return a != Calling.MENDER && b != Calling.MENDER && b != Calling.ARCANIST && a != Calling.HERALD;
        }
    }

    private static final Map<UUID, Map<Bond, Long>> READY = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final int TETHER = 14;

    private Bonds() {
    }

    /** Every half second for a caller in a fight: is there a pair ready to act as one? */
    public static void tick(ServerPlayer owner) {
        ServerLevel level = owner.serverLevel();
        long now = level.getGameTime();
        if (now < NEXT.getOrDefault(owner.getUUID(), 0L)) {
            return;
        }
        List<Mob> field = field(owner);
        int fighting = 0;
        for (Mob m : field) {
            fighting += target(m) != null ? 1 : 0;
        }
        if (fighting < 1 || field.size() < 2) {
            return;
        }
        List<Bond> order = new ArrayList<>(List.of(Bond.values()));
        Collections.shuffle(order, new java.util.Random(now ^ owner.getUUID().getLeastSignificantBits()));
        Map<Bond, Long> ready = READY.computeIfAbsent(owner.getUUID(), k -> new HashMap<>());
        for (Bond b : order) {
            if (now < ready.getOrDefault(b, 0L)) {
                continue;
            }
            Mob[] pair = pair(b, field, true);
            if (pair != null && fire(owner, b, pair[0], pair[1], now)) {
                ready.put(b, now + b.cooldown);
                NEXT.put(owner.getUUID(), now + 120L);
                return;
            }
        }
    }

    /** Force one (the admin command, for testing): any pair of the right callings in the field, fighting or not. */
    public static boolean force(ServerPlayer owner, Bond b) {
        List<Mob> field = field(owner);
        Mob[] pair = pair(b, field, false);
        if (pair == null) {
            return false;
        }
        LivingEntity t = target(pair[0]) != null ? target(pair[0]) : pair[1] != null ? target(pair[1]) : null;
        if (t == null) {
            for (Mob m : field) {
                List<LivingEntity> f = Arts.foes(m, m.position(), 16.0D, null);
                if (!f.isEmpty()) {
                    t = f.get(0);
                    Shadows.setTarget(pair[0], t);
                    break;
                }
            }
        }
        return t != null && fire(owner, b, pair[0], pair[1], owner.serverLevel().getGameTime());
    }

    private static List<Mob> field(ServerPlayer owner) {
        List<Mob> out = new ArrayList<>();
        for (Mob m : owner.serverLevel().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(32.0D),
                e -> e.isAlive() && Shadows.isShadow(e) && !Shadows.isTransient(e) && owner.getUUID().equals(Shadows.owner(e)))) {
            Mind.State s = Mind.peek(m);
            if (s == null || !s.busy() && s.dash <= 0) {
                out.add(m);
            }
        }
        return out;
    }

    @Nullable
    private static LivingEntity target(Mob m) {
        LivingEntity t = m.getTarget();
        return t != null && t.isAlive() ? t : null;
    }

    @Nullable
    private static Mob[] pair(Bond b, List<Mob> field, boolean needFight) {
        for (Mob a : field) {
            if (Callings.of(a) != b.a) {
                continue;
            }
            if (b.a == Calling.HERALD && b.b == null) {
                int n = 0;
                for (Mob o : field) {
                    n += o != a && (!needFight || target(o) != null) && o.distanceToSqr(a) < 16.0D * 16.0D ? 1 : 0;
                }
                if (n >= 2) {
                    return new Mob[]{a, null};
                }
                continue;
            }
            for (Mob o : field) {
                if (o == a || Callings.of(o) != b.b || o.distanceToSqr(a) > TETHER * TETHER) {
                    continue;
                }
                boolean aFights = target(a) != null, oFights = target(o) != null;
                if (!needFight || (b.bothFight() ? aFights && oFights : aFights || oFights)) {
                    return new Mob[]{a, o};
                }
            }
        }
        return null;
    }

    private static boolean fire(ServerPlayer owner, Bond b, Mob a, @Nullable Mob o, long now) {
        ServerLevel level = owner.serverLevel();
        LivingEntity t = target(a) != null ? target(a) : o != null ? target(o) : null;
        if (t == null && b != Bond.WELLSPRING && b != Bond.AEGIS && b != Bond.HOLD_LINE && b != Bond.REQUIEM) {
            return false;
        }
        // the tether: a thread of dark between them, a breath before the blow
        if (o != null) {
            for (int k = 0; k < 3; k++) {
                Arts.later(level, k * 5, () -> Arts.trail(level, a.position().add(0, a.getBbHeight() * 0.6D, 0),
                        o.position().add(0, o.getBbHeight() * 0.6D, 0), ParticleTypes.SOUL_FIRE_FLAME, 2));
            }
        }
        Arts.burst(level, a.position().add(0, a.getBbHeight() + 0.3D, 0), DLParticles.EMBER.get(), 12, 0.3D);
        final LivingEntity target = t;
        Arts.later(level, 15, () -> {
            if (!a.isAlive()) {
                return;
            }
            run(level, owner, b, a, o != null && o.isAlive() ? o : null, target, level.getGameTime());
        });
        LegionRecord ra = Legion.recordOf(a), ro = o == null ? null : Legion.recordOf(o);
        Component who = o == null || ro == null ? Component.literal(ra == null ? "" : ra.label())
                : Component.literal((ra == null ? "?" : ra.label()) + " + " + ro.label());
        owner.displayClientMessage(Component.translatable("message.dusklegion.bond", Component.translatable("bond.dusklegion." + b.id), who)
                .withStyle(ChatFormatting.GOLD), true);
        owner.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.6F);
        Profile p = DuskData.profile(owner.server, owner.getUUID());
        if (p.bonds.add(b.id)) {
            DLNetwork.sendTo(owner, new SystemPacket(SystemPacket.BOND, b.id, "", b.ordinal()));
            DuskData.dirty(owner.server);
            com.dusklegion.progress.Ascension.sync(owner);
            if (p.bonds.size() >= 5) {
                com.dusklegion.progress.Awards.award(owner, "bonds_five");
            }
        }
        DuskLegion.LOGGER.info("Dusk Legion: {}'s legion uses the bond art {}", owner.getScoreboardName(), b.id);
        com.dusklegion.progress.DailyQuest.count(owner, com.dusklegion.progress.QuestDef.Kind.BOND, null, 1);
        return true;
    }

    // ---------------------------------------------------------------------------------------------- the arts

    private static void run(ServerLevel level, ServerPlayer owner, Bond b, Mob a, @Nullable Mob o, @Nullable LivingEntity t, long now) {
        boolean live = t != null && t.isAlive();
        switch (b) {
            case ANVIL -> {
                if (!live) {
                    return;
                }
                // the shield slams it still; the blade comes down on it
                Mind.leap(a, t, false, level);
                Arts.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 5);
                Arts.effect(t, MobEffects.WEAKNESS, 40, 1);
                Arts.strike(a, t, Arts.base(a));
                Arts.burst(level, t.position().add(0, 0.2D, 0), ParticleTypes.CLOUD, 20, 0.6D);
                if (o != null) {
                    Arts.later(level, 6, () -> {
                        if (!t.isAlive() || !o.isAlive()) {
                            return;
                        }
                        Mind.leap(o, t, false, level);
                        Arts.strike(o, t, Arts.base(o) * 3.0F);
                        for (LivingEntity e : Arts.foes(o, t.position(), 3.0D, null)) {
                            if (e != t) {
                                Arts.strike(o, e, Arts.base(o) * 0.8F);
                                Arts.push(e, t.position(), 0.9D, 0.35D);
                            }
                        }
                        Arts.ring(level, t.position(), 3.0D, ParticleTypes.SWEEP_ATTACK, 12);
                        level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 0.5D, t.getZ(), 1, 0, 0, 0, 0);
                    });
                }
            }
            case PINNING -> {
                if (!live) {
                    return;
                }
                for (LivingEntity e : Arts.foes(a, a.position(), 6.0D, t)) {
                    if (e instanceof Mob m) {
                        Threat.taunt(m, a, 100, now);
                    }
                }
                Arts.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 9);
                if (o != null) {
                    // a lance straight through the line
                    Vec3 from = o.getEyePosition();
                    Vec3 dir = t.position().add(0, t.getBbHeight() * 0.6D, 0).subtract(from).normalize();
                    Vec3 end = from.add(dir.scale(24.0D));
                    Arts.trail(level, from, end, ParticleTypes.SOUL_FIRE_FLAME, 4);
                    Arts.trail(level, from, end, ParticleTypes.END_ROD, 1);
                    for (LivingEntity e : Arts.foes(o, from.add(dir.scale(12.0D)), 13.0D, t)) {
                        Vec3 rel = e.position().add(0, e.getBbHeight() * 0.5D, 0).subtract(from);
                        double along = rel.dot(dir);
                        if (along > 0 && along < 24.0D && rel.subtract(dir.scale(along)).length() < 1.3D + e.getBbWidth() * 0.5D) {
                            Arts.magic(o, e, Arts.base(o) * 2.5F);
                            level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.6D, e.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
                        }
                    }
                }
            }
            case AEGIS -> {
                // a dome of ward round the shield: those of its side inside take half
                Vec3 c = a.position();
                for (LivingEntity e : Arts.foes(a, c, 5.0D, null)) {
                    Arts.push(e, c, 1.4D, 0.35D);
                }
                for (int k = 0; k < 12; k++) {
                    Arts.later(level, k * 10, () -> {
                        Vec3 at = a.isAlive() ? a.position() : c;
                        for (LivingEntity e : Arts.allies(a, owner, 5.0D)) {
                            Callings.aegis(e, level.getGameTime() + 15L);
                        }
                        for (int h = 0; h < 3; h++) {
                            double y = h * 1.4D, r = Math.sqrt(Math.max(0.1D, 25.0D - y * y));
                            Arts.ring(level, at.add(0, y, 0), r, ParticleTypes.END_ROD, 16);
                        }
                    });
                }
            }
            case PINCER -> {
                if (!live) {
                    return;
                }
                if (t instanceof Mob m) {
                    Threat.taunt(m, a, 60, now);
                }
                if (o != null) {
                    Arts.later(level, 4, () -> {
                        if (!t.isAlive() || !o.isAlive()) {
                            return;
                        }
                        Mind.leap(o, t, false, level);
                        boolean low = t.getHealth() < t.getMaxHealth() * 0.25F && !(t instanceof com.dusklegion.boss.GateBoss)
                                && !com.dusklegion.progress.Ascension.isBoss(t);
                        Arts.strike(o, t, low ? t.getHealth() + 1.0F : Arts.base(o) * 3.0F);
                        Arts.burst(level, t.position().add(0, t.getBbHeight() * 0.6D, 0), ParticleTypes.CRIT, 20, 0.4D);
                    });
                }
            }
            case BLOOD_PACT -> {
                if (o == null) {
                    return;
                }
                // the healer pours life into the blade: whole again, and straight into a frenzy
                Mob reaver = a;
                Arts.trail(level, o.position().add(0, o.getBbHeight() * 0.6D, 0), reaver.position().add(0, reaver.getBbHeight() * 0.6D, 0),
                        ParticleTypes.DAMAGE_INDICATOR, 3);
                reaver.heal(reaver.getMaxHealth() * 0.5F);
                Callings.frenzy(reaver, Mind.state(reaver), now, level, 200);
            }
            case FURY -> {
                if (o == null) {
                    return;
                }
                // unbound: the blade spins, dragging the foes round it into the strokes
                Mob reaver = a;
                Mind.State rs = Mind.state(reaver);
                rs.whirlUntil = now + 80L;
                if (rs.frenzyUntil < now + 80L) {
                    rs.frenzyUntil = now + 80L;
                }
                Arts.trail(level, o.getEyePosition(), reaver.position().add(0, reaver.getBbHeight() * 0.6D, 0), ParticleTypes.WITCH, 3);
                for (int k = 0; k < 8; k++) {
                    Arts.later(level, k * 10, () -> {
                        if (!reaver.isAlive()) {
                            return;
                        }
                        Vec3 c = reaver.position();
                        for (LivingEntity e : Arts.foes(reaver, c, 3.5D, null)) {
                            Arts.strike(reaver, e, Arts.base(reaver) * 0.7F);
                            Vec3 in = c.subtract(e.position()).normalize().scale(0.25D);
                            e.setDeltaMovement(e.getDeltaMovement().add(in.x, 0.05D, in.z));
                            e.hurtMarked = true;
                        }
                        Arts.ring(level, c, 2.5D, ParticleTypes.SWEEP_ATTACK, 8);
                    });
                }
            }
            case HEXFIRE -> {
                if (!live || o == null) {
                    return;
                }
                Mob deadeye = o;
                Vec3 to = t.position().add(0, t.getBbHeight() * 0.5D, 0);
                Arts.trail(level, deadeye.getEyePosition(), to, ParticleTypes.WITCH, 3);
                Arts.trail(level, deadeye.getEyePosition(), to, ParticleTypes.SOUL_FIRE_FLAME, 2);
                for (LivingEntity e : Arts.foes(deadeye, to, 4.0D, t)) {
                    Arts.magic(deadeye, e, Arts.base(deadeye) * 2.0F);
                    Callings.hex(e, 100, now);
                    Arts.push(e, to, 0.5D, 0.3D);
                }
                Arts.burst(level, to, ParticleTypes.FLAME, 40, 1.5D);
                Arts.burst(level, to, ParticleTypes.WITCH, 40, 1.5D);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, to.x, to.y, to.z, 1, 0, 0, 0, 0);
            }
            case WELLSPRING -> {
                Vec3 c = o != null ? a.position().add(o.position()).scale(0.5D) : a.position();
                for (int k = 0; k < 6; k++) {
                    Arts.later(level, k * 20, () -> {
                        for (LivingEntity e : Arts.allies(a, owner, 7.0D)) {
                            if (e.distanceToSqr(c) < 36.0D) {
                                e.heal(2.0F + Shadows.rank(a) * 0.5F);
                                if (e == owner) {
                                    for (MobEffectInstance ef : new ArrayList<>(e.getActiveEffects())) {
                                        if (!ef.getEffect().isBeneficial()) {
                                            e.removeEffect(ef.getEffect());
                                        }
                                    }
                                }
                            }
                        }
                        Arts.ring(level, c, 6.0D, ParticleTypes.HAPPY_VILLAGER, 30);
                        level.sendParticles(ParticleTypes.FALLING_WATER, c.x, c.y + 4.0D, c.z, 40, 4.0D, 0.2D, 4.0D, 0.0D);
                    });
                }
            }
            case CROSSFIRE -> {
                if (!live) {
                    return;
                }
                Callings.lance(a, t, Arts.base(a) * 2.0F, true, level);
                if (o != null) {
                    Callings.lance(o, t, Arts.base(o) * 2.0F, true, level);
                }
                Arts.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
            }
            case DEATH_MARK -> {
                if (!live) {
                    return;
                }
                // a is the Stalker, o the Deadeye
                Callings.mark(t, now + 100L, true);
                if (o != null) {
                    Arts.trail(level, o.getEyePosition(), t.position().add(0, t.getBbHeight() + 0.3D, 0), ParticleTypes.END_ROD, 3);
                }
                Arts.later(level, 6, () -> {
                    if (!t.isAlive() || !a.isAlive()) {
                        return;
                    }
                    Shadows.setTarget(a, t);
                    Mind.leap(a, t, false, level);
                    Arts.strike(a, t, Arts.base(a) * 2.5F);
                });
            }
            case SHADOW_DANCE -> {
                List<LivingEntity> foes = Arts.foes(a, a.position(), 12.0D, t);
                foes.sort((x, y) -> Double.compare(x.distanceToSqr(a), y.distanceToSqr(a)));
                int n = Math.min(6, foes.size());
                for (int k = 0; k < n; k++) {
                    LivingEntity e = foes.get(k);
                    Mob who = k % 2 == 0 || o == null ? a : o;
                    Arts.later(level, k * 5, () -> {
                        if (!e.isAlive() || !who.isAlive()) {
                            return;
                        }
                        Vec3 from = who.position();
                        Mind.leap(who, e, false, level);
                        Arts.trail(level, from.add(0, 0.8D, 0), who.position().add(0, 0.8D, 0), DLParticles.ASH.get(), 2);
                        Arts.strike(who, e, Arts.base(who) * 1.5F);
                    });
                }
            }
            case CHARGE -> {
                // the banner goes up: everyone of its side surges at their foe, stronger for a while
                level.sendParticles(ParticleTypes.END_ROD, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 30, 0.1D, 1.5D, 0.1D, 0.02D);
                Arts.ring(level, a.position(), 16.0D, DLParticles.EMBER.get(), 60);
                owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 0, true, true));
                for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(a.blockPosition()).inflate(16.0D),
                        e -> Shadows.isShadow(e) && Shadows.allied(e, a) && e.isAlive())) {
                    m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 1, true, true));
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1, true, true));
                    LivingEntity mt = target(m);
                    if (mt != null && m.distanceTo(mt) > 3.0D) {
                        Mind.State s = Mind.state(m);
                        Vec3 dir = Arts.flat(mt.position().subtract(m.position()));
                        s.dash("charge", mt, 12, dir, Arts.base(m) * 1.2F);
                    }
                }
            }
            case HOLD_LINE -> {
                Mob bulwark = o;
                for (LivingEntity e : Arts.allies(a, owner, 10.0D)) {
                    e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 1, true, true));
                    e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 0, true, true));
                }
                if (bulwark != null) {
                    for (LivingEntity e : Arts.foes(bulwark, bulwark.position(), 8.0D, t)) {
                        if (e instanceof Mob m) {
                            Threat.taunt(m, bulwark, 100, now);
                        }
                    }
                    Arts.ring(level, bulwark.position(), 8.0D, ParticleTypes.SOUL, 40);
                }
                Arts.ring(level, a.position(), 10.0D, ParticleTypes.END_ROD, 40);
            }
            case REQUIEM -> {
                for (LivingEntity e : Arts.foes(a, a.position(), 10.0D, t)) {
                    Arts.effect(e, MobEffects.WEAKNESS, 120, 1);
                    Arts.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 120, 0);
                    Callings.hex(e, 120, now);
                }
                for (LivingEntity e : Arts.allies(a, owner, 10.0D)) {
                    e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0, true, true));
                }
                Arts.burst(level, a.position().add(0, 1.0D, 0), ParticleTypes.SCULK_SOUL, 60, 3.0D);
                Arts.ring(level, a.position(), 10.0D, ParticleTypes.SQUID_INK, 40);
            }
        }
    }

    /** Which of the Bond Arts the callings now in the field could do (for the Legion screen). */
    public static int possible(List<Calling> field) {
        int mask = 0;
        for (Bond b : Bond.values()) {
            int na = Collections.frequency(field, b.a);
            boolean ok;
            if (b.b == null) {
                ok = na >= 1 && field.size() >= 3;
            } else if (b.a == b.b) {
                ok = na >= 2;
            } else {
                ok = na >= 1 && field.contains(b.b);
            }
            if (ok) {
                mask |= 1 << b.ordinal();
            }
        }
        return mask;
    }

    public static void forget(UUID owner) {
        READY.remove(owner);
        NEXT.remove(owner);
    }

    public static void clear() {
        READY.clear();
        NEXT.clear();
    }
}
