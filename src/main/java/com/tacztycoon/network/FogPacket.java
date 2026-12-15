package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: whether a Dead Fog is down. */
public record FogPacket(boolean on) {
    public static void encode(FogPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.on);
    }

    public static FogPacket decode(FriendlyByteBuf buf) {
        return new FogPacket(buf.readBoolean());
    }

    public static void handle(FogPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.client.nightops.NightOpsClient.fog = msg.on;
        }
        ctx.get().setPacketHandled(true);
    }
}
