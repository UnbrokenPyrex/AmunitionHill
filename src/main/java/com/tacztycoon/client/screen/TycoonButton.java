package com.tacztycoon.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button in the Tycoon look: gunmetal face, brass edge when hovered, a green face for the main action. */
public class TycoonButton extends Button {
    private final boolean primary;

    public TycoonButton(int x, int y, int w, int h, Component label, OnPress onPress, boolean primary) {
        super(x, y, w, h, label, onPress, DEFAULT_NARRATION);
        this.primary = primary;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hot = this.active && isHoveredOrFocused();
        g.fill(x, y, x + w, y + h, GuiDraw.OUTLINE);
        int top, bottom;
        if (!this.active) {
            top = 0xFF2A2E33;
            bottom = 0xFF202327;
        } else if (this.primary) {
            top = hot ? 0xFF5E8A4C : 0xFF4C7440;
            bottom = hot ? 0xFF3E6232 : 0xFF33522A;
        } else {
            top = hot ? 0xFF4A535D : 0xFF3A424B;
            bottom = hot ? 0xFF353C44 : 0xFF2A3036;
        }
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, top, bottom);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, this.active ? 0x50FFFFFF : 0x18FFFFFF);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, hot ? GuiDraw.BRASS : 0x40000000);
        int color = this.active ? 0xFFF4EBD6 : 0xFF7A8088;
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x + w / 2, y + (h - 8) / 2, color);
    }
}
