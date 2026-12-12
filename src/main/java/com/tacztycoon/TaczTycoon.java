package com.tacztycoon;

import com.mojang.logging.LogUtils;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.enchant.GunEnchantments;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.recipe.ModRecipes;
import com.tacztycoon.recipe.TaczVersionCondition;
import com.tacztycoon.registry.ModBlockEntities;
import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.registry.ModCreativeTabs;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.registry.ModFluids;
import com.tacztycoon.registry.ModItems;
import com.tacztycoon.registry.ModMenus;
import com.tacztycoon.entity.GrenadeEntity;
import com.tacztycoon.item.GrenadeItem;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * TaCZ Tycoon: an economy layer for Timeless and Classics Zero.
 * Build gun parts and ammunition on Create / Mekanism production lines,
 * sell them to an Arms Dealer and reinvest at the Shopkeeper.
 */
@Mod(TaczTycoon.MODID)
public class TaczTycoon {
    public static final String MODID = "tacztycoon";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TaczTycoon() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModFluids.FLUID_TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModEntities.ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        com.tacztycoon.registry.ModSounds.SOUNDS.register(modBus);
        com.tacztycoon.registry.ModParticles.PARTICLES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        ModRecipes.TYPES.register(modBus);
        com.tacztycoon.loot.ModLoot.FUNCTIONS.register(modBus);
        GunEnchantments.ENCHANTMENTS.register(modBus);
        CraftingHelper.register(TaczVersionCondition.Serializer.INSTANCE);
        modBus.addListener(ModEntities::registerAttributes);
        modBus.addListener(ModEntities::registerSpawns);
        modBus.addListener(this::commonSetup);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, TycoonConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, TycoonConfig.CLIENT_SPEC);

        TycoonNetwork.register();
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(com.tacztycoon.advancement.TycoonTrigger::register);
        // dispensers throw grenades
        event.enqueueWork(() -> ModItems.ITEMS.getEntries().forEach(entry -> {
            if (entry.get() instanceof GrenadeItem) {
                DispenserBlock.registerBehavior(entry.get(), new AbstractProjectileDispenseBehavior() {
                    @Override
                    protected Projectile getProjectile(Level level, Position pos, ItemStack stack) {
                        GrenadeEntity grenade = new GrenadeEntity(level, pos.x(), pos.y(), pos.z());
                        grenade.setItem(stack.copyWithCount(1));
                        return grenade;
                    }

                    @Override
                    protected float getPower() {
                        return 0.8F;
                    }
                });
            }
        }));
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
