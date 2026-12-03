package com.tacztycoon.compat.jei;

import com.tacztycoon.machine.MachineType;
import com.tacztycoon.recipe.MachineRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MachineRecipeCategory implements IRecipeCategory<MachineRecipe> {
    private static final int WIDTH = 150;

    private final MachineType machine;
    private final RecipeType<MachineRecipe> type;
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final int height;

    public MachineRecipeCategory(IGuiHelper gui, MachineType machine, RecipeType<MachineRecipe> type, ItemStack iconStack) {
        this.machine = machine;
        this.type = type;
        this.height = machine.inputs() > 3 ? 48 : 30;
        this.background = gui.createBlankDrawable(WIDTH, height);
        this.icon = gui.createDrawableItemStack(iconStack);
        this.slot = gui.getSlotDrawable();
    }

    @Override
    public RecipeType<MachineRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.tacztycoon." + machine.id());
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
    public void setRecipe(IRecipeLayoutBuilder builder, MachineRecipe recipe, IFocusGroup focuses) {
        List<MachineRecipe.Input> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            MachineRecipe.Input in = inputs.get(i);
            int x = 1 + (i % 3) * 18;
            int y = 1 + (i / 3) * 18;
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack s : in.ingredient().getItems()) {
                ItemStack c = s.copy();
                c.setCount(in.count());
                stacks.add(c);
            }
            IRecipeSlotBuilder slotBuilder = builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                    .setBackground(slot, -1, -1)
                    .addItemStacks(stacks);
            if (!in.consume()) {
                slotBuilder.addTooltipCallback((view, tooltip) ->
                        tooltip.add(Component.translatable("jei.tacztycoon.not_consumed").withStyle(ChatFormatting.GOLD)));
            }
        }
        int outY = machine.inputs() > 3 ? 10 : 1;
        builder.addSlot(RecipeIngredientRole.OUTPUT, 96, outY)
                .setBackground(slot, -1, -1)
                .addItemStack(recipe.result());
    }

    @Override
    public void draw(MachineRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics g, double mouseX, double mouseY) {
        int ay = machine.inputs() > 3 ? 14 : 5;
        g.fill(62, ay + 3, 84, ay + 7, 0xFF8B8B8B);
        g.fill(84, ay, 86, ay + 10, 0xFF8B8B8B);
        g.fill(86, ay + 2, 88, ay + 8, 0xFF8B8B8B);
        String time = String.format(Locale.ROOT, "%.1fs", recipe.time() / 20.0F);
        String fe = String.format(Locale.ROOT, "%,d FE", (long) recipe.time() * recipe.energyPerTick());
        var font = Minecraft.getInstance().font;
        g.drawString(font, time, WIDTH - font.width(time), ay - 1, 0x606060, false);
        g.drawString(font, fe, WIDTH - font.width(fe), ay + 9, 0x606060, false);
    }
}
