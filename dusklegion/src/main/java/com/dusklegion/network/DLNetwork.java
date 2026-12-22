package com.dusklegion.network;

import com.dusklegion.DuskLegion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class DLNetwork {
    private static final String PROTOCOL = protocol(DuskLegion.MODID, "Dusk Legion");
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(DuskLegion.id("main"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);

    private DLNetwork() {
    }

    /**
     * The network version both sides must share: this mod's own version, read from its jar. Players with a different
     * version get Forge's "mod versions do not match" screen (which shows exactly these versions) instead of joining
     * and having recipes or packets read wrong. (2.14.2 also mixed in the pack version from a config file; launchers
     * do not always update config files, so identical installs were refused. Only the jar decides now.)
     */
    private static String protocol(String modId, String name) {
        String version = net.minecraftforge.fml.ModList.get().getModContainerById(modId)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        org.slf4j.LoggerFactory.getLogger(name).info("{} network version: {}", name, version);
        return version;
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
        CHANNEL.messageBuilder(TelegraphPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TelegraphPacket::encode).decoder(TelegraphPacket::decode).consumerMainThread(TelegraphPacket::handle).add();
        CHANNEL.messageBuilder(SystemPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SystemPacket::encode).decoder(SystemPacket::decode).consumerMainThread(SystemPacket::handle).add();
        CHANNEL.messageBuilder(QuestPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestPacket::encode).decoder(QuestPacket::decode).consumerMainThread(QuestPacket::handle).add();
        CHANNEL.messageBuilder(GatesPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GatesPacket::encode).decoder(GatesPacket::decode).consumerMainThread(GatesPacket::handle).add();
        CHANNEL.messageBuilder(RenamePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RenamePacket::encode).decoder(RenamePacket::decode).consumerMainThread(RenamePacket::handle).add();
    }

    public static void sendTo(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }
}
