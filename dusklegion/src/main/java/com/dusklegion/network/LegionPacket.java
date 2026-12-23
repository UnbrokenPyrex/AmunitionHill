package com.dusklegion.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Server -> client: the player's legion, for the Legion screen. */
public record LegionPacket(List<Entry> entries) {
    public record Entry(UUID id, String type, String name, int kills, int rank, float maxHealth, float health, float power, int restTicks,
                        boolean deployed, CompoundTag look, String given, String nature, boolean submerged, boolean temp, int calling,
                        int natural, boolean chosen) {
    }

    public static void encode(LegionPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entries.size());
        for (Entry e : m.entries) {
            b.writeUUID(e.id);
            b.writeUtf(e.type);
            b.writeUtf(e.name, 64);
            b.writeVarInt(e.kills);
            b.writeVarInt(e.rank);
            b.writeFloat(e.maxHealth);
            b.writeFloat(e.health);
            b.writeFloat(e.power);
            b.writeVarInt(e.restTicks);
            b.writeBoolean(e.deployed);
            b.writeNbt(e.look);
            b.writeUtf(e.given, 64);
            b.writeUtf(e.nature, 128);
            b.writeBoolean(e.submerged);
            b.writeBoolean(e.temp);
            b.writeByte(e.calling);
            b.writeByte(e.natural);
            b.writeBoolean(e.chosen);
        }
    }

    public static LegionPacket decode(FriendlyByteBuf b) {
        int n = b.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Entry(b.readUUID(), b.readUtf(), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readVarInt(), b.readBoolean(), b.readNbt(), b.readUtf(64), b.readUtf(128), b.readBoolean(), b.readBoolean(),
                    b.readByte(), b.readByte(), b.readBoolean()));
        }
        return new LegionPacket(list);
    }

    public static void handle(LegionPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.legion(m.entries);
        }
        ctx.get().setPacketHandled(true);
    }
}
