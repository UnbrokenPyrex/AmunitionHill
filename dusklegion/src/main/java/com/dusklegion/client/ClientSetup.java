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

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DLEntities.ECHO.get(), EchoRenderer::new);
        event.registerEntityRenderer(DLEntities.GATE.get(), GateRenderer::new);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientState.clear());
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
        for (net.minecraft.client.KeyMapping k : BindClient.ABILITY) {
            event.register(k);
        }
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "status", Hud.STATUS);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "bind_ring", Hud.RING);
        event.registerAboveAll("banner", Hud.BANNER);
    }
}
