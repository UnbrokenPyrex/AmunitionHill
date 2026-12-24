package com.tacztycoon.enchant;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Enchantments for TaCZ guns. Get them as books (enchanting table, librarians, the Shopkeeper, the Arms Fabricator) and apply with an anvil. */
public final class GunEnchantments {
    public static final EnchantmentCategory GUN = EnchantmentCategory.create("TACZTYCOON_GUN", TaczCompat::isGun);
    public static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, TaczTycoon.MODID);

    /** +8% bullet damage per level. */
    public static final RegistryObject<Enchantment> FIREPOWER = register("firepower", Enchantment.Rarity.COMMON, 5, 1, 10, false, null);
    /** +15% damage per level against targets under 35% health. */
    public static final RegistryObject<Enchantment> EXECUTIONER = register("executioner", Enchantment.Rarity.UNCOMMON, 3, 8, 10, false, null);
    /** Up to +15% damage per level at 48+ blocks. */
    public static final RegistryObject<Enchantment> LONG_SHOT = register("long_shot", Enchantment.Rarity.UNCOMMON, 3, 10, 10, false, "range");
    /** +12% damage per level within 8 blocks. */
    public static final RegistryObject<Enchantment> POINT_BLANK = register("point_blank", Enchantment.Rarity.UNCOMMON, 3, 10, 10, false, "range");
    /** Sets targets on fire. */
    public static final RegistryObject<Enchantment> INCENDIARY = register("incendiary", Enchantment.Rarity.RARE, 2, 15, 15, false, "element");
    /** Slows targets. */
    public static final RegistryObject<Enchantment> FROSTBITE = register("frostbite", Enchantment.Rarity.RARE, 2, 15, 15, false, "element");
    /** Poisons targets. */
    public static final RegistryObject<Enchantment> TOXIC = register("toxic", Enchantment.Rarity.RARE, 2, 15, 15, false, "element");
    /** Heals the shooter by 3% of the damage dealt per level. */
    public static final RegistryObject<Enchantment> LIFESTEAL = register("lifesteal", Enchantment.Rarity.RARE, 3, 15, 12, false, null);
    /** Kills can drop rounds of the gun's own ammo. */
    public static final RegistryObject<Enchantment> SCAVENGER = register("scavenger", Enchantment.Rarity.UNCOMMON, 3, 10, 10, false, null);
    /** Hostile kills pay cash. */
    public static final RegistryObject<Enchantment> BOUNTY_HUNTER = register("bounty_hunter", Enchantment.Rarity.RARE, 3, 15, 12, false, null);
    /** +20% damage per level against what comes out of Dusk Legion's gates (its dead, beasts and masters). */
    public static final RegistryObject<Enchantment> GATEBANE = register("gatebane", Enchantment.Rarity.RARE, 3, 15, 12, false, null);
    /** Treasure: hits may call down lightning. */
    public static final RegistryObject<Enchantment> THUNDERSTRIKE = register("thunderstrike", Enchantment.Rarity.VERY_RARE, 2, 25, 20, true, null);

    private GunEnchantments() {
    }

    private static RegistryObject<Enchantment> register(String name, Enchantment.Rarity rarity, int maxLevel, int baseCost,
                                                         int costPerLevel, boolean treasure, String group) {
        return ENCHANTMENTS.register(name, () -> new GunEnchantment(rarity, maxLevel, baseCost, costPerLevel, treasure, group));
    }
}
