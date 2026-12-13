package com.tacztycoon.vehicle;

import com.tacztycoon.TaczTycoon;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Crew inside the armour don't take bullets, blasts or knocks; the vehicle soaks them instead. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VehicleEvents {
    private VehicleEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity rider = event.getEntity();
        if (!(rider.getVehicle() instanceof VehicleEntity v)) {
            return;
        }
        DamageSource src = event.getSource();
        // riders never suffocate in the hull or take fall damage from bumps
        if (src.is(DamageTypes.IN_WALL) || src.is(DamageTypes.FALL) || src.is(DamageTypes.FLY_INTO_WALL)) {
            event.setCanceled(true);
            return;
        }
        int seat = v.seatOf(rider);
        boolean shielded = seat < v.seats().size() && v.seats().get(seat).shielded();
        if (!shielded) {
            return;
        }
        Entity attacker = src.getEntity();
        if (attacker != null && attacker.getVehicle() == v) {
            event.setCanceled(true);
            return;
        }
        if (src.is(DamageTypeTags.IS_EXPLOSION) || src.is(DamageTypeTags.IS_PROJECTILE) || VehicleEntity.isBullet(src)
                || src.getDirectEntity() instanceof LivingEntity) {
            event.setCanceled(true);
            if (!rider.level().isClientSide && !src.is(DamageTypeTags.IS_EXPLOSION)) {
                v.hurt(src, event.getAmount());
            }
        }
    }
}
