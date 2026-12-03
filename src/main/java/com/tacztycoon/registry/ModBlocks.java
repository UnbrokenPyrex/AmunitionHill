package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.block.ShippingCrateBlock;
import com.tacztycoon.machine.MachineBlock;
import com.tacztycoon.machine.MachineType;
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

    public static final RegistryObject<Block> ARMS_FOUNDRY = machine("arms_foundry", MachineType.ARMS_FOUNDRY);
    public static final RegistryObject<Block> RIFLING_LATHE = machine("rifling_lathe", MachineType.RIFLING_LATHE);
    public static final RegistryObject<Block> CARTRIDGE_LOADER = machine("cartridge_loader", MachineType.CARTRIDGE_LOADER);
    public static final RegistryObject<Block> ARMS_FABRICATOR = machine("arms_fabricator", MachineType.ARMS_FABRICATOR);
    public static final RegistryObject<Block> COMBUSTION_GENERATOR = machine("combustion_generator", null);

    private static RegistryObject<Block> machine(String name, MachineType type) {
        return BLOCKS.register(name, () -> new MachineBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 10 : 0), type));
    }

    private ModBlocks() {
    }
}
