package com.dusklegion;

import com.dusklegion.config.DLConfig;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.registry.DLEntities;
import com.dusklegion.registry.DLItems;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.registry.DLSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Dusk Legion: level up from the fight, and bind the echoes of what you kill into a legion of shadows.
 */
@Mod(DuskLegion.MODID)
public class DuskLegion {
    public static final String MODID = "dusklegion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DuskLegion() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        DLSounds.SOUNDS.register(bus);
        DLEntities.ENTITIES.register(bus);
        com.dusklegion.registry.DLBlocks.BLOCKS.register(bus);
        DLItems.ITEMS.register(bus);
        DLItems.TABS.register(bus);
        DLParticles.PARTICLES.register(bus);
        bus.addListener(this::setup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DLConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, DLConfig.CLIENT_SPEC);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(DLNetwork::register);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
