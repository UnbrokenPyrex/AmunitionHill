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

    private DLEntities() {
    }
}
