package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: today's daily quests (each with its progress and reward), ticks until new ones, full days done. */
public record QuestPacket(boolean active, List<Entry> quests, int ticksLeft, int days, boolean allDone) {

    /** One quest: id, category, progress, done, its slot (1 to 3 stars), experience, reward item, count, sigil tier, cash, its argument. */
    public record Entry(String id, String cat, int have, int need, boolean done, int stars, long xp, String item, int count, int tier,
                        int cash, String arg) {
    }

    public static void encode(QuestPacket m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.active);
        buf.writeVarInt(m.quests.size());
        for (Entry e : m.quests) {
            buf.writeUtf(e.id);
            buf.writeUtf(e.cat);
            buf.writeVarInt(e.have);
            buf.writeVarInt(e.need);
            buf.writeBoolean(e.done);
            buf.writeVarInt(e.stars);
            buf.writeVarLong(e.xp);
            buf.writeUtf(e.item);
            buf.writeVarInt(e.count);
            buf.writeVarInt(e.tier + 1);
            buf.writeVarInt(e.cash);
            buf.writeUtf(e.arg);
        }
        buf.writeVarInt(Math.max(0, m.ticksLeft));
        buf.writeVarInt(m.days);
        buf.writeBoolean(m.allDone);
    }

    public static QuestPacket decode(FriendlyByteBuf buf) {
        boolean active = buf.readBoolean();
        int n = Math.min(8, buf.readVarInt());
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(new Entry(buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                    buf.readVarLong(), buf.readUtf(), buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt(), buf.readUtf()));
        }
        return new QuestPacket(active, list, buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(QuestPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.SystemWindows.quest(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
