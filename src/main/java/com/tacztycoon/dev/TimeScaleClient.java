package com.tacztycoon.dev;

import com.tacztycoon.TaczTycoon;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Timer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client half of {@link TimeScale}: stretches the client tick (the game timer) to match, and can hide toasts. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class TimeScaleClient {
    private static final boolean NO_TOASTS = Boolean.getBoolean("tacztycoon.notoasts");
    private static Field msPerTick;
    private static Object timer;
    private static float applied = 1.0F;

    private TimeScaleClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !TimeScale.enabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (NO_TOASTS) {
            mc.getToasts().clear();
        }
        float s = TimeScale.scale();
        if (s != applied && set(mc, 50.0F * s)) {
            applied = s;
            TaczTycoon.LOGGER.info("TaCZ Tycoon time scale: client tick is now {} ms", 50.0F * s);
        }
    }

    private static boolean set(Minecraft mc, float ms) {
        try {
            if (msPerTick == null) {
                for (Field f : Minecraft.class.getDeclaredFields()) {
                    if (f.getType() == Timer.class) {
                        f.setAccessible(true);
                        timer = f.get(mc);
                    }
                }
                for (Field f : Timer.class.getDeclaredFields()) {
                    if (f.getType() == float.class && Modifier.isFinal(f.getModifiers())) {
                        f.setAccessible(true);
                        msPerTick = f;
                    }
                }
            }
            msPerTick.setFloat(timer, ms);
            return true;
        } catch (Exception e) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon time scale: cannot set the client timer: {}", e.toString());
            return false;
        }
    }
}
