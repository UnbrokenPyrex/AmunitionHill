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
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import com.tacztycoon.client.screen.MachineScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

/**
 * Shows every Tycoon machine recipe in JEI, with the "+" button filling an open machine (or drawing a blueprint at the
 * Drafting Table) and the machine's progress arrow opening its recipes. Only loaded when JEI is installed.
 */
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
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        var helper = registration.getTransferHelper();
        for (MachineType type : MachineType.values()) {
            registration.addRecipeTransferHandler(new MachineTransferHandler(type, TYPES.get(type), helper), TYPES.get(type));
        }
        registration.addRecipeTransferHandler(new DraftingTransferHandler(DraftingRecipeCategory.TYPE, helper), DraftingRecipeCategory.TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // click a machine's progress arrow to see what it makes
        registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
            @Override
            public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(MachineScreen screen) {
                return screen.extraAreas();
            }

            @Override
            public java.util.Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double guiMouseX, double guiMouseY) {
                return java.util.List.of(IGuiClickableArea.createBasic(MachineScreen.ARROW_X, MachineScreen.ARROW_Y, 24, 11,
                        TYPES.get(screen.getMenu().type())));
            }
        });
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
