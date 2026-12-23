package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Client -> server: spend a stat point, summon / dismiss / release a shadow (or all of them), use an ability (CAST: stat = slot),
 * or set one into the bar (EQUIP: stat = slot + 4 * (ability index + 1), 0 above the slot = clear it); STANCE (stat = stance,
 * 100 = next, 101 = previous); GIFT (use a shadow's gift from the Legion screen); RISE (call a sunk shadow up beside you).
 */
public record ActionPacket(int action, int stat, UUID record) {
    public static final int SPEND = 0, SUMMON = 1, DISMISS = 2, RELEASE = 3, SUMMON_ALL = 4, DISMISS_ALL = 5, TOGGLE_ALL = 6, OPEN = 7,
            CAST = 8, EQUIP = 9, STANCE = 10, GIFT = 11, RISE = 12, DASH = 13, CALLING = 14, CALLING_KIND = 15, ARM = 16;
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
