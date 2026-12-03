package com.tacztycoon.gunmod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tinkered gun parts: a gun has three part slots (barrel, receiver, trigger). Each installed part is made of a
 * Tinkers' Construct metal and gives that metal's trait; two or three parts of the same metal raise the trait level.
 * Stored on the gun as {@code TycoonParts: {barrel: "cobalt", receiver: "manyullyn", trigger: "cobalt"}}.
 */
public final class GunParts {
    public static final String TAG = "TycoonParts";
    public static final List<String> SLOTS = List.of("barrel", "receiver", "trigger");
    public static final List<String> MATERIALS = List.of("cobalt", "manyullyn", "hepatizon", "queens_slime", "slimesteel",
            "pig_iron", "rose_gold", "amethyst_bronze", "netherite", "chlorophyte");

    private GunParts() {
    }

    public static boolean hasParts(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        return tag != null && tag.contains(TAG) && !tag.getCompound(TAG).isEmpty();
    }

    @Nullable
    public static String installed(ItemStack gun, String slot) {
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains(TAG)) {
            return null;
        }
        String mat = tag.getCompound(TAG).getString(slot);
        return MATERIALS.contains(mat) ? mat : null;
    }

    /** Trait levels by material, in slot order. */
    public static Map<String, Integer> levels(ItemStack gun) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (!hasParts(gun)) {
            return out;
        }
        for (String slot : SLOTS) {
            String mat = installed(gun, slot);
            if (mat != null) {
                out.merge(mat, 1, Integer::sum);
            }
        }
        return out;
    }

    public static int level(Map<String, Integer> levels, String material) {
        return levels.getOrDefault(material, 0);
    }

    /** A copy of the gun with the part fitted (replacing whatever was in that slot). */
    public static ItemStack install(ItemStack gun, String slot, String material) {
        ItemStack out = gun.copy();
        out.getOrCreateTagElement(TAG).putString(slot, material);
        return out;
    }
}
