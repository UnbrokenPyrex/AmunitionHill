package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server -> client: a warning painted on the ground where an attack will land (see {@link com.dusklegion.boss.Telegraph}).
 * {@code a} and {@code b} mean different things per shape: a circle's radius; a cone's radius and half-angle; a line's
 * length and width; a ring's start and end radius (it travels); a donut's inner and outer radius.
 */
public record TelegraphPacket(int shape, double x, double y, double z, float a, float b, float yaw, int duration, int color) {
    public static void encode(TelegraphPacket m, FriendlyByteBuf buf) {
        buf.writeByte(m.shape);
        buf.writeDouble(m.x);
        buf.writeDouble(m.y);
        buf.writeDouble(m.z);
        buf.writeFloat(m.a);
        buf.writeFloat(m.b);
        buf.writeFloat(m.yaw);
        buf.writeVarInt(m.duration);
        buf.writeInt(m.color);
    }

    public static TelegraphPacket decode(FriendlyByteBuf buf) {
        return new TelegraphPacket(buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readVarInt(), buf.readInt());
    }

    public static void handle(TelegraphPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.Telegraphs.add(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
