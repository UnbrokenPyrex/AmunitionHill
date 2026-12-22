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
    private static final int PANEL_X = 176;
    private static final int PANEL_W = 128;
    private final RedstoneButton redstone = new RedstoneButton(PANEL_X - 20, 3, GunsmithBenchMenu.REDSTONE_BUTTON);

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
        GuiDraw.panel(g, x + PANEL_X - 2, y, PANEL_W + 8, imageHeight);
        GuiDraw.slot(g, x + GunsmithBenchMenu.GUN_X - 1, y + GunsmithBenchMenu.GUN_Y - 1);
        GuiDraw.slot(g, x + GunsmithBenchMenu.PART_X - 1, y + GunsmithBenchMenu.PART_Y - 1);
        GuiDraw.slot(g, x + GunsmithBenchMenu.OUT_X - 5, y + GunsmithBenchMenu.OUT_Y - 5);
        GuiDraw.inset(g, x + GunsmithBenchMenu.OUT_X - 4, y + GunsmithBenchMenu.OUT_Y - 4, 24, 24, GuiDraw.SLOT_FACE);
        // "+" between gun and part, arrow to the result
        int py = y + GunsmithBenchMenu.GUN_Y + 7;
        int d = GunsmithBenchMenu.GUN_X - 26;
        g.fill(x + d + 47, py - 1, x + d + 55, py + 1, 0xFF7A838D);
        g.fill(x + d + 50, py - 4, x + d + 52, py + 4, 0xFF7A838D);
        g.fill(x + d + 84, py - 1, x + d + 104, py + 1, 0xFF7A838D);
        for (int i = 0; i < 5; i++) {
            g.fill(x + d + 104 + i, py - 4 + i, x + d + 105 + i, py + 4 - i, 0xFF7A838D);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                GuiDraw.slot(g, x + 7 + col * 18, y + GunsmithBenchMenu.INV_Y - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            GuiDraw.slot(g, x + 7 + col * 18, y + GunsmithBenchMenu.INV_Y + 57);
        }
        GuiDraw.inset(g, x + PANEL_X + 3, y + 5, PANEL_W - 2, imageHeight - 10, 0xFF22262A);
        redstone.render(g, x, y, menu.bench().redstone(), mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GuiDraw.fit(g, font, title, 8, 6, PANEL_X - 16 - 16, GuiDraw.TITLE, false);
        GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.gun"), GunsmithBenchMenu.GUN_X - 2, GunsmithBenchMenu.GUN_Y - 11, 30, GuiDraw.TEXT, false);
        GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.part"), GunsmithBenchMenu.PART_X - 4, GunsmithBenchMenu.PART_Y - 11, 30, GuiDraw.TEXT, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, GuiDraw.TEXT, false);

        ItemStack result = menu.getSlot(2).getItem();
        int leftW = PANEL_X - 16;
        if (!result.isEmpty()) {
            GuiDraw.wrap(g, font, Component.translatable("gui.tacztycoon.bench.preview").withStyle(ChatFormatting.ITALIC),
                    8, 59, leftW, GuiDraw.GOOD, 0.75F, 3);
        } else {
            GuiDraw.wrap(g, font, Component.translatable("gui.tacztycoon.bench.hint"), 8, 59, leftW, GuiDraw.TEXT_DIM, 0.75F, 3);
        }

        ItemStack gun = result.isEmpty() ? menu.getSlot(0).getItem() : result;
        int px = PANEL_X + 6;
        int py = 9;
        int w = PANEL_W - 8;
        int bottom = imageHeight - 12;
        if (gun.isEmpty()) {
            GuiDraw.wrap(g, font, Component.translatable("gui.tacztycoon.bench.empty"), px, py, w, 0x9AA4AE, 1.0F, 4);
            return;
        }
        GuiDraw.fit(g, font, gun.getHoverName().getString(), px, py, w, 0xFFFFFF, false);
        py += 12;
        String q = GunParts.qualityName(gun);
        if (q != null) {
            String mult = String.format(Locale.ROOT, "x%.2f", GunParts.damageMultiplier(gun));
            GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.quality", Component.translatable("quality.tacztycoon." + q), mult)
                    .getString(), px, py, w, qualityColor(q), false);
            py += 10;
        }
        long value = ClientData.prices().unitCents(gun);
        if (value > 0) {
            GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.value", Money.format(value)).getString(), px, py, w, 0x7CE08A, false);
            py += 10;
        }
        py += 3;
        GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.parts").getString(), px, py, w, 0x8A949E, false, 0.75F);
        py += 8;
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
            // slot name small and grey, part name next to it, scaled down rather than cut off
            String label = Component.translatable("tooltip.tacztycoon.slot." + slot).getString();
            int lw = GuiDraw.fit(g, font, label + ":", px, py, 44, 0x8A949E, false, 0.75F);
            GuiDraw.fit(g, font, text, px + lw + 3, py, w - lw - 3, 0xC8D0D8, false, 0.85F);
            py += 9;
        }
        Map<String, Integer> traits = GunParts.levels(gun);
        if (!traits.isEmpty() && py < bottom - 10) {
            py += 3;
            GuiDraw.fit(g, font, Component.translatable("gui.tacztycoon.bench.traits").getString(), px, py, w, 0x8A949E, false, 0.75F);
            py += 8;
        }
        for (Map.Entry<String, Integer> e : traits.entrySet()) {
            if (py > bottom) {
                break;
            }
            String roman = GunParts.roman(e.getValue());
            GuiDraw.fit(g, font, Component.translatable("trait.tacztycoon." + e.getKey()).getString() + " " + roman, px, py, w,
                    GunParts.traitColor(e.getKey()), false, 0.85F);
            py += 9;
        }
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
        if (redstone.tooltip(g, font, leftPos, topPos, menu.bench().redstone(), mouseX, mouseY)) {
            return;
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && redstone.click(mouseX, mouseY, leftPos, topPos, menu.containerId)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
