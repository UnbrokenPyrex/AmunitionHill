package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server -> client moments the HUD shows: a level gained, a bind starting, succeeding or failing, a shadow's rank-up.
 * kind: LEVEL (a = level, b = points), UNLOCK, BIND_START (a = echo id, b = ticks, f = chance), BIND_DONE (a = echo id,
 * text = shadow name), BIND_FAIL (a = echo id), DENIED (text = reason key), RANK (a = rank, text = name), FORMED (text = name),
 * CAST (a = ability, b = slot, f = cooldown ticks), CAST_DENIED (a = slot, b = number, text = reason), ABILITY (a = ability unlocked), WHISPER (text = key and arguments
 * split by \u0001; an argument starting with # is a translation key).
 */
public record EventPacket(int kind, int a, int b, float f, String text) {
    public static final int LEVEL = 0, UNLOCK = 1, BIND_START = 2, BIND_DONE = 3, BIND_FAIL = 4, DENIED = 5, RANK = 6, FORMED = 7,
            CAST = 8, CAST_DENIED = 9, ABILITY = 10, WHISPER = 11, GATE_OPEN = 12,
            GATE_ENTER = 13, GATE_CLEAR = 14;

    public static void encode(EventPacket m, FriendlyByteBuf buf) {
        buf.writeByte(m.kind);
        buf.writeVarInt(m.a);
        buf.writeVarInt(m.b);
        buf.writeFloat(m.f);
        buf.writeUtf(m.text, 512);
    }

    public static EventPacket decode(FriendlyByteBuf buf) {
        return new EventPacket(buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readUtf(512));
    }

    public static void handle(EventPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.event(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
