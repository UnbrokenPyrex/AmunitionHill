package com.tacztycoon.network;

import com.tacztycoon.vehicle.VehicleEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A vehicle crew member's buttons: bit 0 primary fire, bit 1 secondary fire, bit 2 switch seat. */
public record VehicleControlPacket(int buttons) {
    public static void encode(VehicleControlPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.buttons);
    }

    public static VehicleControlPacket decode(FriendlyByteBuf buf) {
        return new VehicleControlPacket(buf.readByte());
    }

    public static void handle(VehicleControlPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null && p.getVehicle() instanceof VehicleEntity v) {
            v.setButtons(p, msg.buttons);
        }
        ctx.get().setPacketHandled(true);
    }
}
