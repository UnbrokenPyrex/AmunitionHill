package com.tacztycoon.orders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.economy.JsonNbt;
import com.tacztycoon.recipe.TaczVersionCondition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * What traders order: data/&lt;namespace&gt;/tycoon_orders/*.json
 * <pre>{ "orders": [ { "item": "tacz:ammo", "nbt": "{AmmoId:\"tacz:9mm\"}", "min": 64, "max": 192, "rank": 0, "weight": 10 } ] }</pre>
 */
public final class OrderRegistry extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final OrderRegistry INSTANCE = new OrderRegistry();

    private volatile List<Template> templates = List.of();

    private OrderRegistry() {
        super(GSON, "tycoon_orders");
    }

    public List<Template> templates() {
        return templates;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Template> loaded = new ArrayList<>();
        List<ResourceLocation> ids = new ArrayList<>(files.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation fileId : ids) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(files.get(fileId), "tycoon orders");
                if (GsonHelper.getAsBoolean(root, "replace", false)) {
                    loaded.clear();
                }
                for (JsonElement e : GsonHelper.getAsJsonArray(root, "orders")) {
                    JsonObject o = GsonHelper.convertToJsonObject(e, "order");
                    ResourceLocation itemId = new ResourceLocation(GsonHelper.getAsString(o, "item"));
                    if (!ForgeRegistries.ITEMS.containsKey(itemId)) {
                        continue;
                    }
                    if (o.has("requires") && !ModList.get().isLoaded(GsonHelper.getAsString(o, "requires"))) {
                        continue;
                    }
                    if (o.has("tacz_min") && !TaczVersionCondition.isAtLeast(GsonHelper.getAsString(o, "tacz_min"))) {
                        continue;
                    }
                    CompoundTag nbt = o.has("nbt") ? JsonNbt.parse(o.get("nbt")) : null;
                    int min = Math.max(1, GsonHelper.getAsInt(o, "min", 1));
                    int max = Math.max(min, GsonHelper.getAsInt(o, "max", min));
                    loaded.add(new Template(ForgeRegistries.ITEMS.getValue(itemId), nbt, min, max,
                            GsonHelper.getAsInt(o, "rank", 0), Math.max(1, GsonHelper.getAsInt(o, "weight", 10))));
                }
            } catch (Exception ex) {
                TaczTycoon.LOGGER.error("Could not read tycoon orders from {}", fileId, ex);
            }
        }
        templates = List.copyOf(loaded);
        TaczTycoon.LOGGER.info("Loaded {} tycoon delivery order types", loaded.size());
    }

    public record Template(Item item, @Nullable CompoundTag nbt, int min, int max, int rank, int weight) {
    }
}
