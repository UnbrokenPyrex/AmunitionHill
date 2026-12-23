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

    /** Mana cores, one per kind of gate: what its dead leave behind. */
    public static final RegistryObject<Item>[] CORES = cores();

    @SuppressWarnings("unchecked")
    private static RegistryObject<Item>[] cores() {
        com.dusklegion.gate.GateTier[] tiers = com.dusklegion.gate.GateTier.values();
        RegistryObject<Item>[] out = new RegistryObject[tiers.length];
        Rarity[] rar = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (com.dusklegion.gate.GateTier t : tiers) {
            out[t.ordinal()] = ITEMS.register(t.id + "_core",
                    () -> new com.dusklegion.item.ManaCoreItem(t, new Item.Properties().stacksTo(64).rarity(rar[t.ordinal()])));
        }
        return out;
    }

    /** Hold up inside a gate to be pulled back out beside it. */
    public static final RegistryObject<Item> RETURN_SHARD = ITEMS.register("return_shard",
            () -> new com.dusklegion.item.ReturnShardItem(new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    /** Four hearts back, and more. */
    public static final RegistryObject<Item> HUNTER_DRAUGHT = ITEMS.register("hunter_draught",
            () -> new com.dusklegion.item.HunterDraughtItem(new Item.Properties().stacksTo(16)));
    /** Where is the nearest open gate? */
    public static final RegistryObject<Item> GATE_COMPASS = ITEMS.register("gate_compass",
            () -> new com.dusklegion.item.GateCompassItem(new Item.Properties().stacksTo(1)));

    /** A spawn egg for each of the gates' beasts. */
    public static final java.util.Map<com.dusklegion.beast.BeastKind, RegistryObject<Item>> EGGS = eggs();

    private static java.util.Map<com.dusklegion.beast.BeastKind, RegistryObject<Item>> eggs() {
        java.util.Map<com.dusklegion.beast.BeastKind, RegistryObject<Item>> out = new java.util.EnumMap<>(com.dusklegion.beast.BeastKind.class);
        for (com.dusklegion.beast.BeastKind k : com.dusklegion.beast.BeastKind.values()) {
            out.put(k, ITEMS.register(k.id + "_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(DLEntities.BEASTS.get(k), k.eggBack,
                    k.eggSpots, new Item.Properties())));
        }
        return out;
    }

    /** What the beasts leave: trophies the Tycoon market buys, and that tune a Gate Compass to their kind of gate. */
    public static final java.util.Map<String, RegistryObject<Item>> TROPHIES = trophies();

    private static java.util.Map<String, RegistryObject<Item>> trophies() {
        java.util.Map<String, RegistryObject<Item>> out = new java.util.LinkedHashMap<>();
        for (com.dusklegion.beast.BeastKind k : com.dusklegion.beast.BeastKind.values()) {
            if (!k.trophy.isEmpty() && !out.containsKey(k.trophy)) {
                Rarity r = k.health >= 40 ? Rarity.RARE : k.health >= 26 ? Rarity.UNCOMMON : Rarity.COMMON;
                out.put(k.trophy, ITEMS.register(k.trophy, () -> new com.dusklegion.item.TrophyItem(k, new Item.Properties().stacksTo(64).rarity(r))));
            }
        }
        return out;
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.dusklegion"))
            .icon(() -> new ItemStack(UMBRA_DRAUGHT.get()))
            .displayItems((params, out) -> {
                out.accept(UMBRA_DRAUGHT.get());
                out.accept(TOME_OF_UNMAKING.get());
                out.accept(RETURN_SHARD.get());
                out.accept(HUNTER_DRAUGHT.get());
                out.accept(GATE_COMPASS.get());
                for (RegistryObject<Item> c : CORES) {
                    out.accept(c.get());
                }
                for (com.dusklegion.gate.GateTier t : com.dusklegion.gate.GateTier.values()) {
                    out.accept(com.dusklegion.item.GateSigilItem.of(GATE_SIGIL.get(), t));
                }
                for (RegistryObject<Item> t : TROPHIES.values()) {
                    out.accept(t.get());
                }
                for (RegistryObject<Item> e : EGGS.values()) {
                    out.accept(e.get());
                }
            }).build());

    private DLItems() {
    }
}
