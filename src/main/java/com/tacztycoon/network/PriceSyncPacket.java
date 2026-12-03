package com.tacztycoon.network;

import com.tacztycoon.client.ClientData;
import com.tacztycoon.economy.PriceEntry;
import com.tacztycoon.economy.PriceTable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the full sell-price table, sent on login and after /reload. */
public record PriceSyncPacket(List<PriceEntry> entries) {

    public static PriceSyncPacket fromServer() {
        return new PriceSyncPacket(PriceTable.server().entries());
    }

    public static void encode(PriceSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entries.size());
        for (PriceEntry entry : msg.entries) {
            entry.write(buf);
        }
    }

    public static PriceSyncPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<PriceEntry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            PriceEntry entry = PriceEntry.read(buf);
            if (entry != null) {
                list.add(entry);
            }
        }
        return new PriceSyncPacket(list);
    }

    public static void handle(PriceSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            ClientData.setPrices(new PriceTable(msg.entries));
        }
    }
}
