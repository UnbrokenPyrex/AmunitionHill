package com.tacztycoon.client.screen;

import com.tacztycoon.machine.RedstoneMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** The small redstone-mode button in the corner of a machine screen (cycles through the modes via a menu button click). */
public final class RedstoneButton {
    public static final int SIZE = 14;
    private final int x;
    private final int y;
    private final int buttonId;

    public RedstoneButton(int x, int y, int buttonId) {
        this.x = x;
        this.y = y;
        this.buttonId = buttonId;
    }

    public boolean isOver(double mx, double my, int left, int top) {
        return mx >= left + x && mx < left + x + SIZE && my >= top + y && my < top + y + SIZE;
    }

    public void render(GuiGraphics g, int left, int top, RedstoneMode mode, int mx, int my) {
        int bx = left + x;
        int by = top + y;
        GuiDraw.inset(g, bx, by, SIZE, SIZE, isOver(mx, my, left, top) ? GuiDraw.HOVER : GuiDraw.SLOT_FACE);
        g.pose().pushPose();
        g.pose().translate(bx + 1, by + 1, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.renderItem(mode.icon(), 0, 0);
        g.pose().popPose();
    }

    /** @return true if the tooltip was drawn. */
    public boolean tooltip(GuiGraphics g, Font font, int left, int top, RedstoneMode mode, int mx, int my) {
        if (!isOver(mx, my, left, top)) {
            return false;
        }
        g.renderComponentTooltip(font, List.of(
                Component.translatable("gui.tacztycoon.redstone", mode.label()).withStyle(ChatFormatting.RED),
                mode.description().copy().withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.tacztycoon.redstone.click").withStyle(ChatFormatting.DARK_GRAY)), mx, my);
        return true;
    }

    public boolean click(double mx, double my, int left, int top, int containerId) {
        if (!isOver(mx, my, left, top)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null) {
            mc.gameMode.handleInventoryButtonClick(containerId, buttonId);
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }
}
