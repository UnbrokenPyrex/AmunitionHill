package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: start binding the echo with this entity id, or stop (key released). */
public record BindPacket(int echo, boolean start) {
    public static void encode(BindPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.echo);
        b.writeBoolean(m.start);
    }

    public static BindPacket decode(FriendlyByteBuf b) {
        return new BindPacket(b.readVarInt(), b.readBoolean());
    }

    public static void handle(BindPacket m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) {
            if (m.start) {
                com.dusklegion.echo.Binding.start(p, m.echo);
            } else {
                com.dusklegion.echo.Binding.cancel(p);
            }
        }
        ctx.get().setPacketHandled(true);
    }
}
