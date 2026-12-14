package com.tacztycoon.network;

import com.tacztycoon.client.ClientData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server -> client: the day whose night is the next horde night (-1 = none), which horde night that is and how many waves it
 * brings. The client works out the countdown, the red sky and the music from it and its own clock.
 */
public record HordeInfoPacket(long nextHordeDay, int hordeNumber, int waves) {

    public static void encode(HordeInfoPacket msg, FriendlyByteBuf buf) {
        buf.writeLong(msg.nextHordeDay);
        buf.writeVarInt(msg.hordeNumber);
        buf.writeVarInt(msg.waves);
    }

    public static HordeInfoPacket decode(FriendlyByteBuf buf) {
        return new HordeInfoPacket(buf.readLong(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(HordeInfoPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            ClientData.setHorde(msg.nextHordeDay, msg.hordeNumber, msg.waves);
        }
    }
}
