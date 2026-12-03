package com.tacztycoon.loot;

import com.tacztycoon.TaczTycoon;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModLoot {
    public static final DeferredRegister<LootItemFunctionType> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, TaczTycoon.MODID);
    public static final RegistryObject<LootItemFunctionType> RANDOM_BLUEPRINT =
            FUNCTIONS.register("random_blueprint", () -> new LootItemFunctionType(new RandomBlueprintFunction.Serializer()));

    private ModLoot() {
    }
}
