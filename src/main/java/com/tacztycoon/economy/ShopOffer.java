package com.tacztycoon.economy;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** One thing the Shopkeeper sells: a stack, its price, the rank needed and a category tab. */
public record ShopOffer(ItemStack stack, long priceCents, int minRank, String category) {

    public void write(FriendlyByteBuf buf) {
        buf.writeItem(stack);
        buf.writeVarLong(priceCents);
        buf.writeVarInt(minRank);
        buf.writeUtf(category, 64);
    }

    public static ShopOffer read(FriendlyByteBuf buf) {
        return new ShopOffer(buf.readItem(), buf.readVarLong(), buf.readVarInt(), buf.readUtf(64));
    }

    public static void writeList(FriendlyByteBuf buf, List<ShopOffer> offers) {
        buf.writeVarInt(offers.size());
        for (ShopOffer offer : offers) {
            offer.write(buf);
        }
    }

    public static List<ShopOffer> readList(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<ShopOffer> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(read(buf));
        }
        return list;
    }
}
