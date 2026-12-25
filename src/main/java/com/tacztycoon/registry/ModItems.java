package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.item.BlueprintItem;
import com.tacztycoon.item.DescribedBlockItem;
import com.tacztycoon.item.NpcContractItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, TaczTycoon.MODID);

    public static final RegistryObject<Item> ARMS_DEALER_CONTRACT = ITEMS.register("arms_dealer_contract",
            () -> new NpcContractItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), ModEntities.ARMS_DEALER));
    public static final RegistryObject<Item> SHOPKEEPER_CONTRACT = ITEMS.register("shopkeeper_contract",
            () -> new NpcContractItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), ModEntities.SHOPKEEPER));
    public static final RegistryObject<Item> SHIPPING_CRATE = ITEMS.register("shipping_crate",
            () -> new DescribedBlockItem(ModBlocks.SHIPPING_CRATE.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ARMS_DEALER_SPAWN_EGG = ITEMS.register("arms_dealer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ARMS_DEALER, 0x1C1D22, 0xA3201C, new Item.Properties()));
    public static final RegistryObject<Item> SHOPKEEPER_SPAWN_EGG = ITEMS.register("shopkeeper_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SHOPKEEPER, 0xD9CFB8, 0x2F7D3A, new Item.Properties()));

    public static final RegistryObject<Item> ARMS_FOUNDRY = blockItem("arms_foundry", ModBlocks.ARMS_FOUNDRY);
    public static final RegistryObject<Item> RIFLING_LATHE = blockItem("rifling_lathe", ModBlocks.RIFLING_LATHE);
    public static final RegistryObject<Item> CARTRIDGE_LOADER = blockItem("cartridge_loader", ModBlocks.CARTRIDGE_LOADER);
    public static final RegistryObject<Item> ARMS_FABRICATOR = blockItem("arms_fabricator", ModBlocks.ARMS_FABRICATOR);
    public static final RegistryObject<Item> COMBUSTION_GENERATOR = blockItem("combustion_generator", ModBlocks.COMBUSTION_GENERATOR);
    public static final RegistryObject<Item> VEHICLE_BAY = blockItem("vehicle_bay", ModBlocks.VEHICLE_BAY);
    public static final RegistryObject<Item> ARMS_RECYCLER = blockItem("arms_recycler", ModBlocks.ARMS_RECYCLER);
    public static final RegistryObject<Item> ORDNANCE_PRESS = blockItem("ordnance_press", ModBlocks.ORDNANCE_PRESS);
    public static final RegistryObject<Item> GUNSMITH_BENCH = ITEMS.register("gunsmith_bench",
            () -> new DescribedBlockItem(ModBlocks.GUNSMITH_BENCH.get(), new Item.Properties()));
    public static final RegistryObject<Item> DRAFTING_TABLE = ITEMS.register("drafting_table",
            () -> new DescribedBlockItem(ModBlocks.DRAFTING_TABLE.get(), new Item.Properties()));
    public static final RegistryObject<Item> CHLOROPHYTE_ORE = ITEMS.register("chlorophyte_ore",
            () -> new DescribedBlockItem(ModBlocks.CHLOROPHYTE_ORE.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> DEEPSLATE_CHLOROPHYTE_ORE = ITEMS.register("deepslate_chlorophyte_ore",
            () -> new DescribedBlockItem(ModBlocks.DEEPSLATE_CHLOROPHYTE_ORE.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> CHLOROPHYTE_BLOCK = ITEMS.register("chlorophyte_block",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.CHLOROPHYTE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BLUEPRINT = ITEMS.register("blueprint",
            () -> new BlueprintItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> GUNMETAL_CASING = ITEMS.register("gunmetal_casing",
            () -> new DescribedBlockItem(ModBlocks.GUNMETAL_CASING.get(), new Item.Properties()));
    public static final RegistryObject<Item> ARMS_MACHINERY = ITEMS.register("arms_machinery",
            () -> new DescribedBlockItem(ModBlocks.ARMS_MACHINERY.get(), new Item.Properties()));
    public static final RegistryObject<Item> POWER_COIL = ITEMS.register("power_coil",
            () -> new DescribedBlockItem(ModBlocks.POWER_COIL.get(), new Item.Properties()));
    public static final RegistryObject<Item> GUNSMITH_WRENCH = ITEMS.register("gunsmith_wrench",
            () -> new com.tacztycoon.item.GunsmithWrenchItem(new Item.Properties().durability(512).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> TYCOON_TABLET = ITEMS.register("tycoon_tablet",
            () -> new com.tacztycoon.item.TycoonTabletItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> TYCOON_MANUAL = ITEMS.register("tycoon_manual",
            () -> new com.tacztycoon.item.TycoonManualItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> SENTRY_TURRET = ITEMS.register("sentry_turret",
            () -> new DescribedBlockItem(ModBlocks.SENTRY_TURRET.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ORDER_BOARD = ITEMS.register("order_board",
            () -> new DescribedBlockItem(ModBlocks.ORDER_BOARD.get(), new Item.Properties()));
    public static final RegistryObject<Item> TRADING_POST = ITEMS.register("trading_post",
            () -> new DescribedBlockItem(ModBlocks.TRADING_POST.get(), new Item.Properties()));
    public static final RegistryObject<Item> SALES_LICENSE_BRONZE = license("sales_license_bronze", com.tacztycoon.economy.Licenses.SALES, 1, Rarity.UNCOMMON);
    public static final RegistryObject<Item> SALES_LICENSE_SILVER = license("sales_license_silver", com.tacztycoon.economy.Licenses.SALES, 2, Rarity.RARE);
    public static final RegistryObject<Item> SALES_LICENSE_GOLD = license("sales_license_gold", com.tacztycoon.economy.Licenses.SALES, 3, Rarity.EPIC);
    public static final RegistryObject<Item> BOUNTY_LICENSE = license("bounty_license", com.tacztycoon.economy.Licenses.BOUNTY, 1, Rarity.RARE);
    public static final RegistryObject<Item> LOGISTICS_LICENSE = license("logistics_license", com.tacztycoon.economy.Licenses.LOGISTICS, 1, Rarity.RARE);
    public static final RegistryObject<Item> CONTRACTOR_LICENSE = license("contractor_license", com.tacztycoon.economy.Licenses.CONTRACTOR, 1, Rarity.RARE);
    public static final RegistryObject<Item> DEFENCE_LICENSE = license("defence_license", com.tacztycoon.economy.Licenses.DEFENCE, 1, Rarity.RARE);

    /** The quest book (Field Ops tablet). */
    public static final RegistryObject<Item> QUEST_LOG = ITEMS.register("quest_log",
            () -> new com.tacztycoon.quest.QuestLogItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    // Operation Last Stand
    public static final RegistryObject<Item> INTEL_DOSSIER = ITEMS.register("intel_dossier",
            () -> new com.tacztycoon.finale.IntelItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> EVAC_CODES = ITEMS.register("evac_codes",
            () -> new com.tacztycoon.item.TycoonItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 0, true));
    public static final RegistryObject<Item> EVAC_BEACON = ITEMS.register("evac_beacon",
            () -> new DescribedBlockItem(ModBlocks.EVAC_BEACON.get(), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> LAST_STAND_MEDAL = ITEMS.register("last_stand_medal",
            () -> new com.tacztycoon.item.TycoonItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), 0, true) {
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    // base defence and world events
    public static final RegistryObject<Item> BARBED_WIRE = described("barbed_wire", ModBlocks.BARBED_WIRE);
    public static final RegistryObject<Item> SANDBAGS = described("sandbags", ModBlocks.SANDBAGS);
    public static final RegistryObject<Item> WOODEN_BARRICADE = described("wooden_barricade", ModBlocks.WOODEN_BARRICADE);
    public static final RegistryObject<Item> REINFORCED_CONCRETE = described("reinforced_concrete", ModBlocks.REINFORCED_CONCRETE);
    public static final RegistryObject<Item> STEEL_GATE = ITEMS.register("steel_gate",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.STEEL_GATE.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("block.tacztycoon.steel_gate.desc")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    public static final RegistryObject<Item> LANDMINE = described("landmine", ModBlocks.LANDMINE);
    public static final RegistryObject<Item> CLAYMORE = described("claymore", ModBlocks.CLAYMORE);
    public static final RegistryObject<Item> SPOTLIGHT = described("spotlight", ModBlocks.SPOTLIGHT);
    public static final RegistryObject<Item> TESLA_COIL = described("tesla_coil", ModBlocks.TESLA_COIL);
    public static final RegistryObject<Item> SUPPLY_CRATE = described("supply_crate", ModBlocks.SUPPLY_CRATE);
    public static final RegistryObject<Item> ZOMBIE_NEST = described("zombie_nest", ModBlocks.ZOMBIE_NEST);
    public static final RegistryObject<Item> AMMO_POUCH = ITEMS.register("ammo_pouch",
            () -> new com.tacztycoon.item.AmmoPouchItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> FIELD_RADIO = ITEMS.register("field_radio",
            () -> new com.tacztycoon.worldevent.FieldRadioItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    private static RegistryObject<Item> described(String name, RegistryObject<net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new DescribedBlockItem(block.get(), new Item.Properties()));
    }

    private static RegistryObject<Item> license(String name, String perk, int level, Rarity rarity) {
        return ITEMS.register(name, () -> new com.tacztycoon.item.LicenseItem(new Item.Properties().stacksTo(1).rarity(rarity), perk, level));
    }

    static {
        for (com.tacztycoon.entity.enemy.EnemyKind kind : com.tacztycoon.entity.enemy.EnemyKind.values()) {
            ITEMS.register(kind.id + "_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.ENEMIES.get(kind), kind.eggBase, kind.eggSpots,
                    new Item.Properties()));
        }
    }

    private static RegistryObject<Item> blockItem(String name, RegistryObject<net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new net.minecraft.world.item.BlockItem(block.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    }

    static {
        // Parts, materials and ammo components are generated by tools/datagen.py.
        GeneratedItems.register(ITEMS);
    }

    private ModItems() {
    }

    public static Item byName(String path) {
        Item item = ForgeRegistries.ITEMS.getValue(TaczTycoon.id(path));
        return item == null ? Items.AIR : item;
    }
}
