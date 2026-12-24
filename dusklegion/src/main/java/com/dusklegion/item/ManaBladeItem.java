package com.dusklegion.item;

import com.dusklegion.registry.DLItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A blade grown from mana crystal around a mana stone: it bites harder into what comes out of the gates (their dead,
 * their beasts and their masters), by the stone's rank.
 */
public class ManaBladeItem extends SwordItem {
    /** Extra damage against what lives in the gates. */
    public final float gateBonus;

    public ManaBladeItem(Tier tier, int damage, float speed, float gateBonus, Properties props) {
        super(tier, damage, speed, props);
        this.gateBonus = gateBonus;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.mana_blade.bonus", (int) gateBonus).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }

    /** The crystal blades' materials: E (a crystal knife), C (a hunter's blade) and S (the sovereign's). */
    public enum Grade implements Tier {
        CRYSTAL(2, 420, 7.0F, 2.0F, 16),
        HUNTER(3, 1500, 8.5F, 3.0F, 18),
        SOVEREIGN(4, 2600, 10.0F, 4.5F, 22);

        private final int level;
        private final int uses;
        private final float speed;
        private final float damage;
        private final int enchant;

        Grade(int level, int uses, float speed, float damage, int enchant) {
            this.level = level;
            this.uses = uses;
            this.speed = speed;
            this.damage = damage;
            this.enchant = enchant;
        }

        @Override
        public int getUses() {
            return uses;
        }

        @Override
        public float getSpeed() {
            return speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return damage;
        }

        @Override
        public int getLevel() {
            return level;
        }

        @Override
        public int getEnchantmentValue() {
            return enchant;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(DLItems.MANA_CRYSTAL.get());
        }
    }
}
