package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: show a teammate's ping. kind: 0 = a spot, 1 = an enemy, 2 = something else (a crate, a vehicle). */
public record PingShowPacket(String name, double x, double y, double z, int entity, int kind) {
    public static void encode(PingShowPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.name, 64);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeVarInt(msg.entity + 1);
        buf.writeByte(msg.kind);
    }

    public static PingShowPacket decode(FriendlyByteBuf buf) {
        return new PingShowPacket(buf.readUtf(64), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt() - 1,
                buf.readByte());
    }

    public static void handle(PingShowPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.client.combat.CombatHud.ping(msg);
        }
        ctx.get().setPacketHandled(true);
    }
}
