package com.tacztycoon.network;

import com.tacztycoon.menu.SellMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: "Sell All" button in the Arms Dealer screen. */
public record SellPacket(int containerId) {

    public static void encode(SellPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.containerId);
    }

    public static SellPacket decode(FriendlyByteBuf buf) {
        return new SellPacket(buf.readVarInt());
    }

    public static void handle(SellPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.containerMenu instanceof SellMenu menu
                && menu.containerId == msg.containerId && menu.stillValid(player)) {
            menu.sellAll(player);
        }
    }
}
