package com.tacztycoon.compat.jei;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.drafting.DraftingTableMenu;
import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.recipe.MachineRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import com.tacztycoon.registry.ModItems;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

/** Shows every Tycoon machine recipe in JEI. Only loaded when JEI is installed. */
@JeiPlugin
public class TycoonJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = TaczTycoon.id("jei");
    static final Map<MachineType, RecipeType<MachineRecipe>> TYPES = new EnumMap<>(MachineType.class);

    static {
        for (MachineType type : MachineType.values()) {
            TYPES.put(type, RecipeType.create(TaczTycoon.MODID, type.id(), MachineRecipe.class));
        }
    }

    static ItemStack machineStack(MachineType type) {
        var item = ForgeRegistries.ITEMS.getValue(TaczTycoon.id(type.id()));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        for (MachineType type : MachineType.values()) {
            registration.addRecipeCategories(new MachineRecipeCategory(gui, type, TYPES.get(type), machineStack(type)));
        }
        registration.addRecipeCategories(new DraftingRecipeCategory(gui, new ItemStack(ModItems.DRAFTING_TABLE.get())));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity.clearCaches(); // the client recipe list may have just been replaced
            registration.addRecipes(TYPES.get(type), MachineBlockEntity.recipesFor(level.getRecipeManager(), type));
        }
        registration.addRecipes(DraftingRecipeCategory.TYPE, DraftingTableMenu.recipes(level));
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // every blueprint is its own JEI entry (one per gun)
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, ModItems.BLUEPRINT.get(), (stack, context) -> {
            var tag = stack.getTag();
            return tag != null && tag.contains("Gun") ? tag.getString("Gun") : IIngredientSubtypeInterpreter.NONE;
        });
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineType type : MachineType.values()) {
            registration.addRecipeCatalyst(machineStack(type), TYPES.get(type));
        }
        registration.addRecipeCatalyst(new ItemStack(ModItems.DRAFTING_TABLE.get()), DraftingRecipeCategory.TYPE);
    }
}
