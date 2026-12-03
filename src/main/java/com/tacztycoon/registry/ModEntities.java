package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.ArmsDealerEntity;
import com.tacztycoon.entity.GrenadeEntity;
import com.tacztycoon.entity.ShopkeeperEntity;
import com.tacztycoon.entity.TycoonNpc;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TaczTycoon.MODID);

    public static final RegistryObject<EntityType<ArmsDealerEntity>> ARMS_DEALER = ENTITY_TYPES.register("arms_dealer",
            () -> EntityType.Builder.<ArmsDealerEntity>of(ArmsDealerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(TaczTycoon.id("arms_dealer").toString()));

    public static final RegistryObject<EntityType<ShopkeeperEntity>> SHOPKEEPER = ENTITY_TYPES.register("shopkeeper",
            () -> EntityType.Builder.<ShopkeeperEntity>of(ShopkeeperEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(TaczTycoon.id("shopkeeper").toString()));

    public static final RegistryObject<EntityType<GrenadeEntity>> GRENADE = ENTITY_TYPES.register("grenade",
            () -> EntityType.Builder.<GrenadeEntity>of(GrenadeEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(5)
                    .build(TaczTycoon.id("grenade").toString()));

    private ModEntities() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ARMS_DEALER.get(), TycoonNpc.createAttributes().build());
        event.put(SHOPKEEPER.get(), TycoonNpc.createAttributes().build());
    }
}
