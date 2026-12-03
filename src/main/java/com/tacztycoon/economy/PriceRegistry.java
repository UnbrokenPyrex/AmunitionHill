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
 */
public final class PriceRegistry extends SimpleJsonResourceReloadListener {
    public static final PriceRegistry INSTANCE = new PriceRegistry();
    private static final Gson GSON = new GsonBuilder().create();

    private volatile PriceTable table = PriceTable.EMPTY;

    private PriceRegistry() {
        super(GSON, "tycoon_prices");
    }

    public PriceTable table() {
        return table;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<String, PriceEntry> merged = new LinkedHashMap<>();
        List<ResourceLocation> ids = new ArrayList<>(files.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation fileId : ids) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(files.get(fileId), "tycoon prices");
                if (GsonHelper.getAsBoolean(root, "replace", false)) {
                    merged.clear();
                }
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "entries")) {
                    JsonObject o = GsonHelper.convertToJsonObject(element, "price entry");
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
                    } else {
                        merged.put(key, new PriceEntry(item, nbt, cents));
                    }
                }
            } catch (Exception e) {
                TaczTycoon.LOGGER.error("Could not read tycoon prices from {}", fileId, e);
            }
        }
        table = new PriceTable(new ArrayList<>(merged.values()));
        TaczTycoon.LOGGER.info("Loaded {} tycoon sell prices", merged.size());
    }
}
