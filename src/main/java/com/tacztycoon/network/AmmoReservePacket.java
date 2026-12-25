package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: how many rounds for the gun in hand are in the backpacks and pouches carried, and their kind (the HUD adds them, and TaCZ may start a reload from them). */
public record AmmoReservePacket(int rounds, String ammo) {
    public static void encode(AmmoReservePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.rounds);
        buf.writeUtf(msg.ammo == null ? "" : msg.ammo, 256);
    }

    public static AmmoReservePacket decode(FriendlyByteBuf buf) {
        int rounds = buf.readVarInt();
        return new AmmoReservePacket(rounds, buf.readUtf(256));
    }

    public static void handle(AmmoReservePacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.combat.ReserveInvWrapper.setClient(msg.rounds, msg.ammo);
            com.tacztycoon.client.combat.AmmoReserveHud.set(msg.rounds);
        }
        ctx.get().setPacketHandled(true);
    }
}
