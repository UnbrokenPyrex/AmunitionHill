package com.tacztycoon.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.item.BlueprintItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.ArrayList;
import java.util.List;

/**
 * Loot function: turns the item into a blueprint for a random gun from a list, skipping guns this TaCZ version does
 * not have. {@code "legendary": true} makes legendary (tier 5) blueprints. If none of the guns exist, gives paper.
 * <pre>{"function": "tacztycoon:random_blueprint", "guns": ["tacz:ak47", "tacz:m4a1"], "legendary": false}</pre>
 */
public class RandomBlueprintFunction extends LootItemConditionalFunction {
    private final List<String> guns;
    private final boolean legendary;

    RandomBlueprintFunction(LootItemCondition[] conditions, List<String> guns, boolean legendary) {
        super(conditions);
        this.guns = List.copyOf(guns);
        this.legendary = legendary;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        List<String> present = new ArrayList<>();
        for (String g : guns) {
            ResourceLocation id = ResourceLocation.tryParse(g);
            if (id != null && (!TaczCompat.available() || TaczCompat.gunExists(id))) {
                present.add(g);
            }
        }
        if (present.isEmpty()) {
            return new ItemStack(Items.PAPER, 3);
        }
        String pick = present.get(ctx.getRandom().nextInt(present.size()));
        return BlueprintItem.of(pick, legendary ? 5 : 0);
    }

    @Override
    public LootItemFunctionType getType() {
        return ModLoot.RANDOM_BLUEPRINT.get();
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<RandomBlueprintFunction> {
        @Override
        public void serialize(JsonObject json, RandomBlueprintFunction fn, JsonSerializationContext ctx) {
            super.serialize(json, fn, ctx);
            JsonArray arr = new JsonArray();
            fn.guns.forEach(arr::add);
            json.add("guns", arr);
            json.addProperty("legendary", fn.legendary);
        }

        @Override
        public RandomBlueprintFunction deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conditions) {
            List<String> guns = new ArrayList<>();
            for (JsonElement e : GsonHelper.getAsJsonArray(json, "guns")) {
                guns.add(e.getAsString());
            }
            return new RandomBlueprintFunction(conditions, guns, GsonHelper.getAsBoolean(json, "legendary", false));
        }
    }
}
