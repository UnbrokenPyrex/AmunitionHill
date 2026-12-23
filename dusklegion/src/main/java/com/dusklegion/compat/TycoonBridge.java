package com.dusklegion.compat;

import com.dusklegion.DuskLegion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * The way to TaCZ Tycoon's economy, when it is there (Dusk Legion does not need it): gate bounties are paid into a
 * hunter's Tycoon account through its small public API, found by reflection.
 */
public final class TycoonBridge {
    private static Boolean present;
    private static Method payBounty;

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
}
