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

    public static final RegistryObject<EntityType<com.dusklegion.boss.PaleKnight>> PALE_KNIGHT = ENTITIES.register("pale_knight",
            () -> EntityType.Builder.<com.dusklegion.boss.PaleKnight>of(com.dusklegion.boss.PaleKnight::new, MobCategory.MONSTER).sized(1.4F, 3.1F)
                    .clientTrackingRange(10).build("pale_knight"));
    public static final RegistryObject<EntityType<com.dusklegion.boss.Sunscarred>> SUNSCARRED = ENTITIES.register("sunscarred",
            () -> EntityType.Builder.<com.dusklegion.boss.Sunscarred>of(com.dusklegion.boss.Sunscarred::new, MobCategory.MONSTER).sized(1.9F, 3.6F)
                    .clientTrackingRange(10).fireImmune().build("sunscarred"));
    public static final RegistryObject<EntityType<com.dusklegion.boss.HollowChoir>> HOLLOW_CHOIR = ENTITIES.register("hollow_choir",
            () -> EntityType.Builder.<com.dusklegion.boss.HollowChoir>of(com.dusklegion.boss.HollowChoir::new, MobCategory.MONSTER).sized(1.2F, 3.2F)
                    .clientTrackingRange(10).build("hollow_choir"));
    public static final RegistryObject<EntityType<com.dusklegion.boss.ChoirOrb>> CHOIR_ORB = ENTITIES.register("choir_orb",
            () -> EntityType.Builder.<com.dusklegion.boss.ChoirOrb>of(com.dusklegion.boss.ChoirOrb::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(6).updateInterval(2).noSummon().build("choir_orb"));

    private DLEntities() {
    }
}
