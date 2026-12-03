package com.tacztycoon.item;

import com.tacztycoon.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Reusable gun blueprint: {Gun:"tacz:ak47", Tier:2}. Put it in an Arms Fabricator next to the parts to build
 * that gun without the extra materials a mechanical crafter needs. It is never used up.
 */
public class BlueprintItem extends Item {
    public static final String GUN = "Gun";
    public static final String TIER = "Tier";
    private static final String[] TIER_NAMES = {"", "scrap", "standard", "military", "elite", "legendary"};

    public BlueprintItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(String gunId, int tier) {
        ItemStack stack = new ItemStack(ModItems.BLUEPRINT.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(GUN, gunId);
        tag.putInt(TIER, tier);
        return stack;
    }

    @Nullable
    public static ResourceLocation gun(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(GUN) ? ResourceLocation.tryParse(tag.getString(GUN)) : null;
    }

    public static int tier(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getInt(TIER) : 0;
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation id = gun(stack);
        if (id == null) {
            return super.getName(stack);
        }
        Component gunName = Component.translatable(id.getNamespace() + ".gun." + id.getPath() + ".name");
        MutableComponent name = Component.translatable("item.tacztycoon.blueprint.named", gunName);
        return tier(stack) >= 5 ? name.withStyle(ChatFormatting.GOLD) : name;
    }

    @Override
    public Rarity getRarity(ItemStack stack) {
        return switch (tier(stack)) {
            case 2 -> Rarity.UNCOMMON;
            case 3 -> Rarity.RARE;
            case 4, 5 -> Rarity.EPIC;
            default -> Rarity.COMMON;
        };
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return tier(stack) >= 5;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int tier = tier(stack);
        if (tier > 0 && tier < TIER_NAMES.length) {
            tooltip.add(Component.translatable("tooltip.tacztycoon.blueprint_tier." + TIER_NAMES[tier]).withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("item.tacztycoon.blueprint.desc").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
