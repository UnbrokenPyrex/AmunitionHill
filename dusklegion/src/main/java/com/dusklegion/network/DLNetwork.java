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
     * The network version both sides must share: this mod's version, plus the Ammunition Hill pack version when
     * the pack wrote one (config/ammunition_hill_version.txt). A friend on another version then gets Forge's
     * "mod versions do not match" screen, showing both versions, instead of joining and having recipes or
     * packets read wrong (which shows up as odd decoding errors like "cannot be created using the empty ingredient").
     */
    private static String protocol(String modId, String name) {
        String mod = net.minecraftforge.fml.ModList.get().getModContainerById(modId)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        String pack = null;
        java.nio.file.Path file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("ammunition_hill_version.txt");
        try {
            if (java.nio.file.Files.isRegularFile(file)) {
                String v = java.nio.file.Files.readString(file).trim();
                pack = v.isEmpty() || v.length() > 32 ? null : v;
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // no pack version: the mod version alone decides
        }
        String version = pack == null ? mod : mod + " (Ammunition Hill " + pack + ")";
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
    }

    public static void sendTo(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }
}
