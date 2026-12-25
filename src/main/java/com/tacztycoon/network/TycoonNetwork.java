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
        CHANNEL.messageBuilder(DemandPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DemandPacket::encode).decoder(DemandPacket::decode)
                .consumerMainThread(DemandPacket::handle).add();
        CHANNEL.messageBuilder(AmmoReservePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AmmoReservePacket::encode).decoder(AmmoReservePacket::decode)
                .consumerMainThread(AmmoReservePacket::handle).add();
    }

    public static void sendTo(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
