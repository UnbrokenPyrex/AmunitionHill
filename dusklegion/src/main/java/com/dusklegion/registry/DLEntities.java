package com.dusklegion.registry;

import com.dusklegion.DuskLegion;
import com.dusklegion.echo.EchoEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class DLEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DuskLegion.MODID);

    public static final RegistryObject<EntityType<EchoEntity>> ECHO = ENTITIES.register("echo",
            () -> EntityType.Builder.<EchoEntity>of(EchoEntity::new, MobCategory.MISC).sized(0.8F, 1.8F).clientTrackingRange(8)
                    .updateInterval(20).noSummon().fireImmune().build("echo"));

    public static final RegistryObject<EntityType<com.dusklegion.gate.GateEntity>> GATE = ENTITIES.register("gate",
            () -> EntityType.Builder.<com.dusklegion.gate.GateEntity>of(com.dusklegion.gate.GateEntity::new, MobCategory.MISC).sized(2.4F, 4.2F)
                    .clientTrackingRange(16).updateInterval(40).noSummon().fireImmune().build("gate"));

    private DLEntities() {
    }
}
