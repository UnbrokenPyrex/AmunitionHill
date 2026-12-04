package com.tacztycoon.client;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Small money counter in a screen corner. */
public class BalanceHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null
                || !ClientData.hasAccount() || !TycoonConfig.CLIENT.showBalanceHud.get()) {
            return;
        }
        Font font = mc.font;
        String money = Money.compact(ClientData.balance());
        Component rank = Ranks.name(ClientData.rank());
        if (ClientData.prestige() > 0) {
            rank = rank.copy().append(Component.literal(" \u2605" + (ClientData.prestige() > 1 ? ClientData.prestige() : ""))
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        String company = ClientData.company().isEmpty() ? null
                : ClientData.company() + ": " + Money.compact(ClientData.companyBalance());
        int w = Math.max(font.width(money) + 12, font.width(rank)) + 6;
        if (company != null) {
            w = Math.max(w, font.width(company) + 6);
        }
        int h = company == null ? 22 : 32;
        int x;
        int y;
        switch (TycoonConfig.CLIENT.hudCorner.get()) {
            case TOP_RIGHT -> {
                x = screenWidth - w - 4;
                y = 4;
            }
            case BOTTOM_LEFT -> {
                x = 4;
                y = screenHeight - h - 4;
            }
            case BOTTOM_RIGHT -> {
                x = screenWidth - w - 4;
                y = screenHeight - h - 4;
            }
            default -> {
                x = 4;
                y = 4;
            }
        }
        graphics.fill(x, y, x + w, y + h, 0x90000000);
        graphics.fill(x, y, x + 2, y + h, 0xFF3FAE4A);
        // coin
        graphics.fill(x + 5, y + 3, x + 12, y + 10, 0xFFE0B23A);
        graphics.fill(x + 6, y + 4, x + 11, y + 9, 0xFFF4D36B);
        graphics.drawString(font, money, x + 15, y + 3, 0xFF7CF07C, true);
        graphics.drawString(font, rank, x + 5, y + 12, 0xFFB0B0B0, true);
        if (company != null) {
            graphics.drawString(font, company, x + 5, y + 22, 0xFF8FC2FF, true);
        }
    }
}
