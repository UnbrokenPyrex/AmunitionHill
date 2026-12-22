package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the daily quest's tasks (progress and goals), whether it is done, and ticks left. */
public record QuestPacket(boolean active, int[] progress, int[] goals, boolean done, int ticksLeft, int streak) {
    public static void encode(QuestPacket m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.active);
        buf.writeVarIntArray(m.progress);
        buf.writeVarIntArray(m.goals);
        buf.writeBoolean(m.done);
        buf.writeVarInt(Math.max(0, m.ticksLeft));
        buf.writeVarInt(m.streak);
    }

    public static QuestPacket decode(FriendlyByteBuf buf) {
        return new QuestPacket(buf.readBoolean(), buf.readVarIntArray(), buf.readVarIntArray(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(QuestPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.SystemWindows.quest(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
