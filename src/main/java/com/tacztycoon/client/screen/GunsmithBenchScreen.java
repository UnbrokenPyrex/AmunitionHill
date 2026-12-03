package com.tacztycoon.client.screen;

import com.tacztycoon.bench.GunsmithBenchMenu;
import com.tacztycoon.client.ClientData;
import com.tacztycoon.economy.Money;
import com.tacztycoon.gunmod.GunParts;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.Map;

/** Gun + new part -> upgraded gun; the panel on the right shows what the gun is built from. */
public class GunsmithBenchScreen extends AbstractContainerScreen<GunsmithBenchMenu> {
    private static final int PANEL_X = 140;
    private static final int PANEL_W = 128;

    public GunsmithBenchScreen(GunsmithBenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = PANEL_X + PANEL_W + 6;
        this.imageHeight = 178;
        this.inventoryLabelY = GunsmithBenchMenu.INV_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        GuiDraw.panel(g, x, y, PANEL_X, imageHeight);
        GuiDraw.panel(g, x + PANEL_X - 2, y, PANEL_W + 8, 92);
        GuiDraw.slot(g, x + GunsmithBenchMenu.GUN_X - 1, y + GunsmithBenchMenu.GUN_Y - 1);
        GuiDraw.slot(g, x + GunsmithBenchMenu.PART_X - 1, y + GunsmithBenchMenu.PART_Y - 1);
        GuiDraw.slot(g, x + GunsmithBenchMenu.OUT_X - 5, y + GunsmithBenchMenu.OUT_Y - 5);
        GuiDraw.inset(g, x + GunsmithBenchMenu.OUT_X - 4, y + GunsmithBenchMenu.OUT_Y - 4, 24, 24, GuiDraw.SLOT_FACE);
        // "+" between gun and part, arrow to the result
        int py = y + GunsmithBenchMenu.GUN_Y + 7;
        g.fill(x + 47, py - 1, x + 55, py + 1, 0xFF404040);
        g.fill(x + 50, py - 4, x + 52, py + 4, 0xFF404040);
        g.fill(x + 84, py - 1, x + 104, py + 1, 0xFF404040);
        for (int i = 0; i < 5; i++) {
            g.fill(x + 104 + i, py - 4 + i, x + 105 + i, py + 4 - i, 0xFF404040);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                GuiDraw.slot(g, x + 7 + col * 18, y + GunsmithBenchMenu.INV_Y - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            GuiDraw.slot(g, x + 7 + col * 18, y + GunsmithBenchMenu.INV_Y + 57);
        }
        GuiDraw.inset(g, x + PANEL_X + 3, y + 5, PANEL_W - 2, 82, 0xFF22262A);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0x404040, false);
        g.drawString(font, Component.translatable("gui.tacztycoon.bench.gun"), GunsmithBenchMenu.GUN_X - 2, GunsmithBenchMenu.GUN_Y - 11, 0x404040, false);
        g.drawString(font, Component.translatable("gui.tacztycoon.bench.part"), GunsmithBenchMenu.PART_X - 4, GunsmithBenchMenu.PART_Y - 11, 0x404040, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
        g.drawString(font, Component.translatable("gui.tacztycoon.bench.hint"), 8, 62, 0x707070, false);

        ItemStack result = menu.getSlot(2).getItem();
        ItemStack gun = result.isEmpty() ? menu.getSlot(0).getItem() : result;
        int px = PANEL_X + 6;
        int py = 9;
        int w = PANEL_W - 8;
        if (gun.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("gui.tacztycoon.bench.empty").getString(), w), px, py, 0x9AA4AE, false);
            return;
        }
        g.drawString(font, font.plainSubstrByWidth(gun.getHoverName().getString(), w), px, py, 0xFFFFFF, false);
        py += 11;
        String q = GunParts.qualityName(gun);
        if (q != null) {
            String mult = String.format(Locale.ROOT, "x%.2f", GunParts.damageMultiplier(gun));
            line(g, Component.translatable("gui.tacztycoon.bench.quality", Component.translatable("quality.tacztycoon." + q), mult)
                    .getString(), px, py, w, qualityColor(q));
            py += 10;
        }
        long value = ClientData.prices().unitCents(gun);
        if (value > 0) {
            line(g, Component.translatable("gui.tacztycoon.bench.value", Money.format(value)).getString(), px, py, w, 0x7CE08A);
            py += 10;
        }
        for (String slot : GunParts.SLOTS) {
            ItemStack part = GunParts.partStack(gun, slot);
            String mat = GunParts.installed(gun, slot);
            String text;
            if (!part.isEmpty()) {
                text = part.getHoverName().getString() + (part.getCount() > 1 ? " x" + part.getCount() : "");
            } else if (mat != null) {
                text = Component.translatable("material.tacztycoon." + mat).getString();
            } else {
                continue;
            }
            String label = Component.translatable("tooltip.tacztycoon.slot." + slot).getString();
            line(g, label + ": " + text, px, py, w, 0xC8D0D8);
            py += 9;
        }
        for (Map.Entry<String, Integer> e : GunParts.levels(gun).entrySet()) {
            if (py > 80) {
                break;
            }
            String roman = e.getValue() >= 3 ? "III" : e.getValue() == 2 ? "II" : "I";
            line(g, Component.translatable("trait.tacztycoon." + e.getKey()).getString() + " " + roman, px, py, w, 0xF0C850);
            py += 9;
        }
        if (!result.isEmpty()) {
            g.drawString(font, Component.translatable("gui.tacztycoon.bench.preview").withStyle(ChatFormatting.ITALIC), 8, 76, 0x2E7D32, false);
        }
    }

    private void line(GuiGraphics g, String text, int x, int y, int w, int color) {
        g.drawString(font, font.plainSubstrByWidth(text, w), x, y, color, false);
    }

    private static int qualityColor(String q) {
        return switch (q) {
            case "scrap" -> 0xB08A68;
            case "standard" -> 0xD8D8D8;
            case "military" -> 0x8FC2FF;
            default -> 0xD9A0FF;
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
