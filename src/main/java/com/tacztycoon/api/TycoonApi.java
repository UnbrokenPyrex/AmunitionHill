package com.tacztycoon.api;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.IncomeLog;
import com.tacztycoon.economy.Licenses;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * What other mods (Dusk Legion, by name, without depending on this one) call to work with the Tycoon economy. Every
 * method is static and takes only Minecraft and Java types, so it can be called by reflection.
 */
public final class TycoonApi {
    private TycoonApi() {
    }

    /**
     * Pay a bounty into a player's account: counted as bounty income (the Bounty license's half again applies), shown
     * on screen with what it was for. Returns what was paid, in cents.
     */
    public static long payBounty(ServerPlayer player, double dollars, String reason) {
        double mult = Bank.get(player.server).perk(player.getUUID(), Licenses.BOUNTY) > 0 ? 1.5D : 1.0D;
        long paid = EconomyService.payForGoods(player.server, player.getUUID(), Money.toCents(dollars * mult), 1.0D, IncomeLog.Source.BOUNTIES);
        if (paid > 0) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.api_bounty", Money.format(paid), reason)
                    .withStyle(ChatFormatting.GOLD), false);
            EconomyService.sync(player);
            TaczTycoon.LOGGER.info("TaCZ Tycoon: paid {} a bounty of {} ({})", player.getScoreboardName(), Money.format(paid), reason);
        }
        return paid;
    }

    /** The player's Tycoon rank (0 is the first), by lifetime earnings. */
    public static int rank(ServerPlayer player) {
        return Ranks.rankFor(Bank.get(player.server).account(player.getUUID()).lifetime);
    }

    /** The caller of a Dusk Legion shadow (its kills are theirs), if they are online. */
    @javax.annotation.Nullable
    public static ServerPlayer shadowOwner(net.minecraft.world.entity.Entity e) {
        net.minecraft.nbt.CompoundTag t = e.getPersistentData().getCompound("dusklegion_shadow");
        if (!t.hasUUID("Owner") || e.getServer() == null) {
            return null;
        }
        return e.getServer().getPlayerList().getPlayer(t.getUUID("Owner"));
    }

    /** Is this a TaCZ gun? */
    public static boolean isGun(net.minecraft.world.item.ItemStack stack) {
        return com.tacztycoon.entity.enemy.EnemyGuns.isGun(stack);
    }

    /** Is the player in a horde or wave fight right now (on its list)? */
    public static boolean inWave(ServerPlayer player) {
        return com.tacztycoon.wave.WaveManager.waveOf(player) != null;
    }

    /**
     * A mob of another mod (a Dusk Legion shadow) holding a TaCZ gun fights with it: called every tick while it has a target
     * in sight. Short bursts with a pause between, the magazine topped up by hand when it runs dry (half a second's reload
     * and more), the bolt worked when the gun asks. Its state rides in its persistent data.
     */
    public static void armedTick(net.minecraft.world.entity.Mob mob, net.minecraft.world.entity.LivingEntity target) {
        net.minecraft.world.item.ItemStack gun = mob.getMainHandItem();
        if (!com.tacztycoon.entity.enemy.EnemyGuns.isGun(gun) || !com.tacztycoon.entity.enemy.EnemyGuns.usable()) {
            return;
        }
        net.minecraft.nbt.CompoundTag st = mob.getPersistentData().getCompound("tacztycoon_armed");
        if (!st.getBoolean("Drawn") || st.getInt("Item") != System.identityHashCode(gun.getItem())) {
            com.tacztycoon.entity.enemy.EnemyGuns.ready(mob);
            st.putBoolean("Drawn", true);
            st.putInt("Item", System.identityHashCode(gun.getItem()));
            st.putInt("Pause", 10);
        }
        int pause = st.getInt("Pause");
        if (pause > 0) {
            st.putInt("Pause", pause - 1);
            mob.getPersistentData().put("tacztycoon_armed", st);
            return;
        }
        int burst = st.getInt("Burst");
        if (burst <= 0) {
            burst = 3 + mob.getRandom().nextInt(4);
        }
        com.tacztycoon.entity.enemy.EnemyGuns.aim(mob, true);
        net.minecraft.world.phys.Vec3 from = mob.getEyePosition();
        net.minecraft.world.phys.Vec3 d = target.position().add(0, target.getBbHeight() * 0.6D, 0).subtract(from);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (net.minecraft.util.Mth.atan2(d.z, d.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(net.minecraft.util.Mth.atan2(d.y, flat) * net.minecraft.util.Mth.RAD_TO_DEG);
        yaw += (float) mob.getRandom().triangle(0.0D, 1.2D);
        pitch += (float) mob.getRandom().triangle(0.0D, 0.8D);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setXRot(pitch);
        switch (com.tacztycoon.entity.enemy.EnemyGuns.shoot(mob, pitch, yaw)) {
            case "SUCCESS" -> {
                if (--burst <= 0) {
                    st.putInt("Pause", 14 + mob.getRandom().nextInt(16));
                }
            }
            case "NO_AMMO" -> {
                com.tacztycoon.entity.enemy.EnemyGuns.refill(gun);
                st.putInt("Pause", 30 + mob.getRandom().nextInt(15));
                com.tacztycoon.entity.enemy.EnemyGuns.aim(mob, false);
            }
            case "NEED_BOLT" -> com.tacztycoon.entity.enemy.EnemyGuns.bolt(mob);
            case "NOT_DRAW", "NOT_GUN", "ERROR" -> {
                st.putBoolean("Drawn", false);
                st.putInt("Pause", 10);
            }
            default -> {
            }
        }
        st.putInt("Burst", burst);
        mob.getPersistentData().put("tacztycoon_armed", st);
    }

    /** Lower the gun (no target any more). */
    public static void armedRest(net.minecraft.world.entity.Mob mob) {
        if (mob.getPersistentData().contains("tacztycoon_armed")) {
            com.tacztycoon.entity.enemy.EnemyGuns.aim(mob, false);
        }
    }

    /** The player's balance, in cents. */
    public static long balance(ServerPlayer player) {
        return Bank.get(player.server).account(player.getUUID()).balance;
    }

    /**
     * Is the war on right now: a horde night, a wave anywhere, or the final siege? The same rule keeps this mod's world
     * events away; Dusk Legion keeps its gates shut by it too.
     */
    public static boolean stormy(net.minecraft.server.MinecraftServer server) {
        net.minecraft.server.level.ServerLevel ow = server.overworld();
        return com.tacztycoon.wave.WaveManager.isHordeNight(ow) || com.tacztycoon.wave.WaveManager.anyActive()
                || com.tacztycoon.finale.FinaleData.get(server).phase != com.tacztycoon.finale.FinaleData.NONE;
    }

    /** Ticks until tonight's horde comes (it comes at dusk, 13000), if today is a horde day and dusk is ahead; -1 if not. */
    public static long hordeIn(net.minecraft.server.MinecraftServer server) {
        net.minecraft.server.level.ServerLevel ow = server.overworld();
        if (TycoonConfig.COMMON.hordeNightInterval.get() <= 0
                || !ow.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) {
            return -1L;
        }
        long time = ow.getDayTime();
        long tod = time % 24000L;
        if (com.tacztycoon.wave.WaveManager.hordeNumber(time / 24000L) < 1 || tod >= 13000L) {
            return -1L;
        }
        return 13000L - tod;
    }
}
