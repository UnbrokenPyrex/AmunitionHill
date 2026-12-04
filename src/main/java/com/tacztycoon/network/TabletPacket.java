package com.tacztycoon.network;

import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.item.TycoonTabletItem;
import com.tacztycoon.tablet.TabletData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Client -> server: the Tycoon Tablet asks for a page ({@code action} &lt; 100) or toggles its alerts ({@link #TOGGLE_ALERTS}). */
public record TabletPacket(int action) {
    public static final int TOGGLE_ALERTS = 100;
    private static final Map<UUID, Long> LAST = new java.util.HashMap<>();

    public static void encode(TabletPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
    }

    public static TabletPacket decode(FriendlyByteBuf buf) {
        return new TabletPacket(buf.readVarInt());
    }

    public static void handle(TabletPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null || !TycoonTabletItem.has(player)) {
            return;
        }
        if (msg.action == TOGGLE_ALERTS) {
            TycoonTabletItem.toggleAlerts(player);
            return;
        }
        long now = player.server.getTickCount();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 8) {
            return;
        }
        LAST.put(player.getUUID(), now);
        TycoonTrigger.fire(player, "tablet");
        TycoonNetwork.sendTo(player, new TabletDataPacket(TabletData.build(player, msg.action)));
    }
}
