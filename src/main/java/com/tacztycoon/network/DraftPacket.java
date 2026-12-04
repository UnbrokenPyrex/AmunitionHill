package com.tacztycoon.network;

import com.tacztycoon.drafting.DraftingTableMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server: draw a blueprint at the Drafting Table ({@code times} &gt; 0), make it the table's automatic job
 * ({@code times == SET_JOB}) or clear the job ({@code times == CLEAR_JOB}).
 */
public record DraftPacket(int containerId, ResourceLocation recipe, int times) {
    public static final int SET_JOB = 0;
    public static final int CLEAR_JOB = -1;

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
            if (msg.times == SET_JOB) {
                menu.setJob(player, msg.recipe);
            } else if (msg.times == CLEAR_JOB) {
                menu.setJob(player, null);
            } else {
                menu.draft(player, msg.recipe, msg.times);
            }
        }
    }
}
