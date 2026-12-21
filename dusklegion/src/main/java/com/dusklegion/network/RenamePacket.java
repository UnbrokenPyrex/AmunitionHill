package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Client -> server: give one of your shadows a new name. */
public record RenamePacket(UUID record, String name) {
    public static void encode(RenamePacket m, FriendlyByteBuf b) {
        b.writeUUID(m.record);
        b.writeUtf(m.name, 32);
    }

    public static RenamePacket decode(FriendlyByteBuf b) {
        return new RenamePacket(b.readUUID(), b.readUtf(32));
    }

    public static void handle(RenamePacket m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) {
            com.dusklegion.shadow.Legion.rename(p, m.record, m.name);
        }
        ctx.get().setPacketHandled(true);
    }
}
