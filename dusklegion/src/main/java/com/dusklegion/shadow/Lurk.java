package com.dusklegion.shadow;

import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.progress.Ascension;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The caller's side of the legion, ticked every few ticks per player: noticing a fight (and calling the sunk shadows up
 * out of the ground behind each foe when the legion lurks), bringing sunk shadows back up when the stance changes,
 * sending Arise's extra shadows home, and the slow things (a tadpole growing up).
 */
public final class Lurk {
    private static final Map<UUID, Long> LAST_THREAT = new HashMap<>();
    private static int logged;

    private Lurk() {
    }

    /** No fight around the caller for three seconds. */
    public static boolean calm(ServerPlayer owner, long now) {
        return now - LAST_THREAT.getOrDefault(owner.getUUID(), -100000L) > 60L;
    }

    public static boolean threatened(ServerPlayer owner) {
        return !threats(owner).isEmpty();
    }

    /** What is fighting the caller's side right now: who hurt them, who they hit, and anything near going for them or their shadows. */
    public static List<LivingEntity> threats(ServerPlayer owner) {
        Set<LivingEntity> out = new LinkedHashSet<>();
        LivingEntity hurtBy = owner.getLastHurtByMob();
        if (hurtBy != null && hurtBy.isAlive() && owner.tickCount - owner.getLastHurtByMobTimestamp() < 80 && !Shadows.allied(owner, hurtBy)
                && hurtBy.level() == owner.level() && hurtBy.distanceTo(owner) < 40.0D) {
            out.add(hurtBy);
        }
        LivingEntity hit = owner.getLastHurtMob();
        if (hit != null && hit.isAlive() && owner.tickCount - owner.getLastHurtMobTimestamp() < 80 && !Shadows.allied(owner, hit)
                && hit.level() == owner.level() && hit.distanceTo(owner) < 40.0D && !(hit instanceof net.minecraft.world.entity.player.Player)
                && !(hit instanceof net.minecraft.world.entity.npc.AbstractVillager)
                && !(hit instanceof net.minecraft.world.entity.animal.Animal && !(hit instanceof net.minecraft.world.entity.monster.Enemy))) {
            out.add(hit);
        }
        for (Mob m : owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(18.0D, 8.0D, 18.0D))) {
            LivingEntity t = m.getTarget();
            if (m.isAlive() && t != null && !Shadows.isShadow(m) && (t == owner || Shadows.isShadow(t) && Shadows.allied(t, owner))) {
                out.add(m);
            }
        }
        return new ArrayList<>(out);
    }

    public static void tick(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (p.legion.isEmpty()) {
            return;
        }
        long now = player.server.overworld().getGameTime();
        List<LivingEntity> threats = threats(player);
        if (!threats.isEmpty()) {
            LAST_THREAT.put(player.getUUID(), now);
        }
        boolean changed = false;
        Stance stance = p.stance();
        int raised = 0;
        for (LegionRecord r : p.legion) {
            // Arise's extra shadows go home once their time is up and the fight is over
            if (r.tempUntil > 0L && now > r.tempUntil && (calm(player, now) || now > r.tempUntil + 600L)) {
                Legion.stow(player.serverLevel(), r, false);
                r.tempUntil = 0L;
                changed = true;
                continue;
            }
            if (!r.deployed || r.restUntil > now) {
                continue;
            }
            r.fieldTicks += 4;
            if ("minecraft:tadpole".equals(r.type) && r.fieldTicks > 24000L) {
                changed |= grow(player, r);
            }
            if (!r.submerged || raised >= 3) {
                continue;
            }
            if (stance != Stance.LURK) {
                Legion.riseBeside(player, r);
                raised++;
                changed = true;
            } else if (!threats.isEmpty()) {
                LivingEntity foe = threats.get(raised % threats.size());
                if (Legion.surfaceAt(player, r, foe) != null) {
                    raised++;
                    changed = true;
                }
            }
        }
        if (raised > 0 && stance == Stance.LURK && logged++ < 20) {
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion: {} shadows rise behind {}'s foes", raised, player.getScoreboardName());
        }
        if (changed) {
            DuskData.dirty(player.server);
            Ascension.sync(player);
            Ascension.syncLegion(player);
        }
    }

    /** A tadpole's twenty minutes are up: it is a frog now (wherever it is). */
    private static boolean grow(ServerPlayer player, LegionRecord r) {
        if (r.entity != null) {
            Legion.stow(player.serverLevel(), r, true);
        }
        r.type = "minecraft:frog";
        r.nbt.remove("Age");
        r.nbt.remove("Size");
        r.name = net.minecraft.network.chat.Component.translatable("entity.minecraft.frog").getString();
        Whispers.say(player, "grown", r.label());
        return true;
    }

    public static void forget(UUID player) {
        LAST_THREAT.remove(player);
    }
}
