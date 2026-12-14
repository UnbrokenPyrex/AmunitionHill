package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.bench.GunsmithBenchBlock;
import com.tacztycoon.drafting.DraftingTableBlock;
import com.tacztycoon.block.ChlorophyteOreBlock;
import com.tacztycoon.block.ShippingCrateBlock;
import com.tacztycoon.machine.MachineBlock;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.multiblock.MultiblockCoreBlock;
import com.tacztycoon.multiblock.MultiblockPartBlock;
import com.tacztycoon.multiblock.MultiblockType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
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
    public static final RegistryObject<Block> VEHICLE_BAY = machine("vehicle_bay", MachineType.VEHICLE_BAY);

    public static final RegistryObject<Block> GUNSMITH_BENCH = BLOCKS.register("gunsmith_bench",
            () -> new GunsmithBenchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> DRAFTING_TABLE = BLOCKS.register("drafting_table",
            () -> new DraftingTableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> CHLOROPHYTE_ORE = BLOCKS.register("chlorophyte_ore",
            () -> new ChlorophyteOreBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(4.0F, 4.0F).lightLevel(s -> 3)));
    public static final RegistryObject<Block> DEEPSLATE_CHLOROPHYTE_ORE = BLOCKS.register("deepslate_chlorophyte_ore",
            () -> new ChlorophyteOreBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(5.5F, 4.0F).sound(SoundType.DEEPSLATE).lightLevel(s -> 3)));
    public static final RegistryObject<Block> CHLOROPHYTE_BLOCK = BLOCKS.register("chlorophyte_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.EMERALD).requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL)));
    public static final RegistryObject<LiquidBlock> MOLTEN_CHLOROPHYTE = BLOCKS.register("molten_chlorophyte",
            () -> new LiquidBlock(ModFluids.MOLTEN_CHLOROPHYTE, BlockBehaviour.Properties.copy(Blocks.LAVA).noLootTable()));

    // multiblock building blocks and the formed pieces
    public static final RegistryObject<Block> GUNMETAL_CASING = BLOCKS.register("gunmetal_casing",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops()
                    .strength(5.0F, 9.0F).sound(SoundType.METAL)));
    public static final RegistryObject<Block> ARMS_MACHINERY = BLOCKS.register("arms_machinery",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).requiresCorrectToolForDrops()
                    .strength(5.0F, 9.0F).sound(SoundType.METAL)));
    public static final RegistryObject<Block> POWER_COIL = BLOCKS.register("power_coil",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).requiresCorrectToolForDrops()
                    .strength(5.0F, 9.0F).sound(SoundType.METAL).lightLevel(s -> 4)));
    public static final RegistryObject<Block> INDUSTRIAL_FOUNDRY = core("industrial_foundry", MultiblockType.INDUSTRIAL_FOUNDRY);
    public static final RegistryObject<Block> PRECISION_LATHE = core("precision_lathe", MultiblockType.PRECISION_LATHE);
    public static final RegistryObject<Block> AMMUNITION_PLANT = core("ammunition_plant", MultiblockType.AMMUNITION_PLANT);
    public static final RegistryObject<Block> ASSEMBLY_LINE = core("assembly_line", MultiblockType.ASSEMBLY_LINE);
    public static final RegistryObject<Block> MULTIBLOCK_PART = BLOCKS.register("multiblock_part",
            () -> new MultiblockPartBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F)
                    .sound(SoundType.METAL).noOcclusion().noLootTable().isViewBlocking((s, l, p) -> false)));

    // defence and trade
    public static final RegistryObject<Block> SENTRY_TURRET = BLOCKS.register("sentry_turret",
            () -> new com.tacztycoon.turret.SentryTurretBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(4.0F, 12.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> ORDER_BOARD = BLOCKS.register("order_board",
            () -> new com.tacztycoon.block.TradeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion(), com.tacztycoon.block.TradeBlock.Kind.ORDER_BOARD));
    public static final RegistryObject<Block> TRADING_POST = BLOCKS.register("trading_post",
            () -> new com.tacztycoon.block.TradeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5F, 3.0F).sound(SoundType.WOOD).noOcclusion(), com.tacztycoon.block.TradeBlock.Kind.TRADING_POST));

    /** Operation Last Stand: calls the final siege. Hard to break, does not burn. */
    public static final RegistryObject<Block> EVAC_BEACON = BLOCKS.register("evac_beacon",
            () -> new com.tacztycoon.finale.EvacBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(8.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> 7)));

    private static RegistryObject<Block> core(String name, MultiblockType type) {
        return BLOCKS.register(name, () -> new MultiblockCoreBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion().noLootTable()
                .isViewBlocking((s, l, p) -> false)
                .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 10 : 0), type));
    }

    private static RegistryObject<Block> machine(String name, MachineType type) {
        return BLOCKS.register(name, () -> new MachineBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 10 : 0), type));
    }

    private ModBlocks() {
    }
}
