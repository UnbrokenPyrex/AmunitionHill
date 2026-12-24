package com.dusklegion.ability;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Dash (Left Alt): a quick burst in the way you are moving (a step back when standing still), costing a little
 * Umbra. For a few ticks of it nothing can touch you: dash through a blow as it lands, Dark Souls style. The client moves
 * the player at once (movement is the client's); the server charges the Umbra and holds the moment of grace.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Dash {
    public static final float COST = 8.0F;
    public static final int COOLDOWN = 16;
    /** Ticks of grace from the start of a dash. */
    public static final int GRACE = 7;
    private static final Map<UUID, Long> GRACE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private Dash() {
    }

    /** From the client: it has dashed. */
    public static void perform(ServerPlayer sp) {
        long now = sp.serverLevel().getGameTime();
        Long last = LAST.get(sp.getUUID());
        if (last != null && now - last < COOLDOWN - 2) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        if (p.umbra < COST && !sp.getAbilities().instabuild) {
            return;
        }
        if (!sp.getAbilities().instabuild) {
            p.umbra -= COST;
            com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.UMBRA, null, Math.round(COST));
        }
        com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.DASH, null, 1);
        LAST.put(sp.getUUID(), now);
        GRACE_UNTIL.put(sp.getUUID(), now + GRACE);
        ServerLevel level = sp.serverLevel();
        level.sendParticles(DLParticles.ASH.get(), sp.getX(), sp.getY() + 0.6D, sp.getZ(), 14, 0.3D, 0.5D, 0.3D, 0.04D);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.35F, 1.6F);
        Ascension.sync(sp);
    }

    public static boolean inGrace(net.minecraft.world.entity.Entity e) {
        Long until = GRACE_UNTIL.get(e.getUUID());
        return until != null && e.level().getGameTime() <= until;
    }

    /** Nothing lands during a dash's grace (only the void and /kill get through). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && inGrace(sp) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            if (sp.level() instanceof ServerLevel sl) {
                sl.sendParticles(DLParticles.EMBER.get(), sp.getX(), sp.getY() + 1.0D, sp.getZ(), 6, 0.3D, 0.4D, 0.3D, 0.02D);
            }
        }
    }
}
