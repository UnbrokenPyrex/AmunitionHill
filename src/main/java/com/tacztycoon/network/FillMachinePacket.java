package com.tacztycoon.network;

import com.tacztycoon.machine.MachineFill;
import com.tacztycoon.machine.MachineMenu;
import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: put a recipe's ingredients into the open machine (JEI's "+" button; shift = as many sets as fit). */
public record FillMachinePacket(int containerId, ResourceLocation recipe, boolean max) {

    public static void encode(FillMachinePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.containerId);
        buf.writeResourceLocation(msg.recipe);
        buf.writeBoolean(msg.max);
    }

    public static FillMachinePacket decode(FriendlyByteBuf buf) {
        return new FillMachinePacket(buf.readVarInt(), buf.readResourceLocation(), buf.readBoolean());
    }

    public static void handle(FillMachinePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.containerMenu instanceof MachineMenu menu
                && menu.containerId == msg.containerId && menu.stillValid(player)) {
            player.serverLevel().getRecipeManager().byKey(msg.recipe).ifPresent(r -> {
                if (r instanceof MachineRecipe recipe) {
                    MachineFill.apply(player, menu, recipe, msg.max);
                }
            });
        }
    }
}
