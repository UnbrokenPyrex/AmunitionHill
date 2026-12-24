package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.client.render.GunsmithBenchRenderer;
import com.tacztycoon.client.render.MachineAnimRenderer;
import com.tacztycoon.client.render.TycoonNpcRenderer;
import com.tacztycoon.client.screen.GunsmithBenchScreen;
import com.tacztycoon.client.screen.DraftingTableScreen;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraftforge.client.event.ModelEvent;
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
            net.minecraft.world.item.Item flashlight = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                    com.tacztycoon.TaczTycoon.id("tactical_flashlight"));
            if (flashlight != null) {
                net.minecraft.client.renderer.item.ItemProperties.register(flashlight, com.tacztycoon.TaczTycoon.id("on"),
                        (stack, level, entity, seed) -> com.tacztycoon.nightops.FlashlightItem.isOn(stack) ? 1.0F : 0.0F);
            }
            MenuScreens.register(ModMenus.SELL.get(), SellScreen::new);
            MenuScreens.register(ModMenus.SHOP.get(), ShopScreen::new);
            MenuScreens.register(ModMenus.MACHINE.get(), MachineScreen::new);
            MenuScreens.register(ModMenus.GENERATOR.get(), GeneratorScreen::new);
            MenuScreens.register(ModMenus.GUNSMITH_BENCH.get(), GunsmithBenchScreen::new);
            MenuScreens.register(ModMenus.DRAFTING_TABLE.get(), DraftingTableScreen::new);
            MenuScreens.register(ModMenus.SENTRY_TURRET.get(), com.tacztycoon.client.screen.SentryTurretScreen::new);
            MenuScreens.register(ModMenus.AMMO_POUCH.get(), com.tacztycoon.client.screen.AmmoPouchScreen::new);
            MenuScreens.<net.minecraft.world.inventory.ChestMenu, net.minecraft.client.gui.screens.inventory.ContainerScreen>register(
                    ModMenus.SUPPLY_CRATE.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new);
            com.tacztycoon.client.vehicle.VehicleClient.init();
        });
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GRENADE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.SHELL.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.EVAC_HELICOPTER.get(), com.tacztycoon.client.finale.EvacHelicopterRenderer::new);
        for (var vt : ModEntities.VEHICLES.values()) {
            event.registerEntityRenderer(vt.get(), com.tacztycoon.client.vehicle.VehicleRenderer::new);
        }
        event.registerBlockEntityRenderer(ModBlockEntities.MACHINE.get(), MachineAnimRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.GENERATOR.get(), MachineAnimRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.GUNSMITH_BENCH.get(), GunsmithBenchRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SENTRY_TURRET.get(), com.tacztycoon.client.render.SentryTurretRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SPOTLIGHT.get(), com.tacztycoon.client.render.SpotlightRenderer::new);
        event.registerEntityRenderer(ModEntities.PARACHUTE_CRATE.get(), com.tacztycoon.client.worldevent.ParachuteCrateRenderer::new);
        event.registerEntityRenderer(ModEntities.WRECK.get(), com.tacztycoon.client.vehicle.WreckRenderer::new);
        event.registerEntityRenderer(ModEntities.STRIKE_JET.get(), com.tacztycoon.client.support.StrikeJetRenderer::new);
        event.registerEntityRenderer(ModEntities.STRIKE_BOMB.get(), com.tacztycoon.client.support.StrikeBombRenderer::new);
        event.registerEntityRenderer(ModEntities.SENTRY_GUNNER.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.ARMS_DEALER.get(),
                ctx -> new TycoonNpcRenderer<ArmsDealerEntity>(ctx, TaczTycoon.id("textures/entity/arms_dealer.png")));
        event.registerEntityRenderer(ModEntities.SHOPKEEPER.get(),
                ctx -> new TycoonNpcRenderer<ShopkeeperEntity>(ctx, TaczTycoon.id("textures/entity/shopkeeper.png")));
        for (com.tacztycoon.entity.enemy.EnemyKind kind : com.tacztycoon.entity.enemy.EnemyKind.values()) {
            event.<net.minecraft.world.entity.monster.Zombie>registerEntityRenderer(ModEntities.enemy(kind),
                    ctx -> new com.tacztycoon.client.render.EnemyRenderer(ctx, kind));
        }
    }

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(com.tacztycoon.client.render.EnemyGear.LAYER, com.tacztycoon.client.render.EnemyGear::createLayer);
    }

    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        MachineAnimRenderer.models().forEach(event::register);
        event.register(com.tacztycoon.client.render.SentryTurretRenderer.HEAD);
        event.register(com.tacztycoon.client.render.SentryTurretRenderer.CRADLE);
        event.register(com.tacztycoon.client.render.SpotlightRenderer.HEAD);
        event.register(com.tacztycoon.client.render.SpotlightRenderer.LAMP);
        event.register(com.tacztycoon.client.render.SpotlightRenderer.LAMP_ON);
    }

    @SubscribeEvent
    public static void onRegisterParticles(net.minecraftforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.tacztycoon.registry.ModParticles.AIM_ALERT.get(), com.tacztycoon.client.particle.WarningParticle.Alert::new);
        event.registerSpriteSet(com.tacztycoon.registry.ModParticles.AIM_LOCK.get(), com.tacztycoon.client.particle.WarningParticle.Lock::new);
        event.registerSpriteSet(com.tacztycoon.registry.ModParticles.DANGER_RING.get(), com.tacztycoon.client.particle.WarningParticle.Ring::new);
        event.registerSpriteSet(com.tacztycoon.registry.ModParticles.TRACER.get(), com.tacztycoon.client.particle.WarningParticle.Tracer::new);
        event.registerSpriteSet(com.tacztycoon.registry.ModParticles.MARKER_SMOKE.get(), com.tacztycoon.client.particle.MarkerSmokeParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("balance", new BalanceHud());
        event.registerAboveAll("vehicle", new com.tacztycoon.client.vehicle.VehicleHud());
        event.registerAboveAll("horde", new HordeHud());
        event.registerAboveAll("quest_tracker", new com.tacztycoon.client.quest.QuestTrackerHud());
        event.registerAboveAll("event_marker", new com.tacztycoon.client.worldevent.EventMarkerHud());
        event.registerBelowAll("nvg", com.tacztycoon.client.nightops.NightOpsClient.NVG_OVERLAY);
        event.registerBelowAll("low_health", com.tacztycoon.client.combat.CombatHud.LOW_HEALTH);
        event.registerAboveAll("combat", com.tacztycoon.client.combat.CombatHud.OVERLAY);
    }

    /** A mastered gun shows its rank in a corner of its icon: a bronze, silver, gold or diamond chevron. */
    @SubscribeEvent
    public static void onItemDecorations(net.minecraftforge.client.event.RegisterItemDecorationsEvent event) {
        net.minecraft.world.item.Item gun = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                new net.minecraft.resources.ResourceLocation("tacz", "modern_kinetic_gun"));
        if (gun == null || gun == net.minecraft.world.item.Items.AIR) {
            return;
        }
        event.register(gun, (g, font, stack, x, y) -> {
            int rank = com.tacztycoon.nightops.WeaponMastery.rank(com.tacztycoon.nightops.WeaponMastery.kills(stack));
            if (rank <= 0 || !com.tacztycoon.config.TycoonConfig.COMMON.masteryEnabled.get()) {
                return false;
            }
            int c = 0xFF000000 | com.tacztycoon.nightops.WeaponMastery.COLORS[rank - 1];
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 200.0F);
            // a chevron, outlined: one stripe for Bronze up to a filled badge for Diamond
            int bx = x + 1, by = y + 1;
            int n = Math.min(rank, 3);
            g.fill(bx - 1, by - 1, bx + 6, by + 3 + 2 * n, 0xB0000000);
            for (int i = 0; i < n; i++) {
                int yy = by + i * 2;
                g.fill(bx, yy, bx + 1, yy + 1, c);
                g.fill(bx + 1, yy + 1, bx + 2, yy + 2, c);
                g.fill(bx + 2, yy + 2, bx + 3, yy + 3, c);
                g.fill(bx + 3, yy + 1, bx + 4, yy + 2, c);
                g.fill(bx + 4, yy, bx + 5, yy + 1, c);
            }
            if (rank >= 4) {
                // Diamond: a bright spark over the chevrons
                g.fill(bx + 2, by + 2 * n + 1, bx + 3, by + 2 * n + 2, 0xFFFFFFFF);
            }
            g.pose().popPose();
            return false;
        });
    }

    @SubscribeEvent
    public static void onReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(com.tacztycoon.client.vehicle.VehicleModels.INSTANCE);
    }
}
