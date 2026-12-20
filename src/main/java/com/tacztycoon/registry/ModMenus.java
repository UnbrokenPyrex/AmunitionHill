package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.bench.GunsmithBenchMenu;
import com.tacztycoon.drafting.DraftingTableMenu;
import com.tacztycoon.machine.GeneratorMenu;
import com.tacztycoon.machine.MachineMenu;
import com.tacztycoon.menu.SellMenu;
import com.tacztycoon.menu.ShopMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, TaczTycoon.MODID);

    public static final RegistryObject<MenuType<SellMenu>> SELL = MENUS.register("sell",
            () -> IForgeMenuType.create(SellMenu::fromNetwork));
    public static final RegistryObject<MenuType<ShopMenu>> SHOP = MENUS.register("shop",
            () -> IForgeMenuType.create(ShopMenu::fromNetwork));

    public static final RegistryObject<MenuType<MachineMenu>> MACHINE = MENUS.register("machine",
            () -> IForgeMenuType.create(MachineMenu::fromNetwork));
    public static final RegistryObject<MenuType<GeneratorMenu>> GENERATOR = MENUS.register("combustion_generator",
            () -> IForgeMenuType.create(GeneratorMenu::fromNetwork));

    public static final RegistryObject<MenuType<GunsmithBenchMenu>> GUNSMITH_BENCH = MENUS.register("gunsmith_bench",
            () -> IForgeMenuType.create(GunsmithBenchMenu::fromNetwork));

    public static final RegistryObject<MenuType<DraftingTableMenu>> DRAFTING_TABLE = MENUS.register("drafting_table",
            () -> IForgeMenuType.create(DraftingTableMenu::fromNetwork));

    public static final RegistryObject<MenuType<com.tacztycoon.turret.SentryTurretMenu>> SENTRY_TURRET = MENUS.register("sentry_turret",
            () -> IForgeMenuType.create(com.tacztycoon.turret.SentryTurretMenu::fromNetwork));

    public static final RegistryObject<MenuType<com.tacztycoon.worldevent.CrateMenu>> SUPPLY_CRATE = MENUS.register("supply_crate",
            () -> IForgeMenuType.create(com.tacztycoon.worldevent.CrateMenu::fromNetwork));
    public static final RegistryObject<MenuType<com.tacztycoon.menu.AmmoPouchMenu>> AMMO_POUCH = MENUS.register("ammo_pouch",
            () -> IForgeMenuType.create(com.tacztycoon.menu.AmmoPouchMenu::fromNetwork));

    private ModMenus() {
    }
}
