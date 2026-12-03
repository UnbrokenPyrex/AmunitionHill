package com.tacztycoon.compat.jei;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.recipe.MachineRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Drafting Table recipes in JEI: materials -> blueprint. */
public class DraftingRecipeCategory implements IRecipeCategory<DraftingRecipe> {
    public static final RecipeType<DraftingRecipe> TYPE = RecipeType.create(TaczTycoon.MODID, "drafting", DraftingRecipe.class);
    private static final int WIDTH = 140;
    private static final int HEIGHT = 20;
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;

    public DraftingRecipeCategory(IGuiHelper gui, ItemStack iconStack) {
        this.background = gui.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = gui.createDrawableItemStack(iconStack);
        this.slot = gui.getSlotDrawable();
    }

    @Override
    public RecipeType<DraftingRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.tacztycoon.drafting_table");
    }

    @Override
    @SuppressWarnings("removal")
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DraftingRecipe recipe, IFocusGroup focuses) {
        List<MachineRecipe.Input> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            MachineRecipe.Input in = inputs.get(i);
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack s : in.ingredient().getItems()) {
                stacks.add(s.copyWithCount(in.count()));
            }
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * 18, 2).setBackground(slot, -1, -1).addItemStacks(stacks);
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 19, 2).setBackground(slot, -1, -1).addItemStack(recipe.result());
    }

    @Override
    public void draw(DraftingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        int ax = WIDTH - 19 - 22;
        g.fill(ax, 8, ax + 14, 12, 0xFF8B8B8B);
        g.fill(ax + 14, 5, ax + 16, 15, 0xFF8B8B8B);
        g.fill(ax + 16, 7, ax + 18, 13, 0xFF8B8B8B);
    }

    public int getWidth() {
        return WIDTH;
    }

    public int getHeight() {
        return HEIGHT;
    }
}
