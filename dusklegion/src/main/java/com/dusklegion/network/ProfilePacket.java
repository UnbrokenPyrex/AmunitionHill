package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the player's own level, experience, stats, Umbra and legion numbers. */
public record ProfilePacket(int level, long xp, long need, int points, int[] stats, float umbra, float maxUmbra, float regen,
                            int capacity, int deployed, int legionSize, boolean canBind, float bindPower, float might,
                            int[] slots, int[] cooling, int[] cooldowns, int stance, int field, int bonds) {
    /** slots: ability index per bar slot (-1 empty); cooling: ticks left per slot; cooldowns: each ability's full cooldown. */
    public static void encode(ProfilePacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.level);
        b.writeVarLong(m.xp);
        b.writeVarLong(m.need);
        b.writeVarInt(m.points);
        b.writeVarIntArray(m.stats);
        b.writeFloat(m.umbra);
        b.writeFloat(m.maxUmbra);
        b.writeFloat(m.regen);
        b.writeVarInt(m.capacity);
        b.writeVarInt(m.deployed);
        b.writeVarInt(m.legionSize);
        b.writeBoolean(m.canBind);
        b.writeFloat(m.bindPower);
        b.writeFloat(m.might);
        b.writeVarIntArray(m.slots);
        b.writeVarIntArray(m.cooling);
        b.writeVarIntArray(m.cooldowns);
        b.writeVarInt(m.stance);
        b.writeVarInt(m.field);
        b.writeVarInt(m.bonds);
    }

    public static ProfilePacket decode(FriendlyByteBuf b) {
        return new ProfilePacket(b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarInt(), b.readVarIntArray(), b.readFloat(),
                b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readFloat(), b.readFloat(),
                b.readVarIntArray(), b.readVarIntArray(), b.readVarIntArray(), b.readVarInt(), b.readVarInt(), b.readVarInt());
    }

    public static void handle(ProfilePacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.profile(m);
        }
        ctx.get().setPacketHandled(true);
    }
}
