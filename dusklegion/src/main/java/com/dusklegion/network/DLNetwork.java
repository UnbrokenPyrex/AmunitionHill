package com.dusklegion.network;

import com.dusklegion.DuskLegion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class DLNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(DuskLegion.id("main"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);

    private DLNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ProfilePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProfilePacket::encode).decoder(ProfilePacket::decode).consumerMainThread(ProfilePacket::handle).add();
        CHANNEL.messageBuilder(LegionPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LegionPacket::encode).decoder(LegionPacket::decode).consumerMainThread(LegionPacket::handle).add();
        CHANNEL.messageBuilder(ShadowInfoPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShadowInfoPacket::encode).decoder(ShadowInfoPacket::decode).consumerMainThread(ShadowInfoPacket::handle).add();
        CHANNEL.messageBuilder(EventPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EventPacket::encode).decoder(EventPacket::decode).consumerMainThread(EventPacket::handle).add();
        CHANNEL.messageBuilder(BindPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BindPacket::encode).decoder(BindPacket::decode).consumerMainThread(BindPacket::handle).add();
        CHANNEL.messageBuilder(ActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ActionPacket::encode).decoder(ActionPacket::decode).consumerMainThread(ActionPacket::handle).add();
    }

    public static void sendTo(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }
}
