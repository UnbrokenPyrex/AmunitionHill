package com.tacztycoon.client.screen;

import com.tacztycoon.machine.GeneratorBlockEntity;
import com.tacztycoon.machine.GeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.Locale;

public class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> {
    private static final int ENERGY_X = 158;
    private static final int ENERGY_Y = 17;
    private static final int ENERGY_W = 10;
    private static final int ENERGY_H = 54;

    public GeneratorScreen(GeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        GuiDraw.panel(g, x, y, this.imageWidth, this.imageHeight);
        for (Slot s : this.menu.slots) {
            GuiDraw.slot(g, x + s.x - 1, y + s.y - 1);
        }
        // flame
        int fx = x + 81;
        int fy = y + 25;
        g.fill(fx, fy, fx + 14, fy + 14, 0xFF15181B);
        int h = (int) (14 * this.menu.burn());
        if (h > 0) {
            g.fillGradient(fx, fy + 14 - h, fx + 14, fy + 14, 0xFFFFD24A, 0xFFE0581E);
        }
        GuiDraw.inset(g, x + ENERGY_X - 1, y + ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, 0xFF202020);
        int e = (int) ((long) ENERGY_H * this.menu.energy() / GeneratorBlockEntity.CAPACITY);
        if (e > 0) {
            g.fillGradient(x + ENERGY_X, y + ENERGY_Y + ENERGY_H - e, x + ENERGY_X + ENERGY_W, y + ENERGY_Y + ENERGY_H, 0xFFE04040, 0xFF801818);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GuiDraw.fit(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 16, GuiDraw.TITLE, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GuiDraw.TEXT, false);
        Component status = this.menu.burn() > 0
                ? Component.translatable("gui.tacztycoon.generator.burning", GeneratorBlockEntity.GENERATION)
                : Component.translatable("gui.tacztycoon.generator.idle");
        // in the empty space left of the fuel slot, wrapped if needed
        GuiDraw.wrap(g, this.font, status, 8, 22, 70, this.menu.burn() > 0 ? GuiDraw.GOOD : GuiDraw.TEXT_DIM, 0.85F, 4);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int ex = this.leftPos + ENERGY_X;
        int ey = this.topPos + ENERGY_Y;
        if (mouseX >= ex && mouseX < ex + ENERGY_W && mouseY >= ey && mouseY < ey + ENERGY_H) {
            g.renderTooltip(this.font, Component.literal(String.format(Locale.ROOT, "%,d / %,d FE",
                    this.menu.energy(), GeneratorBlockEntity.CAPACITY)), mouseX, mouseY);
            return;
        }
        this.renderTooltip(g, mouseX, mouseY);
    }
}
