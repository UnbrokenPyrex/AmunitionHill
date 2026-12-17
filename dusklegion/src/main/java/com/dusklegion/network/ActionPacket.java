package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Client -> server: spend a stat point, or summon / dismiss / release a shadow (or all of them). */
public record ActionPacket(int action, int stat, UUID record) {
    public static final int SPEND = 0, SUMMON = 1, DISMISS = 2, RELEASE = 3, SUMMON_ALL = 4, DISMISS_ALL = 5, TOGGLE_ALL = 6, OPEN = 7;
    public static final UUID NONE = new UUID(0L, 0L);

    public static void encode(ActionPacket m, FriendlyByteBuf b) {
        b.writeByte(m.action);
        b.writeByte(m.stat);
        b.writeUUID(m.record);
    }

    public static ActionPacket decode(FriendlyByteBuf b) {
        return new ActionPacket(b.readByte(), b.readByte(), b.readUUID());
    }

    public static void handle(ActionPacket m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) {
            com.dusklegion.shadow.Legion.action(p, m);
        }
        ctx.get().setPacketHandled(true);
    }
}
