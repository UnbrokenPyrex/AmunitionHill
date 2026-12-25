package com.dusklegion.gate;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The thirty kinds of gate: six for every rank. Each is its own place: what it is built of and how it is laid out
 * (halls, caverns, islands over a drop, flooded halls), what fills the air (fog, drifting ash, spores, snow), what it
 * does to those inside (cave-ins, spore clouds, fire vents, frost, darkness, a fall into nothing, shelling, live floors),
 * what lives there (the gate's own beasts among the usual dead) and who rules it (one of the five masters, in its colours
 * and under its own name).
 */
public enum GateType {
    // ---------------------------------------------------------------------------------------------------- pale (E)
    PALE_CRYPT("pale_crypt", GateTier.PALE, Layout.HALLS, Hazard.NONE, 0x8B94A0, Ambient.DUST,
            List.of("minecraft:zombie", "minecraft:skeleton"), List.of("dusklegion:bone_thrall", "dusklegion:grave_wraith", "dusklegion:rotting_dead"),
            "dusklegion:pale_knight", "", "Ser Hollowmere"),
    SUNKEN_CELLAR("sunken_cellar", GateTier.PALE, Layout.FLOODED, Hazard.NONE, 0x4E6B60, Ambient.DRIPS,
            List.of("minecraft:drowned", "minecraft:slime"), List.of("dusklegion:marsh_frog", "dusklegion:plague_rat", "dusklegion:rotting_dead"),
            "dusklegion:red_maw", "sunken_cellar", "The Bog Hound"),
    GNAWING_WARREN("gnawing_warren", GateTier.PALE, Layout.CAVERNS, Hazard.CAVE_IN, 0x6A5240, Ambient.DUST,
            List.of("minecraft:silverfish", "minecraft:spider"), List.of("dusklegion:plague_rat", "dusklegion:plague_rat", "dusklegion:gate_bat"),
            "dusklegion:sunscarred", "gnawing_warren", "Gnawbone, the Rat King"),
    BONE_CHAPEL("bone_chapel", GateTier.PALE, Layout.HALLS, Hazard.NONE, 0xC9C2AE, Ambient.MOTES,
            List.of("minecraft:skeleton", "minecraft:stray"), List.of("dusklegion:bone_thrall", "dusklegion:gate_bat", "dusklegion:hollow_cultist"),
            "dusklegion:hollow_choir", "bone_chapel", "The Ossuary Choir"),
    HOLLOW_MINE("hollow_mine", GateTier.PALE, Layout.CAVERNS, Hazard.GAS, 0x50555E, Ambient.DUST,
            List.of("minecraft:zombie", "minecraft:cave_spider"), List.of("dusklegion:rotting_dead", "dusklegion:deep_crawler", "dusklegion:gate_bat"),
            "dusklegion:nhaal", "hollow_mine", "The Foreman Below"),
    // ---------------------------------------------------------------------------------------------------- amber (D)
    SANDBOUND_TOMB("sandbound_tomb", GateTier.AMBER, Layout.HALLS, Hazard.CAVE_IN, 0xD8B878, Ambient.SAND,
            List.of("minecraft:husk", "minecraft:cave_spider"), List.of("dusklegion:bone_thrall", "dusklegion:crypt_warden", "dusklegion:plague_rat"),
            "dusklegion:sunscarred", "", "Gorrask the Sunscarred"),
    DRONING_HIVE("droning_hive", GateTier.AMBER, Layout.CAVERNS, Hazard.NONE, 0xE0A63A, Ambient.POLLEN,
            List.of("minecraft:spider", "minecraft:witch"), List.of("dusklegion:hive_wasp", "dusklegion:hive_wasp", "dusklegion:gate_ooze"),
            "dusklegion:hollow_choir", "droning_hive", "The Hive Queen"),
    BANDIT_DEN("bandit_den", GateTier.AMBER, Layout.HALLS, Hazard.NONE, 0x8A6A4A, Ambient.DUST,
            List.of("minecraft:pillager", "minecraft:vindicator"), List.of("dusklegion:marauder", "dusklegion:marauder", "dusklegion:gate_knight"),
            "dusklegion:pale_knight", "bandit_den", "Krask the Bandit Lord"),
    OVERGROWN_RUIN("overgrown_ruin", GateTier.AMBER, Layout.CAVERNS, Hazard.SPORES, 0x5E8A3C, Ambient.SPORES,
            List.of("minecraft:witch", "minecraft:spider"), List.of("dusklegion:marsh_frog", "dusklegion:hive_wasp", "dusklegion:gate_ooze"),
            "dusklegion:red_maw", "overgrown_ruin", "The Thornback"),
    RUSTWORKS("rustworks", GateTier.AMBER, Layout.HALLS, Hazard.VENTS, 0x9A5A3A, Ambient.SPARKS,
            List.of("minecraft:zombie", "minecraft:pillager"), List.of("dusklegion:iron_strider", "dusklegion:watcher_drone", "dusklegion:marauder"),
            "dusklegion:nhaal", "rustworks", "The Rust Tyrant"),
    // ---------------------------------------------------------------------------------------------------- crimson (C)
    EMBER_FORGE("ember_forge", GateTier.CRIMSON, Layout.ISLANDS, Hazard.VENTS, 0xC04A22, Ambient.EMBERS,
            List.of("minecraft:blaze", "minecraft:magma_cube"), List.of("dusklegion:ember_fiend", "dusklegion:ember_fiend", "dusklegion:cinder_drake"),
            "dusklegion:red_maw", "", "Varkath the Red Maw"),
    BLOOD_MANOR("blood_manor", GateTier.CRIMSON, Layout.HALLS, Hazard.DARKNESS, 0x7A1424, Ambient.ASH,
            List.of("minecraft:vindicator", "minecraft:witch"), List.of("dusklegion:blood_noble", "dusklegion:gate_bat", "dusklegion:hollow_cultist"),
            "dusklegion:pale_knight", "blood_manor", "Lady Sanguine"),
    WARCAMP("warcamp", GateTier.CRIMSON, Layout.CAVERNS, Hazard.ARTILLERY, 0x7A5A3A, Ambient.ASH,
            List.of("minecraft:piglin_brute", "minecraft:vindicator"), List.of("dusklegion:gate_orc", "dusklegion:gate_orc", "dusklegion:marauder"),
            "dusklegion:sunscarred", "warcamp", "Ulgrath the Warlord"),
    SLIME_PITS("slime_pits", GateTier.CRIMSON, Layout.ISLANDS, Hazard.GAS, 0x6AA040, Ambient.SPORES,
            List.of("minecraft:slime", "minecraft:magma_cube"), List.of("dusklegion:gate_ooze", "dusklegion:gate_ooze", "dusklegion:marsh_frog"),
            "dusklegion:hollow_choir", "slime_pits", "The Bubbling Chorus"),
    INFESTED_LAB("infested_lab", GateTier.CRIMSON, Layout.HALLS, Hazard.SHOCK, 0x6AC8C0, Ambient.SPARKS,
            List.of("minecraft:zombie", "minecraft:husk"), List.of("dusklegion:watcher_drone", "dusklegion:deep_crawler", "dusklegion:iron_strider"),
            "dusklegion:nhaal", "infested_lab", "Specimen Zero"),
    // ---------------------------------------------------------------------------------------------------- violet (B)
    FROST_VAULT("frost_vault", GateTier.VIOLET, Layout.HALLS, Hazard.FROST, 0x9ACBEF, Ambient.SNOW,
            List.of("minecraft:stray", "minecraft:skeleton"), List.of("dusklegion:frost_yeti", "dusklegion:frost_yeti", "dusklegion:grave_wraith"),
            "dusklegion:sunscarred", "frost_vault", "Hrimgar the Frostborn"),
    STARFALLEN_SPIRE("starfallen_spire", GateTier.VIOLET, Layout.ISLANDS, Hazard.VOID, 0xB070FF, Ambient.STARS,
            List.of("minecraft:enderman", "minecraft:evoker"), List.of("dusklegion:star_spawn", "dusklegion:star_spawn", "dusklegion:watcher_drone"),
            "dusklegion:hollow_choir", "", "Ilsyne of the Hollow Choir"),
    DROWNED_ABYSS("drowned_abyss", GateTier.VIOLET, Layout.FLOODED, Hazard.DARKNESS, 0x2E7A86, Ambient.DRIPS,
            List.of("minecraft:drowned", "minecraft:guardian"), List.of("dusklegion:deep_crawler", "dusklegion:gate_ooze", "dusklegion:grave_wraith"),
            "dusklegion:red_maw", "drowned_abyss", "The Abyssal Maw"),
    SHADOW_DOJO("shadow_dojo", GateTier.VIOLET, Layout.HALLS, Hazard.DARKNESS, 0x2A2430, Ambient.PETALS,
            List.of("minecraft:vindicator", "minecraft:pillager"), List.of("dusklegion:shade_stalker", "dusklegion:shade_stalker", "dusklegion:hollow_cultist"),
            "dusklegion:pale_knight", "shadow_dojo", "Master Kuroha"),
    CLOCKWORK_FOUNDRY("clockwork_foundry", GateTier.VIOLET, Layout.HALLS, Hazard.SHOCK, 0xC08A4A, Ambient.SPARKS,
            List.of("minecraft:vindicator", "minecraft:pillager"), List.of("dusklegion:iron_strider", "dusklegion:iron_strider", "dusklegion:watcher_drone"),
            "dusklegion:nhaal", "clockwork_foundry", "The Brass Sovereign"),
    // ---------------------------------------------------------------------------------------------------- black (A)
    CINDER_ROOST("cinder_roost", GateTier.BLACK, Layout.CAVERNS, Hazard.VENTS, 0x3A2A24, Ambient.EMBERS,
            List.of("minecraft:blaze", "minecraft:wither_skeleton"), List.of("dusklegion:cinder_drake", "dusklegion:cinder_drake", "dusklegion:ember_fiend"),
            "dusklegion:red_maw", "cinder_roost", "Ashwing, the Hoard Wyrm"),
    HELLFRONT("hellfront", GateTier.BLACK, Layout.CAVERNS, Hazard.ARTILLERY, 0x5A5448, Ambient.ASH,
            List.of("minecraft:wither_skeleton", "minecraft:pillager"), List.of("dusklegion:iron_strider", "dusklegion:gate_orc", "dusklegion:marauder"),
            "dusklegion:sunscarred", "hellfront", "General Rot"),
    SCULK_DEEP("sculk_deep", GateTier.BLACK, Layout.CAVERNS, Hazard.DARKNESS, 0x0E2A30, Ambient.SOULS,
            List.of("minecraft:wither_skeleton", "minecraft:enderman"), List.of("dusklegion:deep_crawler", "dusklegion:grave_wraith", "dusklegion:shade_stalker"),
            "dusklegion:hollow_choir", "sculk_deep", "The Listener Below"),
    VOID_CITADEL("void_citadel", GateTier.BLACK, Layout.ISLANDS, Hazard.VOID, 0x2A1A40, Ambient.STARS,
            List.of("minecraft:enderman", "minecraft:evoker"), List.of("dusklegion:star_spawn", "dusklegion:hollow_cultist", "dusklegion:gate_knight"),
            "dusklegion:pale_knight", "void_citadel", "The Unmade Knight"),
    THRONE_BELOW("throne_below", GateTier.BLACK, Layout.HALLS, Hazard.NONE, 0x1A1424, Ambient.SOULS,
            List.of("minecraft:wither_skeleton", "minecraft:evoker", "minecraft:ravager"),
            List.of("dusklegion:blood_noble", "dusklegion:gate_knight", "dusklegion:shade_stalker"),
            "dusklegion:nhaal", "", "Nhaal, Who Waits Below"),
    // ------------------------------------------------------------------------------- a sixth of each rank (added last: saved indices keep)
    FORGOTTEN_LIBRARY("forgotten_library", GateTier.PALE, Layout.HALLS, Hazard.NONE, 0x7A6248, Ambient.MOTES,
            List.of("minecraft:zombie", "minecraft:skeleton"), List.of("dusklegion:hollow_cultist", "dusklegion:grave_wraith", "dusklegion:gate_bat"),
            "dusklegion:hollow_choir", "forgotten_library", "The Last Librarian"),
    SALT_CISTERN("salt_cistern", GateTier.AMBER, Layout.FLOODED, Hazard.GAS, 0xB8C4C0, Ambient.DRIPS,
            List.of("minecraft:drowned", "minecraft:slime"), List.of("dusklegion:marsh_frog", "dusklegion:deep_crawler", "dusklegion:gate_ooze"),
            "dusklegion:red_maw", "salt_cistern", "The Brine Mother"),
    ASHEN_CATHEDRAL("ashen_cathedral", GateTier.CRIMSON, Layout.HALLS, Hazard.VENTS, 0x5A4A44, Ambient.ASH,
            List.of("minecraft:stray", "minecraft:blaze"), List.of("dusklegion:hollow_cultist", "dusklegion:ember_fiend", "dusklegion:gate_knight"),
            "dusklegion:pale_knight", "ashen_cathedral", "The Burnt Saint"),
    GLASS_GARDEN("glass_garden", GateTier.VIOLET, Layout.ISLANDS, Hazard.SPORES, 0x8AD8C8, Ambient.PETALS,
            List.of("minecraft:witch", "minecraft:vindicator"), List.of("dusklegion:hive_wasp", "dusklegion:star_spawn", "dusklegion:shade_stalker"),
            "dusklegion:sunscarred", "glass_garden", "The Gardener of Glass"),
    IRON_NECROPOLIS("iron_necropolis", GateTier.BLACK, Layout.HALLS, Hazard.SHOCK, 0x3A4048, Ambient.SPARKS,
            List.of("minecraft:wither_skeleton", "minecraft:vindicator"), List.of("dusklegion:iron_strider", "dusklegion:watcher_drone", "dusklegion:gate_knight"),
            "dusklegion:nhaal", "iron_necropolis", "The Engine That Mourns");

    /** How its halls are made. */
    public enum Layout { HALLS, CAVERNS, ISLANDS, FLOODED }

    /** What the place itself does to those in a fight. */
    public enum Hazard { NONE, CAVE_IN, SPORES, GAS, VENTS, FROST, DARKNESS, VOID, ARTILLERY, SHOCK }

    /** What drifts in its air (drawn on the client). */
    public enum Ambient { DUST, DRIPS, MOTES, SAND, POLLEN, SPORES, SPARKS, EMBERS, ASH, SNOW, STARS, PETALS, SOULS }

    public final String id;
    public final GateTier tier;
    public final Layout layout;
    public final Hazard hazard;
    /** The colour of its fog (RGB). */
    public final int fog;
    public final Ambient ambient;
    public final List<String> mobs;
    /** The gate's own beasts (Dusk Legion's). */
    public final List<String> beasts;
    /** Its master: one of the five, under its own name and in its own colours ({@code skin}: "" for the original). */
    public final String master;
    public final String skin;
    public final String masterName;

    GateType(String id, GateTier tier, Layout layout, Hazard hazard, int fog, Ambient ambient, List<String> mobs, List<String> beasts,
             String master, String skin, String masterName) {
        this.id = id;
        this.tier = tier;
        this.layout = layout;
        this.hazard = hazard;
        this.fog = fog;
        this.ambient = ambient;
        this.mobs = mobs;
        this.beasts = beasts;
        this.master = master;
        this.skin = skin;
        this.masterName = masterName;
    }

    public static GateType byIndex(int i) {
        GateType[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }

    public static GateType byId(String id) {
        for (GateType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }

    /** The kinds of gate of a rank. */
    public static List<GateType> of(GateTier tier) {
        List<GateType> out = new ArrayList<>();
        for (GateType t : values()) {
            if (t.tier == tier) {
                out.add(t);
            }
        }
        return out;
    }

    /** The kind each rank's gates all were before there were five of them (its first master, its first halls). */
    public static GateType original(GateTier tier) {
        return switch (tier) {
            case PALE -> PALE_CRYPT;
            case AMBER -> SANDBOUND_TOMB;
            case CRIMSON -> EMBER_FORGE;
            case VIOLET -> STARFALLEN_SPIRE;
            case BLACK -> THRONE_BELOW;
        };
    }

    /** One of a rank's kinds, at random. */
    public static GateType roll(GateTier tier, RandomSource r) {
        List<GateType> l = of(tier);
        return l.get(r.nextInt(l.size()));
    }

    public String langKey() {
        return "gate_type.dusklegion." + id;
    }

    /** What its halls are built of. */
    public record Palette(BlockState[] floor, BlockState[] wall, BlockState pillar, BlockState light, BlockState floorLight, BlockState[] deco,
                          boolean webs, BlockState liquid, BlockState cover, BlockState[] accent) {
    }

    private static BlockState[] s(Block... b) {
        BlockState[] out = new BlockState[b.length];
        for (int i = 0; i < b.length; i++) {
            out[i] = b[i].defaultBlockState();
        }
        return out;
    }

    private static BlockState d(Block b) {
        return b.defaultBlockState();
    }

    public Palette palette() {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState soul = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        return switch (this) {
            case PALE_CRYPT -> new Palette(s(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.ANDESITE),
                    s(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS), d(Blocks.POLISHED_ANDESITE), lantern,
                    d(Blocks.SEA_LANTERN), s(Blocks.BONE_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.CHAIN), true, air, air,
                    s(Blocks.CANDLE, Blocks.SKELETON_SKULL, Blocks.COBWEB));
            case SUNKEN_CELLAR -> new Palette(s(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MUD_BRICKS, Blocks.PACKED_MUD),
                    s(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MUD_BRICKS), d(Blocks.STRIPPED_SPRUCE_LOG), lantern, d(Blocks.SEA_LANTERN),
                    s(Blocks.BARREL, Blocks.MOSS_BLOCK, Blocks.CHAIN), true, water, d(Blocks.MOSS_CARPET), s(Blocks.BARREL, Blocks.BROWN_MUSHROOM));
            case GNAWING_WARREN -> new Palette(s(Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.ROOTED_DIRT, Blocks.PACKED_MUD),
                    s(Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.TUFF), d(Blocks.OAK_LOG), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.HAY_BLOCK, Blocks.BONE_BLOCK, Blocks.COBWEB), true, air, air, s(Blocks.BROWN_MUSHROOM, Blocks.BONE_BLOCK, Blocks.HAY_BLOCK));
            case BONE_CHAPEL -> new Palette(s(Blocks.POLISHED_DIORITE, Blocks.CALCITE, Blocks.BONE_BLOCK, Blocks.SMOOTH_STONE),
                    s(Blocks.CALCITE, Blocks.BONE_BLOCK, Blocks.POLISHED_DIORITE), d(Blocks.BONE_BLOCK), soul, d(Blocks.OCHRE_FROGLIGHT),
                    s(Blocks.SKELETON_SKULL, Blocks.BONE_BLOCK, Blocks.CHAIN), true, air, air, s(Blocks.CANDLE, Blocks.SKELETON_SKULL));
            case HOLLOW_MINE -> new Palette(s(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.GRAVEL),
                    s(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.TUFF), d(Blocks.OAK_LOG), lantern,
                    d(Blocks.GLOWSTONE), s(Blocks.RAIL, Blocks.COBWEB, Blocks.CHAIN), true, air, air, s(Blocks.OAK_FENCE, Blocks.TORCH, Blocks.BARREL));
            case SANDBOUND_TOMB -> new Palette(s(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.ORANGE_TERRACOTTA),
                    s(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE), d(Blocks.CUT_RED_SANDSTONE), lantern,
                    d(Blocks.GLOWSTONE), s(Blocks.BONE_BLOCK, Blocks.TERRACOTTA, Blocks.DECORATED_POT), false, air, air,
                    s(Blocks.DECORATED_POT, Blocks.CANDLE, Blocks.SKELETON_SKULL));
            case DRONING_HIVE -> new Palette(s(Blocks.HONEYCOMB_BLOCK, Blocks.HONEYCOMB_BLOCK, Blocks.YELLOW_TERRACOTTA, Blocks.HONEY_BLOCK),
                    s(Blocks.HONEYCOMB_BLOCK, Blocks.YELLOW_TERRACOTTA, Blocks.BEEHIVE), d(Blocks.STRIPPED_OAK_LOG), lantern, d(Blocks.OCHRE_FROGLIGHT),
                    s(Blocks.BEE_NEST, Blocks.HONEY_BLOCK, Blocks.HONEYCOMB_BLOCK), true, air, air, s(Blocks.HONEY_BLOCK, Blocks.BEE_NEST, Blocks.CANDLE));
            case BANDIT_DEN -> new Palette(s(Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS, Blocks.COARSE_DIRT, Blocks.SPRUCE_PLANKS),
                    s(Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.COBBLESTONE), d(Blocks.SPRUCE_LOG), lantern, d(Blocks.GLOWSTONE),
                    s(Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.CHAIN), false, air, air, s(Blocks.BARREL, Blocks.CAMPFIRE, Blocks.HAY_BLOCK));
            case OVERGROWN_RUIN -> new Palette(s(Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSSY_STONE_BRICKS, Blocks.ROOTED_DIRT),
                    s(Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSS_BLOCK), d(Blocks.JUNGLE_LOG), lantern, d(Blocks.VERDANT_FROGLIGHT),
                    s(Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.MOSS_BLOCK), false, air, d(Blocks.MOSS_CARPET),
                    s(Blocks.FERN, Blocks.AZALEA, Blocks.MOSS_BLOCK));
            case RUSTWORKS -> new Palette(s(Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER, Blocks.EXPOSED_CUT_COPPER, Blocks.IRON_BLOCK),
                    s(Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.EXPOSED_COPPER, Blocks.SMOOTH_STONE), d(Blocks.IRON_BLOCK), lantern,
                    Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true),
                    s(Blocks.IRON_BARS, Blocks.ANVIL, Blocks.CHAIN), false, air, air, s(Blocks.LIGHTNING_ROD, Blocks.IRON_TRAPDOOR));
            case EMBER_FORGE -> new Palette(s(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS),
                    s(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.BASALT), d(Blocks.POLISHED_BASALT), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.ANVIL, Blocks.CHAIN, Blocks.BLAST_FURNACE), false, lava, air, s(Blocks.ANVIL, Blocks.CAMPFIRE));
            case BLOOD_MANOR -> new Palette(s(Blocks.DARK_OAK_PLANKS, Blocks.RED_NETHER_BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.NETHER_BRICKS),
                    s(Blocks.RED_NETHER_BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_DARK_OAK_LOG), d(Blocks.DARK_OAK_LOG), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.BOOKSHELF, Blocks.RED_WOOL, Blocks.CHAIN), true, air, d(Blocks.RED_CARPET), s(Blocks.RED_CANDLE, Blocks.FLOWER_POT));
            case WARCAMP -> new Palette(s(Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.GRAVEL, Blocks.COBBLESTONE),
                    s(Blocks.COBBLESTONE, Blocks.SPRUCE_LOG, Blocks.STONE, Blocks.ANDESITE), d(Blocks.SPRUCE_LOG), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.HAY_BLOCK, Blocks.BARREL, Blocks.SPRUCE_FENCE), false, air, air, s(Blocks.CAMPFIRE, Blocks.BARREL, Blocks.RED_BANNER));
            case SLIME_PITS -> new Palette(s(Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.PACKED_MUD, Blocks.MUDDY_MANGROVE_ROOTS),
                    s(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.MOSS_BLOCK), d(Blocks.MANGROVE_LOG), lantern, d(Blocks.VERDANT_FROGLIGHT),
                    s(Blocks.SLIME_BLOCK, Blocks.MOSS_BLOCK, Blocks.MANGROVE_ROOTS), false, water, d(Blocks.MOSS_CARPET), s(Blocks.SLIME_BLOCK, Blocks.MANGROVE_ROOTS));
            case INFESTED_LAB -> new Palette(s(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.WHITE_CONCRETE),
                    s(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.IRON_BLOCK), d(Blocks.IRON_BLOCK), lantern, d(Blocks.SEA_LANTERN),
                    s(Blocks.IRON_BARS, Blocks.GLASS, Blocks.CHAIN), false, air, air, s(Blocks.BREWING_STAND, Blocks.IRON_TRAPDOOR));
            case FROST_VAULT -> new Palette(s(Blocks.PACKED_ICE, Blocks.SNOW_BLOCK, Blocks.BLUE_ICE, Blocks.PACKED_ICE),
                    s(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK), d(Blocks.BLUE_ICE), lantern, d(Blocks.PEARLESCENT_FROGLIGHT),
                    s(Blocks.ICE, Blocks.SNOW_BLOCK, Blocks.CHAIN), false, air, d(Blocks.SNOW), s(Blocks.POWDER_SNOW, Blocks.ICE));
            case STARFALLEN_SPIRE -> new Palette(s(Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.AMETHYST_BLOCK),
                    s(Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK), d(Blocks.PURPUR_PILLAR), d(Blocks.PEARLESCENT_FROGLIGHT),
                    d(Blocks.PEARLESCENT_FROGLIGHT), s(Blocks.AMETHYST_CLUSTER, Blocks.CRYING_OBSIDIAN, Blocks.CHAIN), false, air, air,
                    s(Blocks.END_ROD, Blocks.AMETHYST_CLUSTER));
            case DROWNED_ABYSS -> new Palette(s(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS),
                    s(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE), d(Blocks.DARK_PRISMARINE), d(Blocks.SEA_LANTERN),
                    d(Blocks.SEA_LANTERN), s(Blocks.WET_SPONGE, Blocks.TUBE_CORAL_BLOCK, Blocks.CHAIN), false, water, air,
                    s(Blocks.SEA_PICKLE, Blocks.DEAD_BRAIN_CORAL));
            case SHADOW_DOJO -> new Palette(s(Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.BAMBOO_MOSAIC),
                    s(Blocks.DARK_OAK_PLANKS, Blocks.WHITE_WOOL, Blocks.STRIPPED_DARK_OAK_LOG), d(Blocks.DARK_OAK_LOG), lantern, d(Blocks.OCHRE_FROGLIGHT),
                    s(Blocks.BAMBOO_BLOCK, Blocks.CHERRY_LEAVES, Blocks.CHAIN), false, air, air, s(Blocks.LANTERN, Blocks.FLOWER_POT, Blocks.BAMBOO_BLOCK));
            case CLOCKWORK_FOUNDRY -> new Palette(s(Blocks.CUT_COPPER, Blocks.EXPOSED_CUT_COPPER, Blocks.SMOOTH_STONE, Blocks.CUT_COPPER),
                    s(Blocks.COPPER_BLOCK, Blocks.CUT_COPPER, Blocks.SMOOTH_STONE), d(Blocks.COPPER_BLOCK), lantern, d(Blocks.REDSTONE_BLOCK),
                    s(Blocks.IRON_BARS, Blocks.PISTON, Blocks.CHAIN), false, air, air, s(Blocks.LIGHTNING_ROD, Blocks.OBSERVER));
            case CINDER_ROOST -> new Palette(s(Blocks.BASALT, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.SMOOTH_BASALT),
                    s(Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.GILDED_BLACKSTONE), d(Blocks.POLISHED_BASALT), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.GOLD_BLOCK, Blocks.GILDED_BLACKSTONE, Blocks.MAGMA_BLOCK), false, lava, air, s(Blocks.GOLD_BLOCK, Blocks.CAMPFIRE));
            case HELLFRONT -> new Palette(s(Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.GRAY_CONCRETE_POWDER, Blocks.COBBLESTONE),
                    s(Blocks.GRAY_CONCRETE, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.ANDESITE), d(Blocks.GRAY_CONCRETE), lantern, d(Blocks.SHROOMLIGHT),
                    s(Blocks.IRON_BARS, Blocks.COBWEB, Blocks.CHAIN), false, air, air, s(Blocks.CAMPFIRE, Blocks.IRON_BARS));
            case SCULK_DEEP -> new Palette(s(Blocks.SCULK, Blocks.DEEPSLATE_TILES, Blocks.SCULK, Blocks.COBBLED_DEEPSLATE),
                    s(Blocks.DEEPSLATE_TILES, Blocks.SCULK, Blocks.DEEPSLATE_BRICKS), d(Blocks.REINFORCED_DEEPSLATE), soul, d(Blocks.SEA_LANTERN),
                    s(Blocks.SCULK_SENSOR, Blocks.SCULK, Blocks.CHAIN), false, air, air, s(Blocks.SCULK_SENSOR, Blocks.CANDLE, Blocks.SCULK_SHRIEKER));
            case VOID_CITADEL -> new Palette(s(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.OBSIDIAN, Blocks.POLISHED_BLACKSTONE),
                    s(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.POLISHED_BLACKSTONE_BRICKS), d(Blocks.CRYING_OBSIDIAN), soul, d(Blocks.END_ROD),
                    s(Blocks.CRYING_OBSIDIAN, Blocks.END_ROD, Blocks.CHAIN), false, air, air, s(Blocks.END_ROD, Blocks.AMETHYST_CLUSTER));
            case THRONE_BELOW -> new Palette(s(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.DEEPSLATE_TILES,
                    Blocks.POLISHED_BLACKSTONE_BRICKS), s(Blocks.DEEPSLATE_TILES, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_DEEPSLATE_TILES),
                    d(Blocks.OBSIDIAN), soul, d(Blocks.CRYING_OBSIDIAN), s(Blocks.SCULK, Blocks.GILDED_BLACKSTONE, Blocks.CHAIN), true, air, air,
                    s(Blocks.SOUL_CAMPFIRE, Blocks.GILDED_BLACKSTONE));
            case FORGOTTEN_LIBRARY -> new Palette(s(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS),
                    s(Blocks.BOOKSHELF, Blocks.STONE_BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.BOOKSHELF), d(Blocks.STRIPPED_DARK_OAK_LOG), lantern,
                    d(Blocks.OCHRE_FROGLIGHT), s(Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.CHAIN), true, air, d(Blocks.GRAY_CARPET),
                    s(Blocks.CANDLE, Blocks.LECTERN, Blocks.COBWEB));
            case SALT_CISTERN -> new Palette(s(Blocks.CALCITE, Blocks.DIORITE, Blocks.POLISHED_DIORITE, Blocks.DRIPSTONE_BLOCK),
                    s(Blocks.CALCITE, Blocks.POLISHED_DIORITE, Blocks.DIORITE, Blocks.DRIPSTONE_BLOCK), d(Blocks.QUARTZ_PILLAR), lantern,
                    d(Blocks.SEA_LANTERN), s(Blocks.DRIPSTONE_BLOCK, Blocks.WHITE_CONCRETE_POWDER, Blocks.CHAIN), false, water, air,
                    s(Blocks.POINTED_DRIPSTONE, Blocks.BARREL));
            case ASHEN_CATHEDRAL -> new Palette(s(Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.GRAY_CONCRETE_POWDER, Blocks.POLISHED_DEEPSLATE),
                    s(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CHISELED_DEEPSLATE), d(Blocks.POLISHED_BASALT),
                    lantern, d(Blocks.SHROOMLIGHT), s(Blocks.COAL_BLOCK, Blocks.IRON_BARS, Blocks.CHAIN), true, air, air,
                    s(Blocks.CANDLE, Blocks.CAMPFIRE, Blocks.WITHER_SKELETON_SKULL));
            case GLASS_GARDEN -> new Palette(s(Blocks.MOSS_BLOCK, Blocks.CALCITE, Blocks.MOSS_BLOCK, Blocks.AMETHYST_BLOCK),
                    s(Blocks.CALCITE, Blocks.TINTED_GLASS, Blocks.AMETHYST_BLOCK, Blocks.MOSS_BLOCK), d(Blocks.QUARTZ_PILLAR),
                    d(Blocks.PEARLESCENT_FROGLIGHT), d(Blocks.PEARLESCENT_FROGLIGHT),
                    s(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.AMETHYST_BLOCK, Blocks.CHAIN), false, air, d(Blocks.MOSS_CARPET),
                    s(Blocks.AMETHYST_CLUSTER, Blocks.FLOWERING_AZALEA, Blocks.SPORE_BLOSSOM));
            case IRON_NECROPOLIS -> new Palette(s(Blocks.DEEPSLATE_TILES, Blocks.IRON_BLOCK, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES),
                    s(Blocks.POLISHED_DEEPSLATE, Blocks.IRON_BLOCK, Blocks.DEEPSLATE_BRICKS, Blocks.WAXED_OXIDIZED_CUT_COPPER), d(Blocks.IRON_BLOCK), soul,
                    Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true),
                    s(Blocks.IRON_BARS, Blocks.ANVIL, Blocks.CHAIN), false, air, air, s(Blocks.LIGHTNING_ROD, Blocks.SOUL_CAMPFIRE, Blocks.SKELETON_SKULL));
        };
    }
}
