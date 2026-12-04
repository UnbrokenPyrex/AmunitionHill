package com.tacztycoon.compat;

import com.tacztycoon.TaczTycoon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Soft link to the TaCZ API, by reflection, so this mod has no compile dependency on TaCZ and works with
 * every TaCZ release from 1.1.4 on. Answers "does this gun / ammo / attachment exist in the installed
 * TaCZ and gun packs?" and "which ammo does this gun use?".
 */
public final class TaczCompat {
    public static final String GUN = "gun";
    public static final String AMMO = "ammo";
    public static final String ATTACHMENT = "attachment";

    private static Method gunIndex;
    private static Method ammoIndex;
    private static Method attachmentIndex;
    private static Method allGuns;
    private static Method allAmmo;
    private static Method allAttachments;
    private static Method clientGunIndex;
    private static Class<?> gunInterface;
    private static boolean resolved;

    private TaczCompat() {
    }

    private static synchronized void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            gunIndex = api.getMethod("getCommonGunIndex", ResourceLocation.class);
            ammoIndex = api.getMethod("getCommonAmmoIndex", ResourceLocation.class);
            attachmentIndex = api.getMethod("getCommonAttachmentIndex", ResourceLocation.class);
            allGuns = api.getMethod("getAllCommonGunIndex");
            allAmmo = api.getMethod("getAllCommonAmmoIndex");
            allAttachments = api.getMethod("getAllCommonAttachmentIndex");
            try {
                clientGunIndex = api.getMethod("getClientGunIndex", ResourceLocation.class);
            } catch (NoSuchMethodException ignored) {
                // server-only build
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            TaczTycoon.LOGGER.warn("TaCZ API not found, skipping gun id checks: {}", e.toString());
        }
        try {
            gunInterface = Class.forName("com.tacz.guns.api.item.IGun");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // fall back to the item id
        }
    }

    public static boolean available() {
        resolve();
        return gunIndex != null && allGuns != null;
    }

    private static Optional<?> lookup(Method m, ResourceLocation id) {
        if (m == null) {
            return Optional.empty();
        }
        try {
            Object result = m.invoke(null, id);
            return result instanceof Optional<?> opt ? opt : Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static boolean present(Method m, ResourceLocation id) {
        resolve();
        if (m == null) {
            return true;
        }
        return lookup(m, id).isPresent();
    }

    public static boolean gunExists(ResourceLocation id) {
        resolve();
        return present(gunIndex, id);
    }

    @SuppressWarnings("unchecked")
    private static Set<ResourceLocation> ids(Method m) {
        resolve();
        if (m == null) {
            return Collections.emptySet();
        }
        try {
            Object result = m.invoke(null);
            Set<ResourceLocation> out = new HashSet<>();
            if (result instanceof Set<?> set) {
                for (Object e : set) {
                    if (e instanceof Map.Entry<?, ?> entry && entry.getKey() instanceof ResourceLocation rl) {
                        out.add(rl);
                    }
                }
            }
            return out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Collections.emptySet();
        }
    }

    public static Set<ResourceLocation> gunIds() {
        return ids(allGuns);
    }

    public static Set<ResourceLocation> ammoIds() {
        return ids(allAmmo);
    }

    public static Set<ResourceLocation> attachmentIds() {
        return ids(allAttachments);
    }

    /** TaCZ's GunData for a gun id (via reflection), or null. */
    @Nullable
    public static Object gunData(ResourceLocation gunId) {
        resolve();
        Optional<?> idx = lookup(gunIndex, gunId);
        if (idx.isEmpty()) {
            return null;
        }
        try {
            return idx.get().getClass().getMethod("getGunData").invoke(idx.get());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * The translation key TaCZ names a gun, ammo or attachment with (from its index, e.g. "tacz.gun.ak47.name"), so the
     * server can send names the client can show. Null for anything else.
     */
    @Nullable
    public static String nameKey(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return null;
        }
        resolve();
        Method m;
        String key;
        if (tag.contains("GunId")) {
            m = gunIndex;
            key = tag.getString("GunId");
        } else if (tag.contains("AmmoId")) {
            m = ammoIndex;
            key = tag.getString("AmmoId");
        } else if (tag.contains("AttachmentId")) {
            m = attachmentIndex;
            key = tag.getString("AttachmentId");
        } else {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(key);
        if (id == null || m == null) {
            return null;
        }
        Optional<?> idx = lookup(m, id);
        if (idx.isEmpty()) {
            return null;
        }
        try {
            Object pojo = idx.get().getClass().getMethod("getPojo").invoke(idx.get());
            Object name = pojo.getClass().getMethod("getName").invoke(pojo);
            return name instanceof String s && !s.isEmpty() ? s : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** A name for chat that the client shows correctly (TaCZ items are named client-side), hover shows the item. */
    public static net.minecraft.network.chat.Component chatName(ItemStack stack) {
        String key = nameKey(stack);
        net.minecraft.network.chat.MutableComponent name = key != null
                ? net.minecraft.network.chat.Component.translatable(key) : stack.getHoverName().copy();
        ItemStack shown = stack.copyWithCount(1);
        return net.minecraft.network.chat.Component.literal("[").append(name).append("]").withStyle(st -> st
                .withColor(stack.getRarity().color)
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_ITEM,
                        new net.minecraft.network.chat.HoverEvent.ItemStackInfo(shown))));
    }

    /** The ammo id a gun fires, or null if unknown. */
    @Nullable
    public static ResourceLocation ammoOf(ResourceLocation gunId) {
        resolve();
        Optional<?> idx = lookup(gunIndex, gunId);
        if (idx.isEmpty()) {
            return null;
        }
        try {
            Object data = idx.get().getClass().getMethod("getGunData").invoke(idx.get());
            Object ammo = data.getClass().getMethod("getAmmoId").invoke(data);
            return ammo instanceof ResourceLocation rl ? rl : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Client only: is the gun in the client-side index (used to hide blueprints of guns that are not installed). */
    public static boolean clientGunExists(ResourceLocation id) {
        resolve();
        if (clientGunIndex == null) {
            return true;
        }
        try {
            Object result = clientGunIndex.invoke(null, id);
            return !(result instanceof Optional<?> opt) || opt.isPresent();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    public static boolean isGun(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return isGun(stack.getItem());
    }

    public static boolean isGun(Item item) {
        resolve();
        if (gunInterface != null) {
            return gunInterface.isInstance(item);
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key != null && "tacz".equals(key.getNamespace()) && key.getPath().contains("gun") && !key.getPath().contains("table");
    }

    @Nullable
    public static ResourceLocation gunId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("GunId")) {
            return null;
        }
        return ResourceLocation.tryParse(tag.getString("GunId"));
    }

    /**
     * A key that identifies what a stack "is" for coverage: "gun:ns:id", "ammo:ns:id", "attachment:ns:id",
     * or "item:ns:id" for anything else.
     */
    public static String contentKey(ItemStack stack) {
        ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            if (tag.contains("GunId")) {
                return GUN + ":" + tag.getString("GunId");
            }
            if (tag.contains("AmmoId")) {
                return AMMO + ":" + tag.getString("AmmoId");
            }
            if (tag.contains("AttachmentId")) {
                return ATTACHMENT + ":" + tag.getString("AttachmentId");
            }
        }
        return "item:" + item;
    }

    /**
     * @return a "kind:id" string if the stack refers to a TaCZ gun / ammo / attachment that is not installed,
     *         or is a Tycoon blueprint of such a gun; null when everything it refers to exists.
     */
    @Nullable
    public static String missing(ItemStack stack) {
        resolve();
        if (stack.isEmpty() || gunIndex == null) {
            return null;
        }
        ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        CompoundTag tag = stack.getTag();
        if (item == null || tag == null) {
            return null;
        }
        if (TaczTycoon.MODID.equals(item.getNamespace()) && "blueprint".equals(item.getPath()) && tag.contains("Gun")) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("Gun"));
            return id != null && present(gunIndex, id) ? null : "blueprint:" + tag.getString("Gun");
        }
        if (tag.contains("StoredEnchantments") || tag.contains("Enchantments")) {
            return null;
        }
        String[][] keys = {{"GunId", GUN}, {"AmmoId", AMMO}, {"AttachmentId", ATTACHMENT}};
        for (String[] k : keys) {
            if (tag.contains(k[0])) {
                ResourceLocation id = ResourceLocation.tryParse(tag.getString(k[0]));
                if (id == null) {
                    return k[1] + ":" + tag.getString(k[0]);
                }
                Method m = k[1].equals(GUN) ? gunIndex : k[1].equals(AMMO) ? ammoIndex : attachmentIndex;
                return present(m, id) ? null : k[1] + ":" + id;
            }
        }
        return null;
    }

    public static boolean isAvailable(ItemStack stack) {
        return missing(stack) == null;
    }

    /** Logged once the server is up: verifies that every Tycoon recipe and shop offer points at installed content. */
    public static void logStatus(net.minecraft.server.MinecraftServer server) {
        if (!available()) {
            return;
        }
        int checked = 0;
        java.util.TreeSet<String> missing = new java.util.TreeSet<>();
        for (net.minecraft.world.item.crafting.Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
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
        int shown = com.tacztycoon.economy.ShopRegistry.INSTANCE.offers().size();
        int all = com.tacztycoon.economy.ShopRegistry.INSTANCE.allOffers().size();
        checked += shown;
        if (missing.isEmpty()) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon content check: {} recipe/shop outputs verified, all TaCZ ids present ({} shop offers hidden for content this TaCZ version lacks)",
                    checked, all - shown);
        } else {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon content check: {} outputs, {} missing TaCZ ids: {}", checked, missing.size(), missing);
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon coverage at startup: {}", RecipePruner.lastReport());
    }
}
