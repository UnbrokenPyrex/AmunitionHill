package com.tacztycoon.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Armour with ballistic and blast inserts: each piece cuts TaCZ bullet damage and explosion damage by a share. */
public class TacticalArmorItem extends ArmorItem {
    private final float bulletResistance;
    private final float blastResistance;
    private final boolean nightVision;

    public TacticalArmorItem(ArmorMaterial material, Type type, Properties properties, float bulletResistance, float blastResistance,
                             boolean nightVision) {
        super(material, type, properties);
        this.bulletResistance = bulletResistance;
        this.blastResistance = blastResistance;
        this.nightVision = nightVision;
    }

    public float bulletResistance() {
        return bulletResistance;
    }

    public float blastResistance() {
        return blastResistance;
    }

    public boolean nightVision() {
        return nightVision;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tacztycoon.bullet_resistance", Math.round(bulletResistance * 100))
                .withStyle(ChatFormatting.BLUE));
        if (blastResistance > 0) {
            tooltip.add(Component.translatable("tooltip.tacztycoon.blast_resistance", Math.round(blastResistance * 100))
                    .withStyle(ChatFormatting.BLUE));
        }
        if (nightVision) {
            tooltip.add(Component.translatable("tooltip.tacztycoon.night_vision").withStyle(ChatFormatting.BLUE));
        }
    }
}
