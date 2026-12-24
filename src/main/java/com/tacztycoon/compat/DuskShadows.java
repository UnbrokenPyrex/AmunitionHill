package com.tacztycoon.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Dusk Legion's shadows, as this mod sees them (server side, by the tag Dusk Legion puts on them; nothing needed when Dusk
 * Legion is not there). A shadow may be a bound zombie or armed undead, so it is an {@link Enemy} by type: everything
 * here that picks out hostiles for the player's own gear (mines, claymores, wire, strikes, spotlights, gun elements)
 * asks {@link #hostile} so it never turns on the player's own legion.
 */
public final class DuskShadows {
    public static final String KEY = "dusklegion_shadow";

    private DuskShadows() {
    }

    public static boolean is(@Nullable Entity e) {
        return e != null && e.getPersistentData().contains(KEY);
    }

    /** Whose shadow it is (null if it is not one). */
    @Nullable
    public static UUID owner(@Nullable Entity e) {
        if (!is(e)) {
            return null;
        }
        CompoundTag t = e.getPersistentData().getCompound(KEY);
        return t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }

    /** Is this one of the given player's shadows (or one of the same caller's, if {@code of} is itself a shadow)? */
    public static boolean ownedBy(@Nullable Entity e, @Nullable Entity of) {
        UUID o = owner(e);
        if (o == null || of == null) {
            return false;
        }
        return o.equals(of instanceof Player ? of.getUUID() : owner(of));
    }

    /** A hostile for the player's gear to go for: an enemy that is not a player and not anyone's shadow. */
    public static boolean hostile(@Nullable Entity e) {
        return e instanceof Enemy && !(e instanceof Player) && !is(e);
    }
}
