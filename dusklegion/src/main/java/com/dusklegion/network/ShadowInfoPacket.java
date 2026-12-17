package com.dusklegion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: this entity is (or no longer is) a shadow; and whether it is the receiving player's. */
public record ShadowInfoPacket(int entity, boolean shadow, boolean mine, int rank) {
    private static int logged;

    public static void encode(ShadowInfoPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entity);
        b.writeBoolean(m.shadow);
        b.writeBoolean(m.mine);
        b.writeByte(m.rank);
    }

    public static ShadowInfoPacket decode(FriendlyByteBuf b) {
        return new ShadowInfoPacket(b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readByte());
    }

    public static void handle(ShadowInfoPacket m, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            com.dusklegion.client.ClientState.shadow(m.entity, m.shadow, m.mine, m.rank);
            if (m.shadow && logged < 3) {
                logged++;
                com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion client: entity {} is a shadow (mine: {})", m.entity, m.mine);
            }
        }
        ctx.get().setPacketHandled(true);
    }
}
