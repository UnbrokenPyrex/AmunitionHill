package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.ArmsDealerEntity;
import com.tacztycoon.entity.GrenadeEntity;
import com.tacztycoon.entity.ShopkeeperEntity;
import com.tacztycoon.entity.TycoonNpc;
import com.tacztycoon.entity.enemy.EnemyKind;
import com.tacztycoon.entity.enemy.TycoonEnemy;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;

import java.util.EnumMap;
import java.util.Map;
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

    /** A Sentry Turret's invisible gun holder (TaCZ fires guns from living entities). */
    public static final RegistryObject<EntityType<com.tacztycoon.turret.SentryGunner>> SENTRY_GUNNER = ENTITY_TYPES.register("sentry_gunner",
            () -> EntityType.Builder.<com.tacztycoon.turret.SentryGunner>of(com.tacztycoon.turret.SentryGunner::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(6)
                    .build(TaczTycoon.id("sentry_gunner").toString()));

    /** A tank shell or autocannon round. */
    public static final RegistryObject<EntityType<com.tacztycoon.vehicle.ShellEntity>> SHELL = ENTITY_TYPES.register("vehicle_shell",
            () -> EntityType.Builder.<com.tacztycoon.vehicle.ShellEntity>of(com.tacztycoon.vehicle.ShellEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build(TaczTycoon.id("vehicle_shell").toString()));

    /** Operation Last Stand: the helicopter that flies the survivors out. */
    public static final RegistryObject<EntityType<com.tacztycoon.finale.EvacHelicopter>> EVAC_HELICOPTER = ENTITY_TYPES.register("evac_helicopter",
            () -> EntityType.Builder.<com.tacztycoon.finale.EvacHelicopter>of(com.tacztycoon.finale.EvacHelicopter::new, MobCategory.MISC)
                    .sized(3.6F, 3.0F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .noSummon()
                    .fireImmune()
                    .build(TaczTycoon.id("evac_helicopter").toString()));

    /** World events: a supply crate coming down on a parachute. */
    public static final RegistryObject<EntityType<com.tacztycoon.worldevent.ParachuteCrate>> PARACHUTE_CRATE = ENTITY_TYPES.register("parachute_crate",
            () -> EntityType.Builder.<com.tacztycoon.worldevent.ParachuteCrate>of(com.tacztycoon.worldevent.ParachuteCrate::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .noSummon()
                    .build(TaczTycoon.id("parachute_crate").toString()));

    /** Fire support: the airstrike's attack jet, and its bombs (and artillery shells). */
    public static final RegistryObject<EntityType<com.tacztycoon.support.StrikeJet>> STRIKE_JET = ENTITY_TYPES.register("strike_jet",
            () -> EntityType.Builder.<com.tacztycoon.support.StrikeJet>of(com.tacztycoon.support.StrikeJet::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .noSummon()
                    .fireImmune()
                    .build(TaczTycoon.id("strike_jet").toString()));
    public static final RegistryObject<EntityType<com.tacztycoon.support.StrikeBomb>> STRIKE_BOMB = ENTITY_TYPES.register("strike_bomb",
            () -> EntityType.Builder.<com.tacztycoon.support.StrikeBomb>of(com.tacztycoon.support.StrikeBomb::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .noSummon()
                    .fireImmune()
                    .build(TaczTycoon.id("strike_bomb").toString()));

    /** A burnt-out vehicle (ruins, roadblocks, crash sites): cover, and parts to strip once. */
    public static final RegistryObject<EntityType<com.tacztycoon.world.WreckEntity>> WRECK = ENTITY_TYPES.register("wreck",
            () -> EntityType.Builder.<com.tacztycoon.world.WreckEntity>of(com.tacztycoon.world.WreckEntity::new, MobCategory.MISC)
                    .sized(2.6F, 1.8F)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .fireImmune()
                    .build(TaczTycoon.id("wreck").toString()));

    /** The armoured vehicles, one entity type each (tacztycoon:battle_tank, ...). */
    public static final Map<com.tacztycoon.vehicle.VehicleType, RegistryObject<EntityType<com.tacztycoon.vehicle.VehicleEntity>>> VEHICLES =
            new EnumMap<>(com.tacztycoon.vehicle.VehicleType.class);

    static {
        for (com.tacztycoon.vehicle.VehicleType vt : com.tacztycoon.vehicle.VehicleType.values()) {
            VEHICLES.put(vt, ENTITY_TYPES.register(vt.id, () -> EntityType.Builder.<com.tacztycoon.vehicle.VehicleEntity>of(
                            (type, level) -> new com.tacztycoon.vehicle.VehicleEntity(type, level, vt), MobCategory.MISC)
                    .sized(vt.width, vt.height)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .build(TaczTycoon.id(vt.id).toString())));
        }
    }

    public static EntityType<com.tacztycoon.vehicle.VehicleEntity> vehicle(com.tacztycoon.vehicle.VehicleType type) {
        return VEHICLES.get(type).get();
    }

    /** The armed undead, one entity type per kind (tacztycoon:gunner_zombie, ...). */
    public static final Map<EnemyKind, RegistryObject<EntityType<TycoonEnemy>>> ENEMIES = new EnumMap<>(EnemyKind.class);

    static {
        for (EnemyKind kind : EnemyKind.values()) {
            ENEMIES.put(kind, ENTITY_TYPES.register(kind.id, () -> {
                EntityType.Builder<TycoonEnemy> b = EntityType.Builder.<TycoonEnemy>of(
                                (type, level) -> new TycoonEnemy(type, level, kind), MobCategory.MONSTER)
                        .sized(0.6F * kind.scale, 1.95F * kind.scale)
                        .clientTrackingRange(kind.isBoss() ? 16 : 10);
                if (kind.fireImmune) {
                    b.fireImmune();
                }
                return b.build(TaczTycoon.id(kind.id).toString());
            }));
        }
    }

    private ModEntities() {
    }

    public static EntityType<TycoonEnemy> enemy(EnemyKind kind) {
        return ENEMIES.get(kind).get();
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ARMS_DEALER.get(), TycoonNpc.createAttributes().build());
        event.put(SHOPKEEPER.get(), TycoonNpc.createAttributes().build());
        event.put(SENTRY_GUNNER.get(), com.tacztycoon.turret.SentryGunner.attributes().build());
        for (EnemyKind kind : EnemyKind.values()) {
            event.put(enemy(kind), TycoonEnemy.attributes(kind).build());
        }
    }

    public static void registerSpawns(SpawnPlacementRegisterEvent event) {
        for (EnemyKind kind : EnemyKind.values()) {
            event.register(enemy(kind), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (type, level, reason, pos, random) -> TycoonEnemy.checkSpawn(kind, type, level, reason, pos, random),
                    SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
