package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Curios, read by reflection (nothing needed when it is not there): the items worn in its slots, such as a backpack on the
 * back (Sophisticated Backpacks puts one there).
 */
public final class CuriosCompat {
    private static boolean tried;
    private static Method getInventory;
    private static int warned;

    private CuriosCompat() {
    }

    private static boolean ready() {
        if (!tried) {
            tried = true;
            if (ModList.get().isLoaded("curios")) {
                try {
                    getInventory = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not reach Curios (worn backpacks will not feed guns): {}", e.toString());
                }
            }
        }
        return getInventory != null;
    }

    private static Object inventory(LivingEntity e) throws ReflectiveOperationException {
        Object r = getInventory.invoke(null, e);
        if (r instanceof LazyOptional<?> lo) {
            return lo.resolve().orElse(null);
        }
        if (r instanceof Optional<?> o) {
            return o.orElse(null);
        }
        return r;
    }

    /** Everything worn in Curios slots (empty when Curios is not there). */
    public static List<ItemStack> worn(LivingEntity e) {
        List<ItemStack> out = new ArrayList<>();
        if (!ready()) {
            return out;
        }
        try {
            Object inv = inventory(e);
            if (inv != null && inv.getClass().getMethod("getEquippedCurios").invoke(inv) instanceof IItemHandler h) {
                for (int i = 0; i < h.getSlots(); i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (!s.isEmpty()) {
                        out.add(s);
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            if (warned++ < 3) {
                TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not read Curios slots: {}", ex.toString());
            }
        }
        return out;
    }

    /** Puts a stack into the first slot of a Curios slot type (such as "back"); for tests and admins. */
    public static boolean wear(LivingEntity e, String slot, ItemStack stack) {
        if (!ready()) {
            return false;
        }
        try {
            Object inv = inventory(e);
            if (inv == null) {
                return false;
            }
            Object handler = inv.getClass().getMethod("getStacksHandler", String.class).invoke(inv, slot);
            if (handler instanceof Optional<?> o) {
                handler = o.orElse(null);
            }
            if (handler == null) {
                return false;
            }
            if (handler.getClass().getMethod("getStacks").invoke(handler) instanceof IItemHandlerModifiable stacks && stacks.getSlots() > 0
                    && stacks.getStackInSlot(0).isEmpty()) {
                stacks.setStackInSlot(0, stack);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not put {} in the Curios {} slot: {}", stack, slot, ex.toString());
        }
        return false;
    }
}
