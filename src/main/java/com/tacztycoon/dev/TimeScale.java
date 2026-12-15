package com.tacztycoon.dev;

import com.tacztycoon.TaczTycoon;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Recording aid, off unless the JVM is started with -Dtacztycoon.timescale.file=&lt;file&gt;: the file holds a number (1 to
 * 10) and the game runs that many times slower (server ticks here, client ticks in {@link TimeScaleClient}), so a slow
 * software renderer still draws enough frames per game second for smooth footage once the video is sped back up.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class TimeScale {
    private static final String FILE = System.getProperty("tacztycoon.timescale.file");
    private static volatile float scale = 1.0F;
    private static volatile long lastRead;
    private static long tickStart;

    private TimeScale() {
    }

    public static boolean enabled() {
        return FILE != null;
    }

    public static float scale() {
        if (FILE == null) {
            return 1.0F;
        }
        long now = System.currentTimeMillis();
        if (now - lastRead > 250L) {
            lastRead = now;
            try {
                float s = Float.parseFloat(Files.readString(Path.of(FILE)).trim());
                scale = Math.max(1.0F, Math.min(10.0F, s));
            } catch (Exception ignored) {
                // keep the last value
            }
        }
        return scale;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (FILE == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            tickStart = System.nanoTime();
            return;
        }
        float s = scale();
        if (s <= 1.001F) {
            return;
        }
        long left = (long) (50_000_000L * s) - (System.nanoTime() - tickStart);
        if (left > 0) {
            try {
                Thread.sleep(left / 1_000_000L, (int) (left % 1_000_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
