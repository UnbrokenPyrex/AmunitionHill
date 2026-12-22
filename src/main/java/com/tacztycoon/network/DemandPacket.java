package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the guns in demand today and the extra paid for them. */
public record DemandPacket(List<String> guns, double bonus) {
    public static void encode(DemandPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.guns.size());
        for (String g : msg.guns) {
            buf.writeUtf(g);
        }
        buf.writeDouble(msg.bonus);
    }

    public static DemandPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<String> guns = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            guns.add(buf.readUtf());
        }
        return new DemandPacket(guns, buf.readDouble());
    }

    public static void handle(DemandPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.economy.MarketDemand.set(msg.guns, msg.bonus);
        }
        ctx.get().setPacketHandled(true);
    }
}
