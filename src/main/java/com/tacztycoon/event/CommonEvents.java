package com.tacztycoon.event;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.command.TycoonCommand;
import com.tacztycoon.compat.RecipePruner;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.PriceRegistry;
import com.tacztycoon.economy.ShopRegistry;
import com.tacztycoon.network.PriceSyncPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class CommonEvents {
    private CommonEvents() {
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(PriceRegistry.INSTANCE);
        event.addListener(ShopRegistry.INSTANCE);
        event.addListener(com.tacztycoon.orders.OrderRegistry.INSTANCE);
        event.addListener(com.tacztycoon.quest.QuestRegistry.INSTANCE);
    }

    /** Fires for each joining player, and for everyone after /reload. */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        PriceSyncPacket packet = PriceSyncPacket.fromServer();
        if (event.getPlayer() != null) {
            TycoonNetwork.sendTo(event.getPlayer(), packet);
        } else {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                TycoonNetwork.sendTo(player, packet);
            }
        }
        if (event.getPlayer() == null) {
            com.tacztycoon.economy.MarketDemand.reloaded(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EconomyService.onLogin(player);
            com.tacztycoon.orders.Orders.get(player.server).refresh(player.server, player.getUUID());
            // a Tycoon Field Manual on the first visit
            net.minecraft.nbt.CompoundTag data = com.tacztycoon.economy.EconomyService.tycoonData(player);
            boolean had = data.getBoolean("Manual") || player.getPersistentData().getBoolean("tacztycoon_manual");
            if (com.tacztycoon.config.TycoonConfig.COMMON.giveManualOnJoin.get() && !had) {
                data.putBoolean("Manual", true);
                net.minecraft.world.item.ItemStack book = new net.minecraft.world.item.ItemStack(com.tacztycoon.registry.ModItems.TYCOON_MANUAL.get());
                if (!player.getInventory().add(book)) {
                    player.drop(book, false);
                }
            }
        }
    }

    /** Delivery orders roll over at dawn; company accounts reach their members' screens once a second. */
    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
            return;
        }
        net.minecraft.server.MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        com.tacztycoon.orders.Orders.get(server).tick(server);
        for (com.tacztycoon.economy.Companies.Company c : com.tacztycoon.economy.Companies.get(server).takeDirty()) {
            EconomyService.syncCompany(server, c);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EconomyService.sync(player);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        TaczCompat.logStatus(event.getServer());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        TycoonCommand.register(event.getDispatcher());
        com.tacztycoon.command.BusinessCommands.register(event.getDispatcher());
    }

    /** Tycoon mode: TaCZ gun smith tables are closed so guns and ammo come from the factory. */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!TycoonConfig.COMMON.lockGunSmithTables.get() || RecipePruner.hasLeftoverTableRecipes()) {
            return; // the table still holds recipes nothing else can make, so it stays usable
        }
        Player player = event.getEntity();
        if (player.getAbilities().instabuild && TycoonConfig.COMMON.creativeBypassLock.get()) {
            return;
        }
        if (player.isSecondaryUseActive() && !player.getItemInHand(event.getHand()).isEmpty()) {
            return; // sneak-placing a block against the table is fine
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(event.getLevel().getBlockState(event.getPos()).getBlock());
        if (id == null || !TycoonConfig.COMMON.lockedBlocks.get().contains(id.toString())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (!event.getLevel().isClientSide && event.getHand() == InteractionHand.MAIN_HAND) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.table_locked").withStyle(ChatFormatting.RED), true);
        }
    }
}
