package com.tacztycoon.gunmod;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.item.TinkeredPartItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The parts a gun was built from. Guns are assembled in the Arms Fabricator from one blueprint plus any receiver,
 * barrel, trigger group (and stock) - scrap, standard, military, elite or a Tinkers' / Chlorophyte part - and the gun
 * remembers them:
 * <pre>TycoonParts: {receiver: "tacztycoon:elite_receiver", barrel: "tacztycoon:chlorophyte_gun_barrel", barrels: 2,
 *               trigger: "tacztycoon:standard_trigger_group", stock: "tacztycoon:military_stock"}</pre>
 * The parts decide the gun's quality (damage multiplier and sell value) and, for metal parts, its traits. Parts can be
 * swapped later at a Gunsmith Bench. (Older guns stored just a material name per slot; that still works.)
 */
public final class GunParts {
    public static final String TAG = "TycoonParts";
    public static final List<String> SLOTS = List.of("receiver", "barrel", "trigger", "stock");
    /** Slots whose metal part gives a trait. */
    public static final List<String> TRAIT_SLOTS = List.of("barrel", "receiver", "trigger");
    /** Elemental part sets (Arms Fabricator, no other mod needed). */
    public static final List<String> ELEMENTS = List.of("blaze", "cryo", "storm", "soul", "ender");
    /** Tinkers' Construct metals: their parts are only cast in the smeltery or built from Tinkers ingots. */
    public static final List<String> TINKERS = List.of("cobalt", "manyullyn", "hepatizon", "queens_slime", "slimesteel",
            "pig_iron", "rose_gold", "amethyst_bronze", "netherite");
    /** Metals from other mods (and vanilla copper): built in the Arms Fabricator, or cast where Tinkers has the metal. */
    public static final List<String> COMPAT = List.of("copper", "tin", "lead", "zinc", "nickel", "aluminum", "bronze", "constantan",
            "silver", "osmium", "uranium", "brass", "electrum", "refined_glowstone", "dark_steel", "energetic_alloy", "desh",
            "refined_obsidian");
    public static final List<String> MATERIALS = java.util.stream.Stream.of(TINKERS, COMPAT,
            List.of("chlorophyte", "blaze", "cryo", "storm", "soul", "ender")).flatMap(List::stream).toList();
    public static final String[] QUALITY = {"scrap", "standard", "military", "elite"};
    /** Highest level a trait can reach (parts + a weapon's built-in element). */
    public static final int MAX_LEVEL = 4;
    private static final Map<String, Integer> MATERIAL_GRADE = Map.ofEntries(Map.entry("cobalt", 3), Map.entry("manyullyn", 4),
            Map.entry("hepatizon", 4), Map.entry("queens_slime", 4), Map.entry("slimesteel", 3), Map.entry("pig_iron", 2),
            Map.entry("rose_gold", 2), Map.entry("amethyst_bronze", 3), Map.entry("netherite", 4), Map.entry("chlorophyte", 4),
            Map.entry("blaze", 3), Map.entry("cryo", 3), Map.entry("storm", 3), Map.entry("soul", 3), Map.entry("ender", 3),
            // other mods' metals: common metals are Standard grade, the rarer ones Military, Refined Obsidian Elite
            Map.entry("copper", 2), Map.entry("tin", 2), Map.entry("lead", 2), Map.entry("zinc", 2), Map.entry("nickel", 2),
            Map.entry("aluminum", 2), Map.entry("bronze", 2), Map.entry("constantan", 2), Map.entry("silver", 3), Map.entry("osmium", 3),
            Map.entry("uranium", 3), Map.entry("brass", 3), Map.entry("electrum", 3), Map.entry("refined_glowstone", 3),
            Map.entry("dark_steel", 3), Map.entry("energetic_alloy", 3), Map.entry("desh", 3), Map.entry("refined_obsidian", 4));
    /** Elemental Arms: guns with an element built in (gun id -> element, level), on top of whatever parts they have. */
    private static final Map<String, Map.Entry<String, Integer>> INTRINSIC = Map.ofEntries(
            Map.entry("tacztycoon:ember", Map.entry("blaze", 1)),
            Map.entry("tacztycoon:hellhound", Map.entry("blaze", 2)),
            Map.entry("tacztycoon:blaze_thrower", Map.entry("blaze", 3)),
            Map.entry("tacztycoon:magma_mortar", Map.entry("blaze", 3)),
            Map.entry("tacztycoon:glacier", Map.entry("cryo", 2)),
            Map.entry("tacztycoon:avalanche", Map.entry("cryo", 3)),
            Map.entry("tacztycoon:stormcaller", Map.entry("storm", 2)),
            Map.entry("tacztycoon:soulreaver", Map.entry("soul", 2)),
            Map.entry("tacztycoon:voidpiercer", Map.entry("ender", 3)));
    private static final Map<String, Integer> WEIGHT = Map.of("receiver", 3, "barrel", 3, "trigger", 2, "stock", 1);

    private GunParts() {
    }

    public static TagKey<Item> slotTag(String slot) {
        return ItemTags.create(new ResourceLocation(TaczTycoon.MODID, "gun_parts/" + slot));
    }

    @Nullable
    private static CompoundTag parts(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        return tag != null && tag.contains(TAG) ? tag.getCompound(TAG) : null;
    }

    public static boolean hasParts(ItemStack gun) {
        CompoundTag parts = parts(gun);
        return parts != null && !parts.isEmpty();
    }

    /** Which slot a part item goes in, or null if it is not a gun part. */
    @Nullable
    public static String slotOf(ItemStack part) {
        if (part.isEmpty()) {
            return null;
        }
        if (part.getItem() instanceof TinkeredPartItem t) {
            return t.slot();
        }
        for (String slot : SLOTS) {
            if (part.is(slotTag(slot))) {
                return slot;
            }
        }
        return null;
    }

    /** The part item in a slot (empty if none, or if the gun has an old material-only record). */
    public static ItemStack partStack(ItemStack gun, String slot) {
        CompoundTag parts = parts(gun);
        if (parts == null || !parts.contains(slot)) {
            return ItemStack.EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(parts.getString(slot));
        if (id == null || !parts.getString(slot).contains(":")) {
            return ItemStack.EMPTY;
        }
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        int count = "barrel".equals(slot) ? Math.max(1, parts.getInt("barrels")) : 1;
        return new ItemStack(item, count);
    }

    /** The metal (Tinkers or Chlorophyte) in a slot, or null. */
    @Nullable
    public static String installed(ItemStack gun, String slot) {
        CompoundTag parts = parts(gun);
        if (parts == null) {
            return null;
        }
        String value = parts.getString(slot);
        if (MATERIALS.contains(value)) {
            return value; // old format
        }
        ItemStack part = partStack(gun, slot);
        return part.getItem() instanceof TinkeredPartItem t ? t.material() : null;
    }

    /** The element a gun has built in (Elemental Arms), or null. */
    @Nullable
    public static Map.Entry<String, Integer> intrinsic(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains("GunId")) {
            return null;
        }
        return INTRINSIC.get(tag.getString("GunId"));
    }

    /** Trait levels by material: built-in element first, then parts in slot order. Capped at {@link #MAX_LEVEL}. */
    public static Map<String, Integer> levels(ItemStack gun) {
        Map<String, Integer> out = new LinkedHashMap<>();
        Map.Entry<String, Integer> built = intrinsic(gun);
        if (built != null) {
            out.put(built.getKey(), built.getValue());
        }
        if (hasParts(gun)) {
            for (String slot : TRAIT_SLOTS) {
                String mat = installed(gun, slot);
                if (mat != null) {
                    out.merge(mat, 1, Integer::sum);
                }
            }
        }
        out.replaceAll((k, v) -> Math.min(MAX_LEVEL, v));
        return out;
    }

    /** True if hits from this gun can trigger part or element traits. */
    public static boolean hasTraits(ItemStack gun) {
        return hasParts(gun) || intrinsic(gun) != null;
    }

    public static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> String.valueOf(level);
        };
    }

    /** Text colour for a trait (elements get their own colour). */
    public static int traitColor(String material) {
        return switch (material) {
            case "blaze" -> 0xFF8A3A;
            case "cryo" -> 0x8FD8FF;
            case "storm" -> 0xFFE45A;
            case "soul" -> 0x4FE3E0;
            case "ender" -> 0xC77DFF;
            case "chlorophyte", "uranium" -> 0x7CE08A;
            case "copper", "electrum" -> 0xFFB070;
            case "osmium", "silver" -> 0xBCE0EA;
            default -> 0xF0C850;
        };
    }

    public static int level(Map<String, Integer> levels, String material) {
        return levels.getOrDefault(material, 0);
    }

    /** 1 = scrap, 2 = standard, 3 = military, 4 = elite. */
    public static int grade(ItemStack part) {
        if (part.getItem() instanceof TinkeredPartItem t) {
            return MATERIAL_GRADE.getOrDefault(t.material(), 3);
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(part.getItem());
        if (id != null) {
            for (int i = 0; i < QUALITY.length; i++) {
                if (id.getPath().startsWith(QUALITY[i] + "_")) {
                    return i + 1;
                }
            }
        }
        return 2;
    }

    /** Weighted part grade, 1.0 (all scrap) to 4.0 (all elite); -1 if the gun has no part record. */
    public static double quality(ItemStack gun) {
        CompoundTag parts = parts(gun);
        if (parts == null) {
            return -1;
        }
        double sum = 0;
        int weight = 0;
        for (String slot : SLOTS) {
            String value = parts.getString(slot);
            int grade;
            if (MATERIALS.contains(value)) {
                grade = MATERIAL_GRADE.get(value);
            } else {
                ItemStack part = partStack(gun, slot);
                if (part.isEmpty()) {
                    continue;
                }
                grade = grade(part);
            }
            sum += grade * WEIGHT.get(slot);
            weight += WEIGHT.get(slot);
        }
        return weight == 0 ? -1 : sum / weight;
    }

    /** x0.90 for all-scrap parts, x1.00 standard, x1.10 military, x1.20 elite. Guns without a record: x1.00. */
    public static float damageMultiplier(ItemStack gun) {
        double q = quality(gun);
        return q < 0 ? 1.0F : (float) (1.0 + 0.1 * (q - 2.0));
    }

    /** "scrap" / "standard" / "military" / "elite", or null. */
    @Nullable
    public static String qualityName(ItemStack gun) {
        double q = quality(gun);
        if (q < 0) {
            return null;
        }
        return QUALITY[(int) Math.max(0, Math.min(3, Math.round(q) - 1))];
    }

    /** A copy of the gun with a different part in a slot. */
    public static ItemStack install(ItemStack gun, String slot, ItemStack part) {
        ItemStack out = gun.copy();
        CompoundTag parts = out.getOrCreateTagElement(TAG);
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(part.getItem());
        parts.putString(slot, id == null ? "" : id.toString());
        if ("barrel".equals(slot)) {
            parts.putInt("barrels", Math.max(1, parts.getInt("barrels")));
        }
        return out;
    }

    /** Record of the parts a gun is assembled from (used by the Arms Fabricator). */
    public static CompoundTag record(Map<String, ItemStack> bySlot) {
        CompoundTag parts = new CompoundTag();
        for (Map.Entry<String, ItemStack> e : bySlot.entrySet()) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(e.getValue().getItem());
            if (id != null) {
                parts.putString(e.getKey(), id.toString());
                if ("barrel".equals(e.getKey())) {
                    parts.putInt("barrels", e.getValue().getCount());
                }
            }
        }
        return parts;
    }
}
