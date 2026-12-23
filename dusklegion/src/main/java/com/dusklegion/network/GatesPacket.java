package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the open gates near the player (or the one they are inside), for the HUD. */
public record GatesPacket(List<Entry> entries) {
    public record Entry(int id, int x, int y, int z, int tier, int secondsLeft, boolean cleared, int hallsDone, int halls, boolean here, int kind) {
        /** Which of the twenty-five kinds of gate it is. */
        public com.dusklegion.gate.GateType type() {
            return com.dusklegion.gate.GateType.byIndex(kind);
        }
    }

    public static void encode(GatesPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entries.size());
        for (Entry e : m.entries) {
            b.writeVarInt(e.id);
            b.writeInt(e.x);
            b.writeInt(e.y);
            b.writeInt(e.z);
            b.writeVarInt(e.tier);
            b.writeVarInt(e.secondsLeft);
            b.writeBoolean(e.cleared);
            b.writeVarInt(e.hallsDone);
            b.writeVarInt(e.halls);
            b.writeBoolean(e.here);
            b.writeVarInt(e.kind);
        }
    }

    public static GatesPacket decode(FriendlyByteBuf b) {
        int n = b.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Entry(b.readVarInt(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(),
                    b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt()));
        }
        return new GatesPacket(list);
    }

    public static void handle(GatesPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.gates(m.entries);
        }
        ctx.get().setPacketHandled(true);
    }
}
