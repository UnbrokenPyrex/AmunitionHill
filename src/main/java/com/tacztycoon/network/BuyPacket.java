package com.tacztycoon.network;

import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.ShopOffer;
import com.tacztycoon.menu.ShopMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Client -> server: buy {@code times} bundles of offer {@code index} from the open Shopkeeper screen. */
public record BuyPacket(int containerId, int index, int times) {

    public static void encode(BuyPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.containerId);
        buf.writeVarInt(msg.index);
        buf.writeVarInt(msg.times);
    }

    public static BuyPacket decode(FriendlyByteBuf buf) {
        return new BuyPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(BuyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null || !(player.containerMenu instanceof ShopMenu menu)
                || menu.containerId != msg.containerId || !menu.stillValid(player)) {
            return;
        }
        List<ShopOffer> offers = menu.offers();
        if (msg.index >= 0 && msg.index < offers.size()) {
            EconomyService.buy(player, offers.get(msg.index), msg.times);
        }
    }
}
