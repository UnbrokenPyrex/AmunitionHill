package com.tacztycoon.event;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.enchant.GunEnchantEvents;
import com.tacztycoon.item.TacticalArmorItem;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tactical armour: cuts TaCZ bullet damage and explosion damage; the heavy helmet gives night vision. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class ArmorEvents {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final float MAX_REDUCTION = 0.6F;

    private ArmorEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        boolean bullet = GunEnchantEvents.isBullet(event.getSource());
        boolean blast = event.getSource().is(DamageTypeTags.IS_EXPLOSION);
        if (!bullet && !blast) {
            return;
        }
        float reduction = 0.0F;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = target.getItemBySlot(slot);
            if (stack.getItem() instanceof TacticalArmorItem armor) {
                reduction += bullet ? armor.bulletResistance() : armor.blastResistance();
            }
        }
        if (reduction > 0) {
            event.setAmount(event.getAmount() * (1.0F - Math.min(MAX_REDUCTION, reduction)));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide || player.tickCount % 40 != 0) {
            return;
        }
        if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalArmorItem helmet && helmet.nightVision()) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
        }
    }
}
