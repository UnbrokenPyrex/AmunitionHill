package com.tacztycoon.economy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.recipe.TaczVersionCondition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import com.tacztycoon.compat.TaczCompat;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Loads data/&lt;namespace&gt;/tycoon_shop/*.json:
 * <pre>{ "category": "create", "replace": false,
 *   "offers": [ { "item": "create:mechanical_press", "count": 1, "price": 60, "rank": 0, "nbt": "{...}" } ] }</pre>
 * Offers for items from mods that are not installed are skipped.
 */
public final class ShopRegistry extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final ShopRegistry INSTANCE = new ShopRegistry();

    private volatile List<ShopOffer> offers = List.of();
    @Nullable
    private volatile List<ShopOffer> available;
    @Nullable
    private volatile List<ShopOffer> blackMarket;

    private ShopRegistry() {
        super(GSON, "tycoon_shop");
    }

    /** Offers whose guns / ammo / attachments / blueprints exist in the installed TaCZ version (not the Black Market pool). */
    public List<ShopOffer> offers() {
        List<ShopOffer> list = available;
        if (list == null) {
            filter();
            list = available;
        }
        return list;
    }

    /** Everything the Black Market can pick from (see {@link BlackMarket}). */
    public List<ShopOffer> blackMarketPool() {
        List<ShopOffer> list = blackMarket;
        if (list == null) {
            filter();
            list = blackMarket;
        }
        return list;
    }

    private void filter() {
        List<ShopOffer> regular = new ArrayList<>();
        List<ShopOffer> black = new ArrayList<>();
        for (ShopOffer offer : offers) {
            if (TaczCompat.isAvailable(offer.stack())) {
                (BlackMarket.CATEGORY.equals(offer.category()) ? black : regular).add(offer);
            }
        }
        blackMarket = List.copyOf(black);
        available = List.copyOf(regular);
    }

    /** Every loaded offer, including ones for content that is not installed. */
    public List<ShopOffer> allOffers() {
        return offers;
    }

    /** Called after TaCZ reloads its gun packs. */
    public void invalidateAvailability() {
        available = null;
        blackMarket = null;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        List<ShopOffer> loaded = new ArrayList<>();
        List<ResourceLocation> ids = new ArrayList<>(files.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation fileId : ids) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(files.get(fileId), "tycoon shop");
                if (GsonHelper.getAsBoolean(root, "replace", false)) {
                    loaded.clear();
                }
                String fileCategory = GsonHelper.getAsString(root, "category", "misc");
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "offers")) {
                    JsonObject o = GsonHelper.convertToJsonObject(element, "shop offer");
                    ResourceLocation itemId = new ResourceLocation(GsonHelper.getAsString(o, "item"));
                    if (!ForgeRegistries.ITEMS.containsKey(itemId)) {
                        continue;
                    }
                    if (o.has("requires") && !ModList.get().isLoaded(GsonHelper.getAsString(o, "requires"))) {
                        continue; // e.g. Tinkers' casts are only useful with Tinkers installed
                    }
                    if (o.has("tacz_min") && !TaczVersionCondition.isAtLeast(GsonHelper.getAsString(o, "tacz_min"))) {
                        continue; // gun or item only exists in a newer TaCZ
                    }
                    Item item = ForgeRegistries.ITEMS.getValue(itemId);
                    ItemStack stack = new ItemStack(item, 1);
                    int count = Mth.clamp(GsonHelper.getAsInt(o, "count", 1), 1, Math.max(1, stack.getMaxStackSize()));
                    stack.setCount(count);
                    if (o.has("nbt")) {
                        stack.setTag(JsonNbt.parse(o.get("nbt")));
                    }
                    long price = Money.toCents(GsonHelper.getAsDouble(o, "price"));
                    if (price <= 0) {
                        continue;
                    }
                    int rank = Mth.clamp(GsonHelper.getAsInt(o, "rank", 0), 0, Ranks.count() - 1);
                    String category = GsonHelper.getAsString(o, "category", fileCategory);
                    loaded.add(new ShopOffer(stack, price, rank, category));
                }
            } catch (Exception e) {
                TaczTycoon.LOGGER.error("Could not read tycoon shop from {}", fileId, e);
            }
        }
        offers = List.copyOf(loaded);
        available = null;
        blackMarket = null;
        TaczTycoon.LOGGER.info("Loaded {} tycoon shop offers", loaded.size());
    }
}
