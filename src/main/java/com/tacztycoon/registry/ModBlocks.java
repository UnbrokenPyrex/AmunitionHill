package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.block.ShippingCrateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, TaczTycoon.MODID);

    public static final RegistryObject<Block> SHIPPING_CRATE = BLOCKS.register("shipping_crate",
            () -> new ShippingCrateBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F, 6.0F)
                    .sound(SoundType.WOOD)));

    private ModBlocks() {
    }
}
