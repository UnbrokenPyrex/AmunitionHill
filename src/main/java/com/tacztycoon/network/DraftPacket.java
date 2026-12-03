package com.tacztycoon.network;

import com.tacztycoon.drafting.DraftingTableMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: draw a blueprint at the Drafting Table. */
public record DraftPacket(int containerId, ResourceLocation recipe, int times) {

    public static void encode(DraftPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.containerId);
        buf.writeResourceLocation(msg.recipe);
        buf.writeVarInt(msg.times);
    }

    public static DraftPacket decode(FriendlyByteBuf buf) {
        return new DraftPacket(buf.readVarInt(), buf.readResourceLocation(), buf.readVarInt());
    }

    public static void handle(DraftPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.containerMenu instanceof DraftingTableMenu menu
                && menu.containerId == msg.containerId && menu.stillValid(player)) {
            menu.draft(player, msg.recipe, msg.times);
        }
    }
}
