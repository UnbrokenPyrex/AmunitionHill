package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server -> client: a System window (the blue notices of the climb). {@code a}, {@code b} and {@code n} mean what the
 * kind says: LEVEL_UP (n level, a points); SKILL (a ability id); RANK (n hunter rank); QUEST_NEW / QUEST_DONE /
 * QUEST_FAILED (a, b: details); BOSS (a its name, b its gate's key, n tier); BOSS_RAGE (a name, n phase); PENALTY; NOTE
 * (a translation key, b one argument).
 */
public record SystemPacket(int kind, String a, String b, int n) {
    public static final int LEVEL_UP = 0, SKILL = 1, RANK = 2, QUEST_NEW = 3, QUEST_DONE = 4, QUEST_FAILED = 5, BOSS = 6, BOSS_RAGE = 7,
            PENALTY = 8, NOTE = 9, GATE = 10, GIFT = 11, BOND = 12, HORDE = 13, WARN = 14, RECORD = 15, QUEST_ALL = 16;

    public static void encode(SystemPacket m, FriendlyByteBuf buf) {
        buf.writeByte(m.kind);
        buf.writeUtf(m.a);
        buf.writeUtf(m.b);
        buf.writeVarInt(m.n);
    }

    public static SystemPacket decode(FriendlyByteBuf buf) {
        return new SystemPacket(buf.readByte(), buf.readUtf(), buf.readUtf(), buf.readVarInt());
    }

    public static void handle(SystemPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.SystemWindows.push(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
