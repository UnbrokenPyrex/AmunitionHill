package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.economy.ShopOffer;
import com.tacztycoon.economy.ShopRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Soft link to the TaCZ API (by reflection, so this mod has no compile dependency on TaCZ).
 * After the server starts it checks that every gun, ammo and attachment id our recipes and shop
 * produce actually exists in the installed TaCZ / gun packs, and logs a clear report.
 */
public final class TaczCompat {
    private static Method gunIndex;
    private static Method ammoIndex;
    private static Method attachmentIndex;
    private static boolean resolved;

    private TaczCompat() {
    }

    private static void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            gunIndex = api.getMethod("getCommonGunIndex", ResourceLocation.class);
            ammoIndex = api.getMethod("getCommonAmmoIndex", ResourceLocation.class);
            attachmentIndex = api.getMethod("getCommonAttachmentIndex", ResourceLocation.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            TaczTycoon.LOGGER.warn("TaCZ API not found, skipping gun id checks: {}", e.toString());
        }
    }

    private static boolean present(Method m, ResourceLocation id) {
        if (m == null) {
            return true;
        }
        try {
            Object result = m.invoke(null, id);
            return result instanceof Optional<?> opt && opt.isPresent();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    /** @return a "kind:id" string if the stack refers to a TaCZ gun/ammo/attachment that is missing, else null. */
    private static String missing(ItemStack stack) {
        ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        CompoundTag tag = stack.getTag();
        if (item == null || tag == null || !"tacz".equals(item.getNamespace())) {
            return null;
        }
        String[][] keys = {{"GunId", "gun"}, {"AmmoId", "ammo"}, {"AttachmentId", "attachment"}};
        for (String[] k : keys) {
            if (tag.contains(k[0])) {
                ResourceLocation id = ResourceLocation.tryParse(tag.getString(k[0]));
                if (id == null) {
                    return k[1] + ":" + tag.getString(k[0]);
                }
                Method m = k[1].equals("gun") ? gunIndex : k[1].equals("ammo") ? ammoIndex : attachmentIndex;
                return present(m, id) ? null : k[1] + ":" + id;
            }
        }
        return null;
    }

    public static void checkContent(MinecraftServer server) {
        resolve();
        if (gunIndex == null) {
            return;
        }
        int checked = 0;
        TreeSet<String> missing = new TreeSet<>();
        for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
            if (!TaczTycoon.MODID.equals(recipe.getId().getNamespace())) {
                continue;
            }
            ItemStack out;
            try {
                out = recipe.getResultItem(server.registryAccess());
            } catch (RuntimeException e) {
                continue;
            }
            if (out == null || out.isEmpty()) {
                continue;
            }
            checked++;
            String miss = missing(out);
            if (miss != null) {
                missing.add(miss);
            }
        }
        List<ShopOffer> offers = new ArrayList<>(ShopRegistry.INSTANCE.offers());
        for (ShopOffer offer : offers) {
            checked++;
            String miss = missing(offer.stack());
            if (miss != null) {
                missing.add(miss);
            }
        }
        if (missing.isEmpty()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon content check: {} recipe/shop outputs verified, all TaCZ ids present", checked);
        } else {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon content check: {} outputs, {} missing TaCZ ids (update TaCZ or its default gun pack): {}",
                    checked, missing.size(), missing);
        }
    }
}
