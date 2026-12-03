package com.tacztycoon.enchant;

import com.tacztycoon.compat.TaczCompat;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import javax.annotation.Nullable;

/** An enchantment for TaCZ guns. Effects are applied in {@link GunEnchantEvents} when a bullet hits. */
public class GunEnchantment extends Enchantment {
    private final int maxLevel;
    private final int baseCost;
    private final int costPerLevel;
    private final boolean treasure;
    @Nullable
    private final String exclusiveGroup;

    public GunEnchantment(Rarity rarity, int maxLevel, int baseCost, int costPerLevel, boolean treasure, @Nullable String exclusiveGroup) {
        super(rarity, GunEnchantments.GUN, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        this.maxLevel = maxLevel;
        this.baseCost = baseCost;
        this.costPerLevel = costPerLevel;
        this.treasure = treasure;
        this.exclusiveGroup = exclusiveGroup;
    }

    @Override
    public int getMaxLevel() {
        return maxLevel;
    }

    @Override
    public int getMinCost(int level) {
        return baseCost + (level - 1) * costPerLevel;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 30;
    }

    @Override
    public boolean isTreasureOnly() {
        return treasure;
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        if (other instanceof GunEnchantment g && exclusiveGroup != null && exclusiveGroup.equals(g.exclusiveGroup)) {
            return false;
        }
        return super.checkCompatibility(other);
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        return TaczCompat.isGun(stack);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return TaczCompat.isGun(stack);
    }

    @Override
    public boolean isAllowedOnBooks() {
        return true;
    }
}
