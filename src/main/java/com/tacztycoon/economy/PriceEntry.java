package com.tacztycoon.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/**
 * Price for one item, optionally narrowed by an NBT pattern (e.g. {GunId:"tacz:ak47"}).
 * The pattern is a partial match: every key in it must be present in the stack's tag.
 */
public record PriceEntry(Item item, @Nullable CompoundTag nbt, long cents) {

    public boolean matches(ItemStack stack) {
        if (!stack.is(item)) {
            return false;
        }
        return nbt == null || NbtUtils.compareNbt(nbt, stack.getTag(), true);
    }

    public int specificity() {
        return nbt == null ? 0 : nbt.size();
    }

    public void write(FriendlyByteBuf buf) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        buf.writeResourceLocation(key == null ? new ResourceLocation("minecraft", "air") : key);
        buf.writeNbt(nbt);
        buf.writeVarLong(cents);
    }

    @Nullable
    public static PriceEntry read(FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        CompoundTag tag = buf.readNbt();
        long cents = buf.readVarLong();
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) {
            return null;
        }
        return new PriceEntry(item, tag, cents);
    }
}
