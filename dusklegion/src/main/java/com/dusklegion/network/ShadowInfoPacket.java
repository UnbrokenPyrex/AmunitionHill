package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: this entity is (or no longer is) a shadow; and whether it is the receiving player's. */
public record ShadowInfoPacket(int entity, boolean shadow, boolean mine, int rank, int calling) {
    private static int logged;

    public ShadowInfoPacket(int entity, boolean shadow, boolean mine, int rank) {
        this(entity, shadow, mine, rank, -1);
    }

    public static void encode(ShadowInfoPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entity);
        b.writeBoolean(m.shadow);
        b.writeBoolean(m.mine);
        b.writeByte(m.rank);
        b.writeByte(m.calling);
    }

    public static ShadowInfoPacket decode(FriendlyByteBuf b) {
        return new ShadowInfoPacket(b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readByte(), b.readByte());
    }

    public static void handle(ShadowInfoPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.shadow(m.entity, m.shadow, m.mine, m.rank, m.calling);
            if (m.shadow && logged < 3) {
                logged++;
                com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion client: entity {} is a shadow (mine: {})", m.entity, m.mine);
            }
        }
        ctx.get().setPacketHandled(true);
    }
}
