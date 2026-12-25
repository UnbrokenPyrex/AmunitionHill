package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.bench.GunsmithBenchBlockEntity;
import com.tacztycoon.block.ShippingCrateBlockEntity;
import com.tacztycoon.machine.GeneratorBlockEntity;
import com.tacztycoon.machine.MachineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, TaczTycoon.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ShippingCrateBlockEntity>> SHIPPING_CRATE =
            BLOCK_ENTITIES.register("shipping_crate",
                    () -> BlockEntityType.Builder.of(ShippingCrateBlockEntity::new, ModBlocks.SHIPPING_CRATE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<MachineBlockEntity>> MACHINE =
            BLOCK_ENTITIES.register("machine",
                    () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                            ModBlocks.ARMS_FOUNDRY.get(), ModBlocks.RIFLING_LATHE.get(),
                            ModBlocks.CARTRIDGE_LOADER.get(), ModBlocks.ARMS_FABRICATOR.get(), ModBlocks.VEHICLE_BAY.get(),
                            ModBlocks.ARMS_RECYCLER.get(), ModBlocks.ORDNANCE_PRESS.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<GeneratorBlockEntity>> GENERATOR =
            BLOCK_ENTITIES.register("combustion_generator",
                    () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, ModBlocks.COMBUSTION_GENERATOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<GunsmithBenchBlockEntity>> GUNSMITH_BENCH =
            BLOCK_ENTITIES.register("gunsmith_bench",
                    () -> BlockEntityType.Builder.of(GunsmithBenchBlockEntity::new, ModBlocks.GUNSMITH_BENCH.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.tacztycoon.multiblock.MultiblockCoreBlockEntity>> MULTIBLOCK_CORE =
            BLOCK_ENTITIES.register("multiblock_core",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.multiblock.MultiblockCoreBlockEntity::new,
                            ModBlocks.INDUSTRIAL_FOUNDRY.get(), ModBlocks.PRECISION_LATHE.get(),
                            ModBlocks.AMMUNITION_PLANT.get(), ModBlocks.ASSEMBLY_LINE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.tacztycoon.multiblock.MultiblockPartBlockEntity>> MULTIBLOCK_PART =
            BLOCK_ENTITIES.register("multiblock_part",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.multiblock.MultiblockPartBlockEntity::new,
                            ModBlocks.MULTIBLOCK_PART.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.tacztycoon.defence.TeslaCoilBlockEntity>> TESLA_COIL =
            BLOCK_ENTITIES.register("tesla_coil",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.defence.TeslaCoilBlockEntity::new, ModBlocks.TESLA_COIL.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.tacztycoon.defence.SpotlightBlockEntity>> SPOTLIGHT =
            BLOCK_ENTITIES.register("spotlight",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.defence.SpotlightBlockEntity::new, ModBlocks.SPOTLIGHT.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.tacztycoon.worldevent.SupplyCrateBlockEntity>> SUPPLY_CRATE =
            BLOCK_ENTITIES.register("supply_crate",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.worldevent.SupplyCrateBlockEntity::new, ModBlocks.SUPPLY_CRATE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.tacztycoon.worldevent.ZombieNestBlockEntity>> ZOMBIE_NEST =
            BLOCK_ENTITIES.register("zombie_nest",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.worldevent.ZombieNestBlockEntity::new, ModBlocks.ZOMBIE_NEST.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.tacztycoon.turret.SentryTurretBlockEntity>> SENTRY_TURRET =
            BLOCK_ENTITIES.register("sentry_turret",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.turret.SentryTurretBlockEntity::new, ModBlocks.SENTRY_TURRET.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.tacztycoon.drafting.DraftingTableBlockEntity>> DRAFTING_TABLE =
            BLOCK_ENTITIES.register("drafting_table",
                    () -> BlockEntityType.Builder.of(com.tacztycoon.drafting.DraftingTableBlockEntity::new, ModBlocks.DRAFTING_TABLE.get()).build(null));

    private ModBlockEntities() {
    }
}
