package com.tacztycoon.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: one page of the Tycoon Tablet. */
public record TabletDataPacket(CompoundTag data) {
    public static void encode(TabletDataPacket msg, FriendlyByteBuf buf) {
        buf.writeNbt(msg.data);
    }

    public static TabletDataPacket decode(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        return new TabletDataPacket(tag == null ? new CompoundTag() : tag);
    }

    public static void handle(TabletDataPacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.screen.TabletScreen.receive(msg.data));
    }
}
