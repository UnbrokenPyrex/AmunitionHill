package com.dusklegion.compat;

import com.dusklegion.DuskLegion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * The way to TaCZ Tycoon, when it is there (Dusk Legion does not need it), through its small public API found by
 * reflection: gate bounties paid into a hunter's account, a shadow fighting with a TaCZ gun its caller handed it, and
 * whether a horde is on.
 */
public final class TycoonBridge {
    private static Boolean present;
    private static Method payBounty, armedTick, armedRest, isGun, inWave;
    private static int failed;

    private TycoonBridge() {
    }

    public static boolean present() {
        if (present == null) {
            present = false;
            if (ModList.get().isLoaded("tacztycoon")) {
                try {
                    Class<?> api = Class.forName("com.tacztycoon.api.TycoonApi");
                    payBounty = api.getMethod("payBounty", ServerPlayer.class, double.class, String.class);
                    present = true;
                    try {
                        armedTick = api.getMethod("armedTick", Mob.class, LivingEntity.class);
                        armedRest = api.getMethod("armedRest", Mob.class);
                        isGun = api.getMethod("isGun", ItemStack.class);
                        inWave = api.getMethod("inWave", ServerPlayer.class);
                    } catch (NoSuchMethodException e) {
                        DuskLegion.LOGGER.warn("Dusk Legion: this TaCZ Tycoon is older (no armed shadows): {}", e.toString());
                    }
                } catch (ReflectiveOperationException | LinkageError e) {
                    DuskLegion.LOGGER.warn("Dusk Legion: TaCZ Tycoon is here but its API is not ({}); gate bounties are off", e.toString());
                }
            }
        }
        return present;
    }

    /** Pay a bounty in dollars (nothing, without Tycoon). Returns cents paid. */
    public static long payBounty(ServerPlayer sp, double dollars, String reason) {
        if (!present() || dollars <= 0.0D) {
            return 0L;
        }
        try {
            return (long) payBounty.invoke(null, sp, dollars, reason);
        } catch (ReflectiveOperationException e) {
            DuskLegion.LOGGER.warn("Dusk Legion: a gate bounty could not be paid: {}", e.toString());
            return 0L;
        }
    }

    public static boolean isGun(ItemStack stack) {
        if (stack.isEmpty() || !present() || isGun == null) {
            return false;
        }
        try {
            return (boolean) isGun.invoke(null, stack);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** A shadow with a TaCZ gun in hand shoots at its target (call every tick while it sees it). */
    public static void armedTick(Mob mob, LivingEntity target) {
        if (!present() || armedTick == null) {
            return;
        }
        try {
            armedTick.invoke(null, mob, target);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (failed++ < 3) {
                DuskLegion.LOGGER.warn("Dusk Legion: an armed shadow could not fire: {}", e.toString());
            }
        }
    }

    public static void armedRest(Mob mob) {
        if (!present() || armedRest == null) {
            return;
        }
        try {
            armedRest.invoke(null, mob);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    /** Is the player in a Tycoon horde or wave fight right now? */
    public static boolean inWave(ServerPlayer sp) {
        if (!present() || inWave == null) {
            return false;
        }
        try {
            return (boolean) inWave.invoke(null, sp);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
