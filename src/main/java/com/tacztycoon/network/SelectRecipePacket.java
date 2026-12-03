package com.tacztycoon.network;

import com.tacztycoon.machine.MachineMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Client -> server: pick which recipe a machine should run when several fit its inputs. */
public record SelectRecipePacket(int containerId, @Nullable ResourceLocation recipe) {

    public static void encode(SelectRecipePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.containerId);
        buf.writeBoolean(msg.recipe != null);
        if (msg.recipe != null) {
            buf.writeResourceLocation(msg.recipe);
        }
    }

    public static SelectRecipePacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        return new SelectRecipePacket(id, buf.readBoolean() ? buf.readResourceLocation() : null);
    }

    public static void handle(SelectRecipePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.containerMenu instanceof MachineMenu menu
                && menu.containerId == msg.containerId && menu.stillValid(player)) {
            menu.machine().setSelected(msg.recipe);
            menu.setSelectedClient(msg.recipe);
        }
    }
}
