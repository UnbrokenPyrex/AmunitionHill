package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: you were just hit from (x, z). Drawn as a red mark around the crosshair. */
public record HitDirPacket(double x, double z) {
    public static void encode(HitDirPacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.z);
    }

    public static HitDirPacket decode(FriendlyByteBuf buf) {
        return new HitDirPacket(buf.readDouble(), buf.readDouble());
    }

    public static void handle(HitDirPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.client.combat.CombatHud.hit(msg.x, msg.z);
        }
        ctx.get().setPacketHandled(true);
    }
}
