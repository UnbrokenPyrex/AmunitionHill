package com.dusklegion.nature;

import com.dusklegion.DuskLegion;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The natures table (natures.json in the jar, written by tools/natures.py): every vanilla creature, TaCZ Tycoon's armed
 * undead, Mowzie's and Alex's mobs by id. Anything else gets an archetype from what it is.
 */
public final class Natures {
    private static Map<String, Nature> table;
    private static final Map<EntityType<?>, Nature> BY_TYPE = new HashMap<>();

    private Natures() {
    }

    private static synchronized Map<String, Nature> table() {
        if (table == null) {
            table = new HashMap<>();
            try (InputStream in = Natures.class.getResourceAsStream("/dusklegion/natures.json")) {
                if (in == null) {
                    DuskLegion.LOGGER.warn("Dusk Legion: natures.json is missing");
                } else {
                    JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                        JsonObject o = e.getValue().getAsJsonObject();
                        table.put(e.getKey(), new Nature(e.getKey(), o.get("temper").getAsString(), part(o.getAsJsonObject("art")),
                                part(o.getAsJsonObject("gift"))));
                    }
                    DuskLegion.LOGGER.info("Dusk Legion: {} creature natures", table.size());
                }
            } catch (Exception ex) {
                DuskLegion.LOGGER.warn("Dusk Legion: could not read natures.json: {}", ex.toString());
            }
        }
        return table;
    }

    private static Part part(JsonObject o) {
        return new Part(o.get("id").getAsString(), o);
    }

    @Nullable
    public static Nature byKey(String key) {
        return table().get(key);
    }

    /** A living creature's nature (cached per type, except for armed creatures, which are gunners whatever they were). */
    public static Nature of(Entity e) {
        String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));
        Nature n = table().get(id);
        if (n != null) {
            return n;
        }
        if (e instanceof LivingEntity le && String.valueOf(ForgeRegistries.ITEMS.getKey(le.getMainHandItem().getItem())).startsWith("tacz:")) {
            return arch("gunner");
        }
        return BY_TYPE.computeIfAbsent(e.getType(), t -> arch(archetype(e)));
    }

    /** The nature key for a record's type id (the Legion screen shows its names); archetypes need a living example. */
    public static String keyOf(Entity e) {
        return of(e).key();
    }

    private static Nature arch(String a) {
        Nature n = table().get("archetype:" + a);
        return n != null ? n : new Nature("archetype:" + a, "stalk", new Part("lunge", new JsonObject()), new Part("sense", new JsonObject()));
    }

    /** What a creature from another mod most is. */
    static String archetype(Entity e) {
        if (com.dusklegion.progress.Ascension.isBoss(e)) {
            return "tyrant";
        }
        if (e instanceof AbstractVillager || e.getType().getCategory() == net.minecraft.world.entity.MobCategory.MISC && !(e instanceof Enemy)) {
            return "kin";
        }
        if (e instanceof LivingEntity le) {
            if (e.fireImmune() && e instanceof Enemy) {
                return "blazing";
            }
            MobType mt = le.getMobType();
            if (mt == MobType.UNDEAD) {
                return "revenant";
            }
            if (mt == MobType.ARTHROPOD) {
                return "crawler";
            }
            if (mt == MobType.ILLAGER) {
                return "raider";
            }
            if (mt == MobType.WATER || e instanceof WaterAnimal) {
                return "tide";
            }
        }
        if (e instanceof net.minecraft.world.entity.FlyingMob || e instanceof Mob m
                && m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation) {
            return "wing";
        }
        if (e instanceof Enemy) {
            return "fiend";
        }
        if (e instanceof Animal) {
            return e.getBbWidth() >= 1.1F ? "beast" : "critter";
        }
        return "fiend";
    }
}
