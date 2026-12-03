package com.tacztycoon.item;

import com.tacztycoon.TaczTycoon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

public enum TycoonArmorMaterials implements ArmorMaterial {
    /** Polymer plates over gun steel. Between iron and diamond, light, with ballistic inserts. */
    TACTICAL("tactical", 25, defense(2, 6, 7, 2), 12, SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.0F, "polymer_sheet"),
    /** Tactical alloy plating. Better than diamond, heavy, strong against bullets and blasts. */
    HEAVY_TACTICAL("heavy_tactical", 37, defense(3, 6, 8, 3), 10, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.5F, 0.1F, "tactical_alloy_sheet");

    private static final Map<ArmorItem.Type, Integer> HEALTH = Map.of(ArmorItem.Type.BOOTS, 13, ArmorItem.Type.LEGGINGS, 15,
            ArmorItem.Type.CHESTPLATE, 16, ArmorItem.Type.HELMET, 11);

    private final String name;
    private final int durabilityMultiplier;
    private final Map<ArmorItem.Type, Integer> defense;
    private final int enchantability;
    private final SoundEvent sound;
    private final float toughness;
    private final float knockbackResistance;
    private final String repairItem;

    TycoonArmorMaterials(String name, int durabilityMultiplier, Map<ArmorItem.Type, Integer> defense, int enchantability,
                         SoundEvent sound, float toughness, float knockbackResistance, String repairItem) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.defense = defense;
        this.enchantability = enchantability;
        this.sound = sound;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
        this.repairItem = repairItem;
    }

    private static Map<ArmorItem.Type, Integer> defense(int boots, int legs, int chest, int helmet) {
        Map<ArmorItem.Type, Integer> m = new EnumMap<>(ArmorItem.Type.class);
        m.put(ArmorItem.Type.BOOTS, boots);
        m.put(ArmorItem.Type.LEGGINGS, legs);
        m.put(ArmorItem.Type.CHESTPLATE, chest);
        m.put(ArmorItem.Type.HELMET, helmet);
        return m;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return HEALTH.get(type) * durabilityMultiplier;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return defense.get(type);
    }

    @Override
    public int getEnchantmentValue() {
        return enchantability;
    }

    @Override
    public SoundEvent getEquipSound() {
        return sound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(TaczTycoon.MODID, repairItem));
        return item == null ? Ingredient.EMPTY : Ingredient.of(item);
    }

    @Override
    public String getName() {
        return TaczTycoon.MODID + ":" + name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
