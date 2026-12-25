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
    public static final RegistryObject<Block> ARMS_RECYCLER = machine("arms_recycler", MachineType.ARMS_RECYCLER);
    public static final RegistryObject<Block> ORDNANCE_PRESS = machine("ordnance_press", MachineType.ORDNANCE_PRESS);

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

    // base defence
    public static final RegistryObject<Block> BARBED_WIRE = BLOCKS.register("barbed_wire",
            () -> new com.tacztycoon.defence.BarbedWireBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).noCollission()
                    .strength(1.0F, 2.0F).sound(SoundType.CHAIN).noOcclusion().forceSolidOn()));
    public static final RegistryObject<Block> SANDBAGS = BLOCKS.register("sandbags",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 30.0F).sound(SoundType.SAND)));
    public static final RegistryObject<Block> WOODEN_BARRICADE = BLOCKS.register("wooden_barricade",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 30.0F).sound(SoundType.WOOD).ignitedByLava()));
    public static final RegistryObject<Block> REINFORCED_CONCRETE = BLOCKS.register("reinforced_concrete",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(6.0F, 1200.0F).sound(SoundType.STONE)));
    public static final RegistryObject<Block> STEEL_GATE = BLOCKS.register("steel_gate",
            () -> new com.tacztycoon.defence.SteelGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops().strength(8.0F, 1200.0F).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Block> LANDMINE = BLOCKS.register("landmine",
            () -> new com.tacztycoon.defence.LandmineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).noCollission()
                    .strength(0.5F, 0.5F).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Block> CLAYMORE = BLOCKS.register("claymore",
            () -> new com.tacztycoon.defence.ClaymoreBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).noCollission()
                    .strength(0.5F, 0.5F).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    /** The light a Tactical Flashlight throws (no item; it removes itself). */
    public static final RegistryObject<Block> FLASHLIGHT_GLOW = BLOCKS.register("flashlight_glow",
            com.tacztycoon.nightops.FlashlightGlowBlock::new);
    public static final RegistryObject<Block> SPOTLIGHT = BLOCKS.register("spotlight",
            () -> new com.tacztycoon.defence.SpotlightBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(com.tacztycoon.defence.SpotlightBlock.LIT) ? 15 : 0)));

    public static final RegistryObject<Block> TESLA_COIL = BLOCKS.register("tesla_coil",
            () -> new com.tacztycoon.defence.TeslaCoilBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(com.tacztycoon.defence.TeslaCoilBlock.LIT) ? 9 : 0)));

    // world events
    public static final RegistryObject<Block> SUPPLY_CRATE = BLOCKS.register("supply_crate",
            () -> new com.tacztycoon.worldevent.SupplyCrateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .instrument(NoteBlockInstrument.BASS).strength(2.5F, 6.0F).sound(SoundType.WOOD).noLootTable()
                    .lightLevel(s -> s.getValue(com.tacztycoon.worldevent.SupplyCrateBlock.SIGNAL) ? 9 : 0)));
    public static final RegistryObject<Block> ZOMBIE_NEST = BLOCKS.register("zombie_nest",
            () -> new com.tacztycoon.worldevent.ZombieNestBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0F, 9.0F).sound(SoundType.SCULK).noLootTable().noOcclusion().lightLevel(s -> 6)));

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
