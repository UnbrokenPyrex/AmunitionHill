package com.tacztycoon.recipe;

import com.tacztycoon.TaczTycoon;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, TaczTycoon.MODID);
    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, TaczTycoon.MODID);

    public static final RegistryObject<RecipeType<MachineRecipe>> MACHINE_TYPE =
            TYPES.register("machining", () -> RecipeType.simple(TaczTycoon.id("machining")));
    public static final RegistryObject<RecipeSerializer<MachineRecipe>> MACHINE_SERIALIZER =
            SERIALIZERS.register("machining", MachineRecipe.Serializer::new);

    public static final RegistryObject<RecipeType<DraftingRecipe>> DRAFTING_TYPE =
            TYPES.register("drafting", () -> RecipeType.simple(TaczTycoon.id("drafting")));
    public static final RegistryObject<RecipeSerializer<DraftingRecipe>> DRAFTING_SERIALIZER =
            SERIALIZERS.register("drafting", DraftingRecipe.Serializer::new);

    private ModRecipes() {
    }
}
