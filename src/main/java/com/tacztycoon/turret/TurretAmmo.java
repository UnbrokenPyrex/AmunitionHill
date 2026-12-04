package com.tacztycoon.turret;

import com.tacztycoon.compat.TaczCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/** TaCZ ammunition in a turret's magazine slots: loose rounds (tacz:ammo) and filled ammo boxes (tacz:ammo_box). */
public final class TurretAmmo {
    private TurretAmmo() {
    }

    private static boolean is(ItemStack stack, String path) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && "tacz".equals(id.getNamespace()) && path.equals(id.getPath());
    }

    public static boolean isRounds(ItemStack stack) {
        return is(stack, "ammo") && stack.hasTag() && stack.getTag().contains("AmmoId");
    }

    public static boolean isBox(ItemStack stack) {
        return is(stack, "ammo_box");
    }

    /** Anything a turret takes as ammunition. */
    public static boolean isAmmo(ItemStack stack) {
        return isRounds(stack) || isBox(stack);
    }

    @Nullable
    public static ResourceLocation ammoId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains("AmmoId") ? null : ResourceLocation.tryParse(tag.getString("AmmoId"));
    }

    private static boolean creativeBox(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && (tag.getBoolean("Creative") || tag.getBoolean("AllTypeCreative"));
    }

    /** Does this stack feed a gun that fires {@code wanted} (null: any ammo is fine)? */
    public static boolean fits(ItemStack stack, @Nullable ResourceLocation wanted) {
        if (!isAmmo(stack)) {
            return false;
        }
        if (wanted == null) {
            return true;
        }
        if (isBox(stack) && stack.hasTag() && stack.getTag().getBoolean("AllTypeCreative")) {
            return true;
        }
        return wanted.equals(ammoId(stack));
    }

    @Nullable
    public static ResourceLocation ammoFor(ItemStack gun) {
        ResourceLocation gunId = TaczCompat.gunId(gun);
        return gunId == null ? null : TaczCompat.ammoOf(gunId);
    }

    /** Rounds available in slots [from, to) for this ammo type. */
    public static int count(IItemHandlerModifiable items, int from, int to, @Nullable ResourceLocation wanted) {
        int n = 0;
        for (int i = from; i < to; i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!fits(s, wanted)) {
                continue;
            }
            if (isRounds(s)) {
                n += s.getCount();
            } else if (creativeBox(s)) {
                return Integer.MAX_VALUE / 2;
            } else if (s.hasTag()) {
                n += s.getTag().getInt("AmmoCount") * s.getCount();
            }
        }
        return n;
    }

    /** Takes up to {@code max} rounds out of the slots; returns how many it took. */
    public static int take(IItemHandlerModifiable items, int from, int to, @Nullable ResourceLocation wanted, int max) {
        int taken = 0;
        for (int i = from; i < to && taken < max; i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!fits(s, wanted)) {
                continue;
            }
            if (isRounds(s)) {
                int n = Math.min(max - taken, s.getCount());
                items.setStackInSlot(i, s.copyWithCount(s.getCount() - n));
                taken += n;
            } else if (creativeBox(s)) {
                return max;
            } else if (s.hasTag() && s.getCount() == 1) {
                int inBox = s.getTag().getInt("AmmoCount");
                int n = Math.min(max - taken, inBox);
                if (n > 0) {
                    ItemStack box = s.copy();
                    box.getOrCreateTag().putInt("AmmoCount", inBox - n);
                    items.setStackInSlot(i, box);
                    taken += n;
                }
            }
        }
        return taken;
    }
}
