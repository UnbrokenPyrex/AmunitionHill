package com.tacztycoon.economy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads data/&lt;namespace&gt;/tycoon_prices/*.json:
 * <pre>{ "replace": false, "entries": [ { "item": "tacz:modern_kinetic_gun", "nbt": "{GunId:\"tacz:ak47\"}", "price": 355 } ] }</pre>
 * Files load in id order; a later entry for the same item + nbt overrides an earlier one, price 0 removes it.
 * An entry may name an item tag instead ({ "tag": "forge:ingots/steel", "price": 4 }): every item in the tag gets that price,
 * unless an entry names the item itself. Tags are read once they are loaded (on every data reload).
 */
public final class PriceRegistry extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final PriceRegistry INSTANCE = new PriceRegistry();

    private volatile PriceTable table = PriceTable.EMPTY;
    private volatile Map<String, PriceEntry> itemEntries = Map.of();
    private volatile List<TagEntry> tagEntries = List.of();
    private volatile java.util.Set<String> removed = java.util.Set.of();

    private record TagEntry(net.minecraft.tags.TagKey<Item> tag, CompoundTag nbt, long cents) {
    }

    private PriceRegistry() {
        super(GSON, "tycoon_prices");
    }

    public PriceTable table() {
        return table;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<String, PriceEntry> merged = new LinkedHashMap<>();
        List<TagEntry> tags = new ArrayList<>();
        java.util.Set<String> gone = new java.util.HashSet<>();
        List<ResourceLocation> ids = new ArrayList<>(files.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation fileId : ids) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(files.get(fileId), "tycoon prices");
                if (GsonHelper.getAsBoolean(root, "replace", false)) {
                    merged.clear();
                    tags.clear();
                }
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "entries")) {
                    JsonObject o = GsonHelper.convertToJsonObject(element, "price entry");
                    if (o.has("tag")) {
                        tags.add(new TagEntry(net.minecraft.tags.ItemTags.create(new ResourceLocation(GsonHelper.getAsString(o, "tag"))),
                                o.has("nbt") ? JsonNbt.parse(o.get("nbt")) : null, Money.toCents(GsonHelper.getAsDouble(o, "price"))));
                        continue;
                    }
                    ResourceLocation itemId = new ResourceLocation(GsonHelper.getAsString(o, "item"));
                    if (!ForgeRegistries.ITEMS.containsKey(itemId)) {
                        continue; // item from a mod that is not installed
                    }
                    Item item = ForgeRegistries.ITEMS.getValue(itemId);
                    CompoundTag nbt = o.has("nbt") ? JsonNbt.parse(o.get("nbt")) : null;
                    long cents = Money.toCents(GsonHelper.getAsDouble(o, "price"));
                    String key = itemId + "|" + (nbt == null ? "" : nbt.toString());
                    if (cents <= 0) {
                        merged.remove(key);
                        gone.add(key);
                    } else {
                        merged.put(key, new PriceEntry(item, nbt, cents));
                        gone.remove(key);
                    }
                }
            } catch (Exception e) {
                TaczTycoon.LOGGER.error("Could not read tycoon prices from {}", fileId, e);
            }
        }
        itemEntries = merged;
        tagEntries = tags;
        removed = gone;
        rebuild();
    }

    /** Builds the table from the item entries and the tag entries (as the tags stand now). */
    public void rebuild() {
        Map<String, PriceEntry> all = new LinkedHashMap<>();
        int fromTags = 0;
        for (TagEntry t : tagEntries) {
            for (net.minecraft.core.Holder<Item> h : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(t.tag())) {
                ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(h.value());
                String key = id + "|" + (t.nbt() == null ? "" : t.nbt().toString());
                if (t.cents() <= 0) {
                    all.remove(key);
                } else if (!all.containsKey(key)) {
                    all.put(key, new PriceEntry(h.value(), t.nbt(), t.cents()));
                }
            }
        }
        fromTags = all.size();
        all.putAll(itemEntries);
        removed.forEach(all::remove);
        table = new PriceTable(new ArrayList<>(all.values()));
        TaczTycoon.LOGGER.info("Loaded {} tycoon sell prices ({} from tags)", all.size(), fromTags);
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
    public static final class Tags {
        private Tags() {
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onTagsUpdated(net.minecraftforge.event.TagsUpdatedEvent event) {
            if (event.getUpdateCause() == net.minecraftforge.event.TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                INSTANCE.rebuild();
            }
        }
    }
}
