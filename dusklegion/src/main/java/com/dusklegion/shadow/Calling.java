package com.dusklegion.shadow;

import com.dusklegion.nature.Nature;
import com.dusklegion.nature.Natures;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/**
 * A shadow's place in the legion's battle line, whatever creature it was. Each creature has one it takes to (its own
 * calling, worth a fifth more in it); its caller can set any other in the Legion screen.
 * <ul>
 *     <li>BULWARK: the shield. Draws the foes onto itself (a Challenge every few seconds), takes blows lightly, steps in
 *     front of its caller.</li>
 *     <li>REAVER: the blade. Rage builds with every blow given and taken; at full rage a Frenzy, with a war-cry that pulls
 *     the foes round it, cleaving strokes and a drink of each wound.</li>
 *     <li>DEADEYE: the marksman. Keeps back, looses a lance of shadow at range, and marks the strongest foe for the
 *     whole legion.</li>
 *     <li>MENDER: the healer. Keeps out of the fight, knits the wounds of the most hurt of its side, and once a fight
 *     snatches a falling shadow back.</li>
 *     <li>ARCANIST: the caster. Strengthens its side, hexes the foe it watches and drops a dark nova on a crowd.</li>
 *     <li>STALKER: the knife. Goes for the foes that go for the weak (shooters, casters, the hurt), strikes from behind
 *     for half again, slips aside from blows and blinks to the next when one falls.</li>
 *     <li>HERALD: the banner (a shadow of Wraith rank or better). Its side fights harder near it, and when the legion is in
 *     the thick of it, it calls the charge.</li>
 * </ul>
 */
public enum Calling {
    BULWARK("bulwark", 'B', 0xFF7FB0E0, 3.0F, 0),
    REAVER("reaver", 'R', 0xFFE0503C, 1.5F, 0),
    DEADEYE("deadeye", 'D', 0xFF9AD06A, 0.8F, 0),
    MENDER("mender", 'M', 0xFF7CF0C0, 0.6F, 0),
    ARCANIST("arcanist", 'A', 0xFFB070FF, 0.9F, 0),
    STALKER("stalker", 'S', 0xFFE9C46A, 0.5F, 0),
    HERALD("herald", 'H', 0xFFFFD27A, 1.2F, 2);

    public final String id;
    public final char letter;
    public final int color;
    /** How much hatred its blows stir in the foe they land on (a Bulwark's three times its damage). */
    public final float threat;
    /** The rank a shadow needs to take this calling. */
    public final int minRank;

    Calling(String id, char letter, int color, float threat, int minRank) {
        this.id = id;
        this.letter = letter;
        this.color = color;
        this.threat = threat;
        this.minRank = minRank;
    }

    public static Calling byIndex(int i) {
        Calling[] all = values();
        return all[Math.floorMod(i, all.length)];
    }

    // creatures that take to a calling by what they were
    private static final Set<String> BULWARKS = Set.of("minecraft:iron_golem", "minecraft:ravager", "minecraft:giant", "minecraft:hoglin",
            "minecraft:zoglin", "minecraft:polar_bear", "minecraft:turtle", "minecraft:guardian", "minecraft:elder_guardian",
            "minecraft:warden",
            "minecraft:shulker", "minecraft:sniffer", "minecraft:armadillo", "minecraft:magma_cube", "minecraft:slime",
            "minecraft:snow_golem",
            "minecraft:piglin_brute", "minecraft:camel", "minecraft:panda", "alexsmobs:grizzly_bear", "alexsmobs:elephant",
            "alexsmobs:rhinoceros", "alexsmobs:gorilla", "alexsmobs:bison", "alexsmobs:alligator_snapping_turtle", "alexsmobs:moose",
            "tacztycoon:juggernaut", "tacztycoon:demolisher",
            "mowziesmobs:ferrous_wroughtnaut", "mowziesmobs:frostmaw", "mowziesmobs:grottol", "friendsandfoes:tuff_golem",
            "alexscaves:grottoceratops", "alexscaves:deep_one_knight", "alexscaves:boundroid", "alexscaves:ferrouslime",
            "alexscaves:atlatitan", "guardvillagers:guard", "graveyard:revenant",
            "dusklegion:gate_knight", "dusklegion:frost_yeti", "dusklegion:iron_strider", "dusklegion:gate_ooze", "dusklegion:crypt_warden");
    private static final Set<String> REAVERS = Set.of("minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:vindicator",
            "minecraft:wither_skeleton", "minecraft:zombified_piglin", "minecraft:piglin", "minecraft:zombie_villager", "minecraft:wolf",
            "alexsmobs:tiger", "alexsmobs:komodo_dragon", "alexsmobs:tasmanian_devil", "alexsmobs:crocodile", "alexsmobs:dropbear",
            "tacztycoon:soldier_zombie", "tacztycoon:soul_reaper", "tacztycoon:shock_trooper",
            "mowziesmobs:umvuthana_raptor", "mowziesmobs:umvuthana", "friendsandfoes:mauler", "alexscaves:tremorsaurus",
            "alexscaves:deep_one", "alexscaves:forsaken", "graveyard:ghoul", "graveyard:corrupted_vindicator", "graveyard:reaper",
            "dusklegion:bone_thrall", "dusklegion:rotting_dead", "dusklegion:gate_orc", "dusklegion:ember_fiend", "dusklegion:blood_noble");
    private static final Set<String> MENDERS = Set.of("minecraft:witch", "minecraft:allay", "minecraft:axolotl", "minecraft:bee",
            "minecraft:cow", "minecraft:mooshroom", "minecraft:sheep", "minecraft:goat", "minecraft:villager", "minecraft:wandering_trader",
            "minecraft:glow_squid", "minecraft:squid", "minecraft:dolphin", "minecraft:sniffer", "alexsmobs:capuchin_monkey",
            "mowziesmobs:umvuthana_crane", "friendsandfoes:copper_golem", "friendsandfoes:moobloom", "friendsandfoes:glare",
            "alexscaves:notor", "dusklegion:marsh_frog");
    private static final Set<String> ARCANISTS = Set.of("minecraft:evoker", "minecraft:illusioner", "minecraft:vex", "minecraft:blaze",
            "minecraft:enderman", "minecraft:endermite", "minecraft:ender_dragon", "minecraft:wither", "minecraft:ghast",
            "minecraft:phantom",
            "minecraft:breeze", "alexsmobs:farseer", "alexsmobs:enderiophage", "alexsmobs:murmur", "alexsmobs:skreecher",
            "mowziesmobs:umvuthi", "mowziesmobs:lantern", "friendsandfoes:iceologer", "friendsandfoes:illusioner",
            "friendsandfoes:wildfire", "alexscaves:deep_one_mage", "alexscaves:raycat", "alexscaves:underzealot", "alexscaves:watcher",
            "alexscaves:magnetron", "graveyard:lich", "graveyard:wraith", "graveyard:nightmare",
            "dusklegion:grave_wraith", "dusklegion:hollow_cultist", "dusklegion:star_spawn", "dusklegion:cinder_drake");
    private static final Set<String> STALKERS = Set.of("minecraft:spider", "minecraft:cave_spider", "minecraft:fox", "minecraft:cat",
            "minecraft:ocelot", "minecraft:silverfish", "minecraft:bat", "minecraft:rabbit", "minecraft:creeper", "minecraft:frog",
            "alexsmobs:snow_leopard", "alexsmobs:froststalker", "alexsmobs:anaconda", "alexsmobs:rattlesnake", "alexsmobs:centipede_head",
            "alexsmobs:underminer", "alexsmobs:raccoon",
            "mowziesmobs:foliaath", "mowziesmobs:baby_foliaath", "friendsandfoes:rascal", "alexscaves:vallumraptor",
            "alexscaves:nucleeper", "alexscaves:corrodent", "alexscaves:vesper", "alexscaves:gloomoth", "graveyard:skeleton_creeper",
            "graveyard:nameless_hanged", "dusklegion:shade_stalker", "dusklegion:plague_rat", "dusklegion:hive_wasp", "dusklegion:gate_bat",
            "dusklegion:deep_crawler");
    private static final Set<String> DEADEYES = Set.of("dusklegion:marauder", "dusklegion:watcher_drone");
    private static final Set<String> HERALDS = Set.of("tacztycoon:warlord", "tacztycoon:overlord");

    /** The calling a creature takes to: by kind first, then by how it fights and carries itself. */
    public static Calling natural(Mob mob) {
        String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()));
        if (com.dusklegion.progress.Ascension.isBoss(mob)) {
            return HERALD;
        }
        if ((Shadows.ranged(mob) || DEADEYES.contains(id)) && !ARCANISTS.contains(id) && !MENDERS.contains(id)) {
            return DEADEYE;
        }
        Calling c = byType(id);
        if (c != null) {
            return c;
        }
        Nature n = Natures.of(mob);
        return byTemper(n.temper(), mob.getBbWidth() * mob.getBbHeight() >= 2.0F, mob.getMaxHealth() >= 30.0F);
    }

    /** Without a living example (a record never yet raised under this calling system): by kind, then by temper. */
    public static Calling natural(String typeId) {
        Calling c = byType(typeId);
        if (c != null) {
            return c;
        }
        if (typeId.endsWith("skeleton") || typeId.endsWith("stray") || typeId.contains("gunner") || typeId.endsWith("pillager")
                || typeId.endsWith("_sniper")) {
            return DEADEYE;
        }
        Nature n = Natures.byKey(typeId);
        return n == null ? REAVER : byTemper(n.temper(), false, false);
    }

    @javax.annotation.Nullable
    private static Calling byType(String id) {
        if (BULWARKS.contains(id)) {
            return BULWARK;
        }
        if (MENDERS.contains(id)) {
            return MENDER;
        }
        if (ARCANISTS.contains(id)) {
            return ARCANIST;
        }
        if (STALKERS.contains(id)) {
            return STALKER;
        }
        if (REAVERS.contains(id)) {
            return REAVER;
        }
        if (HERALDS.contains(id)) {
            return HERALD;
        }
        if (DEADEYES.contains(id)) {
            return DEADEYE;
        }
        return null;
    }

    private static Calling byTemper(String temper, boolean big, boolean tough) {
        if (big || tough) {
            return BULWARK;
        }
        return switch (temper) {
            case "scout" -> STALKER;
            case "graze", "swim" -> MENDER;
            case "hover" -> ARCANIST;
            case "sentinel" -> BULWARK;
            default -> REAVER;
        };
    }
}
