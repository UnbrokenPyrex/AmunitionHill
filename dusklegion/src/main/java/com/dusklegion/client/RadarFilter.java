package com.dusklegion.client;

import net.minecraft.world.entity.Entity;

import java.util.Iterator;
import java.util.NoSuchElementException;

/** The entities a minimap radar may show: everything but shadows (yours and anyone else's). */
public final class RadarFilter {
    private static int logged;

    private RadarFilter() {
    }

    public static Iterable<Entity> wrap(Iterable<Entity> all) {
        if (logged == 0) {
            logged = 1;
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion: shadows are kept off the minimap radar");
        }
        return () -> new Iterator<>() {
            private final Iterator<Entity> it = all.iterator();
            private Entity next;

            @Override
            public boolean hasNext() {
                while (next == null && it.hasNext()) {
                    Entity e = it.next();
                    if (e != null && ClientState.shadowInfo(e.getId()) == null) {
                        next = e;
                    }
                }
                return next != null;
            }

            @Override
            public Entity next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                Entity e = next;
                next = null;
                return e;
            }
        };
    }
}
