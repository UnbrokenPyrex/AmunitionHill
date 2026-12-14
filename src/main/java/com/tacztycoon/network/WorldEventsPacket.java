package com.tacztycoon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Server -> client: the world events in progress (for the HUD marker and the Field Radio). */
public record WorldEventsPacket(List<Entry> events, long gameTime) {
    public record Entry(UUID id, int type, int x, int y, int z, long expires, long rewardCents) {
    }

    public static void encode(WorldEventsPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.events.size());
        for (Entry e : msg.events) {
            buf.writeUUID(e.id);
            buf.writeVarInt(e.type);
            buf.writeInt(e.x);
            buf.writeInt(e.y);
            buf.writeInt(e.z);
            buf.writeLong(e.expires);
            buf.writeVarLong(e.rewardCents);
        }
        buf.writeLong(msg.gameTime);
    }

    public static WorldEventsPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Entry(buf.readUUID(), buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readLong(), buf.readVarLong()));
        }
        return new WorldEventsPacket(list, buf.readLong());
    }

    public static void handle(WorldEventsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.tacztycoon.client.worldevent.WorldEventClient.set(msg.events);
        }
    }
}
