package com.tacztycoon.client.worldevent;

import com.tacztycoon.TaczTycoon;
import net.minecraft.client.renderer.Rect2i;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;

/**
 * Jade's "what am I looking at" box sits at the top middle of the screen, right where the event compass is. This reads where
 * Jade drew its box last frame (by reflection, so Jade stays optional) so the compass can step down out of its way.
 */
final class JadeAvoid {
    private static boolean tried;
    private static Field shown;
    private static Field rect;

    private JadeAvoid() {
    }

    /** The bottom edge of Jade's box if it is showing and overlaps [left, right) x [top, bottom), else -1. */
    static int bottomIfOver(int left, int right, int top, int bottom) {
        if (!tried) {
            tried = true;
            if (ModList.get().isLoaded("jade")) {
                try {
                    Class<?> c = Class.forName("snownee.jade.overlay.OverlayRenderer");
                    shown = c.getField("shown");
                    rect = c.getDeclaredField("morphRect");
                    rect.setAccessible(true);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    shown = null;
                    TaczTycoon.LOGGER.info("TaCZ Tycoon: cannot see where Jade draws ({}); the event compass stays put", e.toString());
                }
            }
        }
        if (shown == null) {
            return -1;
        }
        try {
            if (!shown.getBoolean(null) || !(rect.get(null) instanceof Rect2i r) || r.getWidth() <= 0 || r.getHeight() <= 0) {
                return -1;
            }
            boolean over = r.getX() < right && r.getX() + r.getWidth() > left && r.getY() < bottom && r.getY() + r.getHeight() > top;
            return over ? r.getY() + r.getHeight() : -1;
        } catch (ReflectiveOperationException | RuntimeException e) {
            shown = null;
            return -1;
        }
    }
}
