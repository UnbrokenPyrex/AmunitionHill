package com.dusklegion.registry;

import com.dusklegion.DuskLegion;
import com.dusklegion.item.TomeItem;
import com.dusklegion.item.UmbraDraughtItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class DLItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, DuskLegion.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DuskLegion.MODID);

    /** Drink to refill 60 Umbra. */
    public static final RegistryObject<Item> UMBRA_DRAUGHT = ITEMS.register("umbra_draught",
            () -> new UmbraDraughtItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    /** Read to take back every stat point and spend them again. */
    public static final RegistryObject<Item> TOME_OF_UNMAKING = ITEMS.register("tome_of_unmaking",
            () -> new TomeItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** A gate master's sigil: feed it to a shadow. */
    public static final RegistryObject<Item> GATE_SIGIL = ITEMS.register("gate_sigil",
            () -> new com.dusklegion.item.GateSigilItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.dusklegion"))
            .icon(() -> new ItemStack(UMBRA_DRAUGHT.get()))
            .displayItems((params, out) -> {
                out.accept(UMBRA_DRAUGHT.get());
                out.accept(TOME_OF_UNMAKING.get());
                for (com.dusklegion.gate.GateTier t : com.dusklegion.gate.GateTier.values()) {
                    out.accept(com.dusklegion.item.GateSigilItem.of(GATE_SIGIL.get(), t));
                }
            }).build());

    private DLItems() {
    }
}
