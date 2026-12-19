package com.tacztycoon.network;

import com.tacztycoon.TaczTycoon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class TycoonNetwork {
    private static final String PROTOCOL = protocol(TaczTycoon.MODID, "TaCZ Tycoon");
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            TaczTycoon.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private TycoonNetwork() {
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
        CHANNEL.messageBuilder(BalanceSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BalanceSyncPacket::encode).decoder(BalanceSyncPacket::decode)
                .consumerMainThread(BalanceSyncPacket::handle).add();
        CHANNEL.messageBuilder(PriceSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PriceSyncPacket::encode).decoder(PriceSyncPacket::decode)
                .consumerMainThread(PriceSyncPacket::handle).add();
        CHANNEL.messageBuilder(SellPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SellPacket::encode).decoder(SellPacket::decode)
                .consumerMainThread(SellPacket::handle).add();
        CHANNEL.messageBuilder(BuyPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuyPacket::encode).decoder(BuyPacket::decode)
                .consumerMainThread(BuyPacket::handle).add();
        CHANNEL.messageBuilder(SelectRecipePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SelectRecipePacket::encode).decoder(SelectRecipePacket::decode)
                .consumerMainThread(SelectRecipePacket::handle).add();
        CHANNEL.messageBuilder(DraftPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DraftPacket::encode).decoder(DraftPacket::decode)
                .consumerMainThread(DraftPacket::handle).add();
        CHANNEL.messageBuilder(FillMachinePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FillMachinePacket::encode).decoder(FillMachinePacket::decode)
                .consumerMainThread(FillMachinePacket::handle).add();
        CHANNEL.messageBuilder(TabletPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TabletPacket::encode).decoder(TabletPacket::decode)
                .consumerMainThread(TabletPacket::handle).add();
        CHANNEL.messageBuilder(TabletDataPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TabletDataPacket::encode).decoder(TabletDataPacket::decode)
                .consumerMainThread(TabletDataPacket::handle).add();
        CHANNEL.messageBuilder(VehicleControlPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(VehicleControlPacket::encode).decoder(VehicleControlPacket::decode)
                .consumerMainThread(VehicleControlPacket::handle).add();
        CHANNEL.messageBuilder(HordeInfoPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HordeInfoPacket::encode).decoder(HordeInfoPacket::decode)
                .consumerMainThread(HordeInfoPacket::handle).add();
        CHANNEL.messageBuilder(FinalePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FinalePacket::encode).decoder(FinalePacket::decode)
                .consumerMainThread(FinalePacket::handle).add();
        CHANNEL.messageBuilder(QuestDefsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestDefsPacket::encode).decoder(QuestDefsPacket::decode)
                .consumerMainThread(QuestDefsPacket::handle).add();
        CHANNEL.messageBuilder(QuestProgressPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestProgressPacket::encode).decoder(QuestProgressPacket::decode)
                .consumerMainThread(QuestProgressPacket::handle).add();
        CHANNEL.messageBuilder(QuestActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuestActionPacket::encode).decoder(QuestActionPacket::decode)
                .consumerMainThread(QuestActionPacket::handle).add();
        CHANNEL.messageBuilder(WorldEventsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WorldEventsPacket::encode).decoder(WorldEventsPacket::decode)
                .consumerMainThread(WorldEventsPacket::handle).add();
        CHANNEL.messageBuilder(FogPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FogPacket::encode).decoder(FogPacket::decode)
                .consumerMainThread(FogPacket::handle).add();
        CHANNEL.messageBuilder(HitDirPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HitDirPacket::encode).decoder(HitDirPacket::decode)
                .consumerMainThread(HitDirPacket::handle).add();
        CHANNEL.messageBuilder(PingPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PingPacket::encode).decoder(PingPacket::decode)
                .consumerMainThread(PingPacket::handle).add();
        CHANNEL.messageBuilder(PingShowPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PingShowPacket::encode).decoder(PingShowPacket::decode)
                .consumerMainThread(PingShowPacket::handle).add();
    }

    public static void sendTo(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
