package com.tacztycoon.network;

import com.tacztycoon.client.ClientData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the player's account and rank. */
public record BalanceSyncPacket(long balance, long lifetime, int rank, long nextThreshold, double saleMultiplier) {

    public static void encode(BalanceSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeLong(msg.balance);
        buf.writeLong(msg.lifetime);
        buf.writeVarInt(msg.rank);
        buf.writeLong(msg.nextThreshold);
        buf.writeDouble(msg.saleMultiplier);
    }

    public static BalanceSyncPacket decode(FriendlyByteBuf buf) {
        return new BalanceSyncPacket(buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readDouble());
    }

    public static void handle(BalanceSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            ClientData.setAccount(msg.balance, msg.lifetime, msg.rank, msg.nextThreshold, msg.saleMultiplier);
        }
    }
}
