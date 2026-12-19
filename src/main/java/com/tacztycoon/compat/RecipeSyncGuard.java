package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.machine.MachineBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes sure every recipe the server sends to players can be read back by them.
 * <p>
 * When a player joins, the server writes the whole recipe list into one packet and the client reads it
 * back recipe by recipe. A single recipe the client cannot read (for example a Mekanism machine recipe
 * whose ingredient tag turned out empty: "ItemStackIngredients cannot be created using the empty
 * ingredient") throws the player out with "Connection Lost", and so does one that reads back a different
 * number of bytes than it wrote, because every recipe after it is then read from the wrong place.
 * <p>
 * After every data load this writes each recipe the way the server will and reads it back the way the
 * client will. Recipes that fail are left out (they could not have worked anyway) and named in the log,
 * so players can always join.
 */
public final class RecipeSyncGuard {
    private RecipeSyncGuard() {
    }

    public static void check(RecipeManager manager) {
        long start = System.nanoTime();
        List<Recipe<?>> keep = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (Recipe<?> recipe : manager.getRecipes()) {
            String problem = problem(recipe);
            if (problem == null) {
                keep.add(recipe);
            } else {
                dropped.add(recipe.getId() + " (" + problem + ")");
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        if (dropped.isEmpty()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: all {} recipes can be sent to players ({} ms)", keep.size(), ms);
            return;
        }
        manager.replaceRecipes(keep);
        MachineBlockEntity.clearCaches();
        TaczTycoon.LOGGER.warn("TaCZ Tycoon: left out {} recipe(s) that players could not read (they would be thrown out with "
                + "\"Connection Lost\" when joining): {}", dropped.size(), dropped);
    }

    /** Why players could not read this recipe, or null if they can. */
    @Nullable
    @SuppressWarnings("unchecked")
    private static String problem(Recipe<?> recipe) {
        RecipeSerializer<Recipe<?>> serializer = (RecipeSerializer<Recipe<?>>) recipe.getSerializer();
        if (serializer == null) {
            return "no serializer";
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            try {
                serializer.toNetwork(buf, recipe);
            } catch (RuntimeException e) {
                // filled in later by its mod (Immersive Engineering's arc recycling list is built after loading):
                // it cannot be tried now, so leave it alone
                return null;
            }
            int written = buf.readableBytes();
            try {
                if (serializer.fromNetwork(recipe.getId(), buf) == null) {
                    return "reads back as nothing";
                }
            } catch (RuntimeException e) {
                return describe(e);
            } catch (LinkageError e) {
                // the reader needs client-only code: it cannot be tried here, so trust it
                return null;
            }
            if (buf.readableBytes() != 0) {
                return "reads " + (written - buf.readableBytes()) + " of the " + written + " bytes it writes";
            }
            return null;
        } finally {
            buf.release();
        }
    }

    private static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        return root.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
    }
}
