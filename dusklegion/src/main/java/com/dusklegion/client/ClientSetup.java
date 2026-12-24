package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.dusklegion.registry.DLEntities;
import com.dusklegion.registry.DLParticles;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DuskLegion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        ShadowLook.register();
        CallingMarks.register();
        GateAmbience.register();
    }

    @SubscribeEvent
    public static void shaders(net.minecraftforge.client.event.RegisterShadersEvent event) {
        try {
            event.registerShader(new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(), DuskLegion.id("shadow"),
                    com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY), ShadowTypes::setShader);
        } catch (Exception e) {
            DuskLegion.LOGGER.error("Dusk Legion client: the shadow shader failed to load; shadows are tinted instead", e);
        }
    }

    public static final net.minecraft.client.model.geom.ModelLayerLocation KNIGHT = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("pale_knight"), "main");
    public static final net.minecraft.client.model.geom.ModelLayerLocation BRUTE = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("sunscarred"), "main");
    public static final net.minecraft.client.model.geom.ModelLayerLocation CHOIR = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("hollow_choir"), "main");

    public static final net.minecraft.client.model.geom.ModelLayerLocation MAW = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("red_maw"), "main");
    public static final net.minecraft.client.model.geom.ModelLayerLocation NHAAL = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("nhaal"), "main");

    public static final net.minecraft.client.model.geom.ModelLayerLocation WATCHER = new net.minecraft.client.model.geom.ModelLayerLocation(
            DuskLegion.id("gate_watcher"), "main");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(KNIGHT, com.dusklegion.client.boss.BossLayers::paleKnight);
        event.registerLayerDefinition(BRUTE, com.dusklegion.client.boss.BossLayers::sunscarred);
        event.registerLayerDefinition(CHOIR, com.dusklegion.client.boss.BossLayers::hollowChoir);
        event.registerLayerDefinition(MAW, com.dusklegion.client.boss.BossLayers::redMaw);
        event.registerLayerDefinition(NHAAL, com.dusklegion.client.boss.BossLayers::nhaal);
        event.registerLayerDefinition(WATCHER, com.dusklegion.client.boss.BossLayers::gateWatcher);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DLEntities.ECHO.get(), EchoRenderer::new);
        event.registerEntityRenderer(DLEntities.GATE.get(), GateRenderer::new);
        event.registerEntityRenderer(DLEntities.PALE_KNIGHT.get(), ctx -> new com.dusklegion.client.boss.BossRenderer<>(ctx,
                new com.dusklegion.client.boss.PaleKnightModel(ctx.bakeLayer(KNIGHT)), "pale_knight", 1.45F, 1.0F));
        event.registerEntityRenderer(DLEntities.SUNSCARRED.get(), ctx -> new com.dusklegion.client.boss.BossRenderer<>(ctx,
                new com.dusklegion.client.boss.SunscarredModel(ctx.bakeLayer(BRUTE)), "sunscarred", 1.4F, 1.3F));
        event.registerEntityRenderer(DLEntities.HOLLOW_CHOIR.get(), ctx -> new com.dusklegion.client.boss.BossRenderer<>(ctx,
                new com.dusklegion.client.boss.HollowChoirModel(ctx.bakeLayer(CHOIR)), "hollow_choir", 1.5F, 0.8F));
        event.registerEntityRenderer(DLEntities.RED_MAW.get(), ctx -> new com.dusklegion.client.boss.BossRenderer<>(ctx,
                new com.dusklegion.client.boss.RedMawModel(ctx.bakeLayer(MAW)), "red_maw", 1.5F, 1.6F));
        event.registerEntityRenderer(DLEntities.NHAAL.get(), ctx -> new com.dusklegion.client.boss.BossRenderer<>(ctx,
                new com.dusklegion.client.boss.NhaalModel(ctx.bakeLayer(NHAAL)), "nhaal", 1.6F, 1.2F));
        event.registerEntityRenderer(DLEntities.GATE_WATCHER.get(), com.dusklegion.client.boss.WatcherRenderer::new);
        event.registerEntityRenderer(DLEntities.CHOIR_ORB.get(), com.dusklegion.client.boss.ChoirOrbRenderer::new);
        DLEntities.BEASTS.forEach((k, t) -> event.registerEntityRenderer(t.get(), ctx -> new com.dusklegion.client.beast.BeastRenderer(ctx, k)));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientState.clear();
            SystemWindows.clear();
        });
    }

    /** A sigil's rune glows in its gate's colour. */
    @SubscribeEvent
    public static void itemColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 1 ? 0xFF000000 | com.dusklegion.item.GateSigilItem.tier(stack).color : 0xFFFFFFFF,
                com.dusklegion.registry.DLItems.GATE_SIGIL.get());
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(DLParticles.EMBER.get(), DLParticleTypes.Ember.Provider::new);
        event.registerSpriteSet(DLParticles.ASH.get(), DLParticleTypes.Ash.Provider::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(BindClient.BIND);
        event.register(BindClient.LEGION);
        event.register(BindClient.TOGGLE);
        event.register(BindClient.DASH);
        for (net.minecraft.client.KeyMapping k : BindClient.ABILITY) {
            event.register(k);
        }
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "status", Hud.STATUS);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "bind_ring", Hud.RING);
        event.registerAboveAll("banner", Hud.BANNER);
        event.registerAboveAll("system", SystemWindows.OVERLAY);
    }
}
