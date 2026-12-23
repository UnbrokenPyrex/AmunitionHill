package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Hatred: every foe fighting a legion keeps a tally of who has hurt it, weighed by calling (a Bulwark's blows count
 * three times, a Stalker's half), and goes for whoever it hates most. A Challenge (a Bulwark's, a Reaver's war-cry)
 * fixes its eyes on the challenger for a few seconds, whatever else strikes it. The masters of the gates are harder
 * to hold: a Challenge lasts half as long on them, and they hate the living more than the dead.
 */
public final class Threat {
    private static final Map<UUID, Table> TABLES = new HashMap<>();
    private static int logged;

    private Threat() {
    }

    private static final class Table {
        final Map<UUID, Float> hate = new HashMap<>();
        @Nullable
        UUID tauntBy;
        long tauntUntil;
        @Nullable
        UUID current;
        long touched;
    }

    /** Hatred stirred in a foe by a blow (or a heal, or a Challenge) from one of a legion's side. */
    public static void add(LivingEntity foe, Entity source, float amount, long now) {
        if (!(foe instanceof Mob) || Shadows.isShadow(foe) || amount <= 0.0F || !(source instanceof LivingEntity)) {
            return;
        }
        float w = amount;
        if (Shadows.isShadow(source) && source instanceof Mob m) {
            w *= Callings.threatOf(m);
        } else if (source instanceof Player) {
            w *= boss(foe) ? 1.3F : 1.0F;
        } else {
            return;
        }
        Table t = TABLES.computeIfAbsent(foe.getUUID(), k -> new Table());
        t.hate.merge(source.getUUID(), w, Float::sum);
        t.touched = now;
    }

    /** Fix a foe's eyes on the challenger for a while (half as long for a master), and set its hatred above everyone's. */
    public static void taunt(Mob foe, LivingEntity by, int ticks, long now) {
        if (Shadows.isShadow(foe) || !foe.isAlive()) {
            return;
        }
        Table t = TABLES.computeIfAbsent(foe.getUUID(), k -> new Table());
        float top = 0.0F;
        for (float v : t.hate.values()) {
            top = Math.max(top, v);
        }
        t.hate.put(by.getUUID(), top * 1.25F + 10.0F);
        t.tauntBy = by.getUUID();
        t.tauntUntil = now + (boss(foe) ? ticks / 2 : ticks);
        t.current = by.getUUID();
        t.touched = now;
        Shadows.setTarget(foe, by);
    }

    /** Is this foe held by someone's Challenge right now, and by whom? */
    @Nullable
    public static UUID tauntedBy(Entity foe, long now) {
        Table t = TABLES.get(foe.getUUID());
        return t != null && t.tauntBy != null && now < t.tauntUntil ? t.tauntBy : null;
    }

    public static boolean tracked(Entity foe) {
        return TABLES.containsKey(foe.getUUID());
    }

    private static boolean boss(Entity e) {
        return e instanceof com.dusklegion.boss.GateBoss || com.dusklegion.progress.Ascension.isBoss(e);
    }

    /** Twice a second: hatred cools, the dead and the gone drop off, and every foe turns on whom it hates most. */
    public static void tick(MinecraftServer server) {
        if (TABLES.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, Table>> it = TABLES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Table> en = it.next();
            Table t = en.getValue();
            Entity fe = Shadows.find(server, en.getKey());
            if (!(fe instanceof Mob foe) || !foe.isAlive() || now - t.touched > 600L) {
                it.remove();
                continue;
            }
            ServerLevel level = (ServerLevel) foe.level();
            LivingEntity best = null;
            float bestHate = 0.0F;
            float currentHate = 0.0F;
            Iterator<Map.Entry<UUID, Float>> hi = t.hate.entrySet().iterator();
            while (hi.hasNext()) {
                Map.Entry<UUID, Float> h = hi.next();
                float v = h.getValue() * 0.96F;
                Entity e = level.getEntity(h.getKey());
                if (e == null) {
                    e = server.getPlayerList().getPlayer(h.getKey());
                }
                if (!(e instanceof LivingEntity le) || !le.isAlive() || le.level() != level || le.distanceToSqr(foe) > 32.0D * 32.0D
                        || le instanceof ServerPlayer sp && (sp.isCreative() || sp.isSpectator()) || v < 0.05F) {
                    hi.remove();
                    continue;
                }
                h.setValue(v);
                if (h.getKey().equals(t.current)) {
                    currentHate = v;
                }
                if (v > bestHate) {
                    bestHate = v;
                    best = le;
                }
            }
            if (t.hate.isEmpty()) {
                it.remove();
                continue;
            }
            LivingEntity want = best;
            if (t.tauntBy != null && now < t.tauntUntil) {
                Entity by = level.getEntity(t.tauntBy);
                if (by instanceof LivingEntity le && le.isAlive()) {
                    want = le;
                }
            } else if (best != null && t.current != null && !best.getUUID().equals(t.current) && bestHate < currentHate * 1.15F) {
                // a little stubborn: it takes clearly more hatred to turn it
                Entity cur = level.getEntity(t.current);
                if (cur == null) {
                    cur = server.getPlayerList().getPlayer(t.current);
                }
                if (cur instanceof LivingEntity le && le.isAlive() && le.level() == level) {
                    want = le;
                }
            }
            if (want != null && foe.getTarget() != want) {
                Shadows.setTarget(foe, want);
                if (logged++ < 12) {
                    DuskLegion.LOGGER.info("Dusk Legion: a {} turns on {} (hatred)", foe.getType().getDescriptionId(),
                            Shadows.isShadow(want) ? "a shadow " + want.getType().getDescriptionId() : want.getName().getString());
                }
            }
            t.current = want == null ? null : want.getUUID();
        }
    }

    public static void forget(UUID foe) {
        TABLES.remove(foe);
    }

    public static void clear() {
        TABLES.clear();
    }
}
