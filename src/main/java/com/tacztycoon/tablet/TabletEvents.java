package com.tacztycoon.tablet;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.item.TycoonTabletItem;
import com.tacztycoon.orders.Orders;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Who owns what (placing or first opening a Tycoon block), and the tablet's alerts. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TabletEvents {
    /** Last state seen of each player's machines (alerts fire on a change into a problem). */
    private static final Map<UUID, Map<GlobalPos, Integer>> LAST = new HashMap<>();
    private static final Map<UUID, Long> ORDER_REMINDED = new HashMap<>();

    private TabletEvents() {
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Player player)
                || !(event.getLevel() instanceof net.minecraft.world.level.Level level) || !MachineIndex.tracked(event.getPlacedBlock())) {
            return;
        }
        MachineIndex.get(level.getServer()).set(level, event.getPos(), player.getUUID());
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        var level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof com.tacztycoon.multiblock.MultiblockPartBlock
                && level.getBlockEntity(pos) instanceof com.tacztycoon.multiblock.MultiblockPartBlockEntity part && part.core() != null) {
            pos = part.core().getBlockPos();
            state = level.getBlockState(pos);
        }
        if (MachineIndex.tracked(state)) {
            MachineIndex.get(player.server).claim(level, pos, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    /** Every 10 seconds: tell tablet carriers about machines that just ran into trouble, and orders due today. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 200 != 37) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!TycoonTabletItem.wantsAlerts(player)) {
                LAST.remove(player.getUUID());
                continue;
            }
            check(player);
        }
    }

    private static void check(ServerPlayer player) {
        Map<GlobalPos, Integer> before = LAST.get(player.getUUID());
        Map<GlobalPos, Integer> now = new HashMap<>();
        int alerts = 0;
        for (TabletData.Entry e : TabletData.entries(player)) {
            now.put(e.pos(), e.state());
            Integer was = before == null ? null : before.get(e.pos());
            if (before != null && TabletStates.problem(e.state()) && (was == null || was != e.state()) && alerts < 5) {
                alerts++;
                var p = e.pos().pos();
                player.sendSystemMessage(Component.translatable("message.tacztycoon.tablet_alert", e.name(),
                                p.getX(), p.getY(), p.getZ(), Component.translatable("gui.tacztycoon.tablet.state." + e.state()))
                        .withStyle(ChatFormatting.RED));
            }
        }
        LAST.put(player.getUUID(), now);
        long day = Orders.today(player.server);
        if (!Long.valueOf(day).equals(ORDER_REMINDED.get(player.getUUID()))) {
            ORDER_REMINDED.put(player.getUUID(), day);
            for (Orders.Order o : Orders.get(player.server).orders(player.getUUID())) {
                if (o.due == day && o.delivered < o.amount) {
                    alerts++;
                    player.sendSystemMessage(Component.translatable("message.tacztycoon.tablet_order_due", o.title(), o.delivered, o.amount)
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (alerts > 0) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.7F, 1.6F);
        }
    }
}
