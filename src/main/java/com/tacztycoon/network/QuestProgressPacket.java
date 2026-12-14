package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Server -> client: the player's quest progress (finished, claimed, and task progress of the open quests). */
public record QuestProgressPacket(List<String> done, List<String> claimed, Map<String, int[]> progress) {

    public int hash() {
        int h = new java.util.TreeSet<>(done).hashCode() * 31 + new java.util.TreeSet<>(claimed).hashCode();
        for (Map.Entry<String, int[]> e : progress.entrySet()) {
            h = h * 31 + e.getKey().hashCode() * 7 + Arrays.hashCode(e.getValue());
        }
        return h;
    }

    public static void encode(QuestProgressPacket msg, FriendlyByteBuf buf) {
        buf.writeCollection(msg.done, FriendlyByteBuf::writeUtf);
        buf.writeCollection(msg.claimed, FriendlyByteBuf::writeUtf);
        buf.writeVarInt(msg.progress.size());
        msg.progress.forEach((k, v) -> {
            buf.writeUtf(k);
            buf.writeVarIntArray(v);
        });
    }

    public static QuestProgressPacket decode(FriendlyByteBuf buf) {
        List<String> done = buf.readCollection(ArrayList::new, FriendlyByteBuf::readUtf);
        List<String> claimed = buf.readCollection(ArrayList::new, FriendlyByteBuf::readUtf);
        int n = buf.readVarInt();
        Map<String, int[]> progress = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            progress.put(buf.readUtf(), buf.readVarIntArray());
        }
        return new QuestProgressPacket(done, claimed, progress);
    }

    public static void handle(QuestProgressPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.quest.QuestClient.setProgress(msg));
        }
    }
}
