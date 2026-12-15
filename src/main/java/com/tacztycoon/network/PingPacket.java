package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the player pinged this spot (or this entity, when entity >= 0). */
public record PingPacket(double x, double y, double z, int entity) {
    public static void encode(PingPacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeVarInt(msg.entity + 1);
    }

    public static PingPacket decode(FriendlyByteBuf buf) {
        return new PingPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt() - 1);
    }

    public static void handle(PingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null) {
            com.tacztycoon.combat.Pings.ping(player, msg.x, msg.y, msg.z, msg.entity);
        }
        ctx.get().setPacketHandled(true);
    }
}
