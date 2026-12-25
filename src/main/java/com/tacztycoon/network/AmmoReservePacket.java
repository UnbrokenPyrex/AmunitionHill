package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: how many rounds for the gun in hand are in the backpacks and pouches carried (the HUD adds them). */
public record AmmoReservePacket(int rounds) {
    public static void encode(AmmoReservePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.rounds);
    }

    public static AmmoReservePacket decode(FriendlyByteBuf buf) {
        return new AmmoReservePacket(buf.readVarInt());
    }

    public static void handle(AmmoReservePacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.client.combat.AmmoReserveHud.set(msg.rounds);
        }
        ctx.get().setPacketHandled(true);
    }
}
