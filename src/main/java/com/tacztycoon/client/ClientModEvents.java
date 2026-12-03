package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.client.render.TycoonNpcRenderer;
import com.tacztycoon.client.screen.GeneratorScreen;
import com.tacztycoon.client.screen.MachineScreen;
import com.tacztycoon.client.screen.SellScreen;
import com.tacztycoon.client.screen.ShopScreen;
import com.tacztycoon.entity.ArmsDealerEntity;
import com.tacztycoon.entity.ShopkeeperEntity;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.SELL.get(), SellScreen::new);
            MenuScreens.register(ModMenus.SHOP.get(), ShopScreen::new);
            MenuScreens.register(ModMenus.MACHINE.get(), MachineScreen::new);
            MenuScreens.register(ModMenus.GENERATOR.get(), GeneratorScreen::new);
        });
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GRENADE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.ARMS_DEALER.get(),
                ctx -> new TycoonNpcRenderer<ArmsDealerEntity>(ctx, TaczTycoon.id("textures/entity/arms_dealer.png")));
        event.registerEntityRenderer(ModEntities.SHOPKEEPER.get(),
                ctx -> new TycoonNpcRenderer<ShopkeeperEntity>(ctx, TaczTycoon.id("textures/entity/shopkeeper.png")));
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("balance", new BalanceHud());
    }
}
