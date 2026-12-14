package com.tacztycoon.network;

import com.tacztycoon.quest.QuestManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: tick a checkbox, claim a quest's rewards, or claim them all. */
public record QuestActionPacket(int action, String quest, int task) {

    public static void encode(QuestActionPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
        buf.writeUtf(msg.quest, 256);
        buf.writeVarInt(msg.task);
    }

    public static QuestActionPacket decode(FriendlyByteBuf buf) {
        return new QuestActionPacket(buf.readVarInt(), buf.readUtf(256), buf.readVarInt());
    }

    public static void handle(QuestActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null) {
            QuestManager.action(player, msg.action, msg.quest, msg.task);
        }
    }
}
