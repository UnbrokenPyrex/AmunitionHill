package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.QuestPacket;
import com.dusklegion.network.SystemPacket;
import com.dusklegion.shadow.Shadows;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The daily quest, the System's discipline: every in-game day (twenty minutes of play) a short list of tasks arrives:
 * sprint so far, defeat so many hostiles, crouch so many times, jump so many times (they grow with your level). Finish
 * them in time for experience and a stat point (another every seventh day in a row). Let the day run out on them and
 * the penalty lands: five minutes of the Hunter's Fatigue (slowness and weakness). A day that runs out while you are
 * offline is simply replaced.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class DailyQuest {
    public static final int SPRINT = 0, KILLS = 1, CROUCH = 2, JUMPS = 3;
    public static final int DAY = 24000;
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Boolean> SHIFT = new HashMap<>();
    private static final Map<UUID, Double> RUN = new HashMap<>();
    private static final Map<UUID, Boolean> DIRTY = new HashMap<>();

    private DailyQuest() {
    }

    /** Today's goals at a level: metres sprinted, hostiles defeated, crouches, jumps. */
    public static int[] goals(int level) {
        return new int[]{Math.min(2000, 400 + level * 20), Math.min(50, 10 + level / 2), 30, Math.min(60, 30 + level / 2)};
    }

    private static boolean on() {
        return DLConfig.COMMON.dailyQuest.get();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp) || !on()) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        if (p.level < 2) {
            return;
        }
        long now = sp.server.overworld().getGameTime();
        UUID id = sp.getUUID();
        boolean live = p.questUntil > now && !p.questDone;
        // sprinting: horizontal metres while on foot and sprinting
        Vec3 pos = sp.position();
        Vec3 last = LAST.put(id, pos);
        if (live && last != null && sp.isSprinting() && !sp.isPassenger() && !sp.getAbilities().flying) {
            double d = Math.sqrt((pos.x - last.x) * (pos.x - last.x) + (pos.z - last.z) * (pos.z - last.z));
            if (d < 1.2D) {
                double run = RUN.getOrDefault(id, 0.0D) + d;
                int whole = (int) run;
                RUN.put(id, run - whole);
                if (whole > 0) {
                    progress(sp, p, SPRINT, whole);
                }
            }
        }
        // crouches: each press of sneak
        boolean sh = sp.isShiftKeyDown();
        Boolean was = SHIFT.put(id, sh);
        if (live && sh && was != null && !was) {
            progress(sp, p, CROUCH, 1);
        }
        if (sp.tickCount % 20 != 0) {
            return;
        }
        if (p.questUntil < 0L) {
            assign(sp, p, now);
        } else if (now >= p.questUntil) {
            if (!p.questDone) {
                fail(sp, p);
            }
            assign(sp, p, now);
        }
        if (DIRTY.getOrDefault(id, false) || sp.tickCount % 200 == 0) {
            sync(sp, p, now);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !on()) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        long now = sp.server.overworld().getGameTime();
        if (p.level >= 2 && p.questUntil >= 0L && now >= p.questUntil) {
            // it ran out while you were away: no penalty, a fresh day
            assign(sp, p, now);
        }
        sync(sp, p, now);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST.remove(id);
        SHIFT.remove(id);
        RUN.remove(id);
        DIRTY.remove(id);
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && on()) {
            progress(sp, DuskData.profile(sp.server, sp.getUUID()), JUMPS, 1);
        }
    }

    /** A hostile's death counts for whoever killed it, or for the caller of the shadow that did. */
    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Enemy) || event.getEntity().level().isClientSide || !on() || Shadows.isShadow(event.getEntity())) {
            return;
        }
        ServerPlayer sp = null;
        net.minecraft.world.entity.Entity k = event.getSource().getEntity();
        if (k instanceof ServerPlayer p) {
            sp = p;
        } else if (k != null && Shadows.isShadow(k) && k.getServer() != null) {
            UUID o = Shadows.owner(k);
            sp = o == null ? null : k.getServer().getPlayerList().getPlayer(o);
        }
        if (sp != null) {
            progress(sp, DuskData.profile(sp.server, sp.getUUID()), KILLS, 1);
        }
    }

    private static void progress(ServerPlayer sp, Profile p, int task, int n) {
        long now = sp.server.overworld().getGameTime();
        if (p.level < 2 || p.questDone || p.questUntil <= now) {
            return;
        }
        int[] g = goals(p.level);
        if (p.quest[task] >= g[task]) {
            return;
        }
        p.quest[task] = Math.min(g[task], p.quest[task] + n);
        DIRTY.put(sp.getUUID(), true);
        for (int i = 0; i < g.length; i++) {
            if (p.quest[i] < g[i]) {
                return;
            }
        }
        complete(sp, p, now);
    }

    private static void assign(ServerPlayer sp, Profile p, long now) {
        java.util.Arrays.fill(p.quest, 0);
        p.questDone = false;
        p.questUntil = now + DAY;
        DuskData.dirty(sp.server);
        int[] g = goals(p.level);
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_NEW, String.valueOf(g[SPRINT]) + "," + g[KILLS] + "," + g[CROUCH] + "," + g[JUMPS],
                "", p.questStreak));
        DIRTY.put(sp.getUUID(), true);
        DuskLegion.LOGGER.info("Dusk Legion: a daily quest arrives for {}", sp.getName().getString());
    }

    private static void complete(ServerPlayer sp, Profile p, long now) {
        p.questDone = true;
        p.questStreak++;
        long xp = Math.max(30L, Progression.xpToNext(p.level) / 4L);
        int points = 1 + (p.questStreak % 7 == 0 ? 1 : 0);
        p.points += points;
        Ascension.giveXp(sp, xp);
        Ascension.sync(sp);
        sp.serverLevel().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_DONE, String.valueOf(xp), String.valueOf(points), p.questStreak));
        // with TaCZ Tycoon the System pays too: more for a higher hunter rank
        int cash = com.dusklegion.config.DLConfig.COMMON.questCash.get();
        if (cash > 0) {
            com.dusklegion.compat.TycoonBridge.payBounty(sp, cash * (1.0D + 2.0D * com.dusklegion.data.HunterRank.of(p.level)), "the System's daily quest");
        }
        DuskData.dirty(sp.server);
        sync(sp, p, now);
        DuskLegion.LOGGER.info("Dusk Legion: {} completes the daily quest (day {} in a row)", sp.getName().getString(), p.questStreak);
    }

    private static void fail(ServerPlayer sp, Profile p) {
        p.questStreak = 0;
        DuskData.dirty(sp.server);
        if (DLConfig.COMMON.questPenalty.get()) {
            sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6000, 0, false, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 6000, 0, false, false, true));
            DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.PENALTY, "", "", 0));
        }
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_FAILED, "", "", 0));
        DuskLegion.LOGGER.info("Dusk Legion: {} fails the daily quest", sp.getName().getString());
    }

    public static void sync(ServerPlayer sp, Profile p, long now) {
        DIRTY.put(sp.getUUID(), false);
        boolean active = on() && p.level >= 2 && p.questUntil > now;
        DLNetwork.sendTo(sp, new QuestPacket(active, p.quest.clone(), goals(p.level), p.questDone, (int) Math.max(0L, p.questUntil - now),
                p.questStreak));
    }

    /** For the admin command and tests: finish every task now. */
    public static void finishNow(ServerPlayer sp) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        long now = sp.server.overworld().getGameTime();
        if (p.questUntil <= now) {
            assign(sp, p, now);
        }
        int[] g = goals(p.level);
        for (int i = 0; i < g.length; i++) {
            if (i != KILLS) {
                p.quest[i] = g[i];
            }
        }
        // one kill short, then the last kill (the kills may already have been done in play)
        p.quest[KILLS] = Math.max(0, Math.min(p.quest[KILLS], g[KILLS] - 1));
        progress(sp, p, KILLS, 1);
    }

    /** For the admin command and tests: let the day run out now (the penalty included). */
    public static void expireNow(ServerPlayer sp) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        p.questUntil = sp.server.overworld().getGameTime();
    }
}
