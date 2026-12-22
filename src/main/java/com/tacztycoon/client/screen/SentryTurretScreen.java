package com.tacztycoon.client.screen;

import com.tacztycoon.turret.SentryTurretBlockEntity;
import com.tacztycoon.turret.SentryTurretMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Locale;

/** Sentry Turret: gun slot, six ammunition slots, energy, status and kill count. */
public class SentryTurretScreen extends AbstractContainerScreen<SentryTurretMenu> {
    private static final int ENERGY_X = 158;
    private static final int ENERGY_Y = 17;
    private static final int ENERGY_W = 10;
    private static final int ENERGY_H = 54;
    private final RedstoneButton redstone = new RedstoneButton(176 - 20, 1, SentryTurretMenu.REDSTONE_BUTTON);

    public SentryTurretScreen(SentryTurretMenu menu, Inventory inventory, Component title) {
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
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            if (i == SentryTurretBlockEntity.GUN) {
                GuiDraw.inset(g, x + s.x - 5, y + s.y - 5, 26, 26, GuiDraw.SLOT_FACE);
                if (!s.hasItem()) {
                    g.fill(x + s.x + 2, y + s.y + 6, x + s.x + 14, y + s.y + 9, 0x50A0A8B0);
                    g.fill(x + s.x + 2, y + s.y + 9, x + s.x + 5, y + s.y + 13, 0x50A0A8B0);
                }
            } else {
                GuiDraw.slot(g, x + s.x - 1, y + s.y - 1);
            }
        }
        // magazine gauge under the gun
        int mag = Math.max(1, this.menu.magazine());
        int loaded = Math.min(this.menu.loaded(), mag + 1);
        GuiDraw.inset(g, x + SentryTurretMenu.GUN_X - 5, y + SentryTurretMenu.GUN_Y + 23, 26, 6, 0xFF202020);
        int w = Math.min(24, 24 * loaded / mag);
        if (w > 0) {
            g.fill(x + SentryTurretMenu.GUN_X - 4, y + SentryTurretMenu.GUN_Y + 24, x + SentryTurretMenu.GUN_X - 4 + w,
                    y + SentryTurretMenu.GUN_Y + 28, 0xFFD4AA3C);
        }
        GuiDraw.inset(g, x + ENERGY_X - 1, y + ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, 0xFF202020);
        int e = (int) ((long) ENERGY_H * this.menu.energy() / SentryTurretBlockEntity.CAPACITY);
        if (e > 0) {
            g.fillGradient(x + ENERGY_X, y + ENERGY_Y + ENERGY_H - e, x + ENERGY_X + ENERGY_W, y + ENERGY_Y + ENERGY_H, 0xFFE04040, 0xFF801818);
        }
        redstone.render(g, x, y, this.menu.redstone(), mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GuiDraw.fit(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 16 - 14, GuiDraw.TITLE, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GuiDraw.TEXT, false);
        int status = this.menu.status();
        String key = switch (status) {
            case SentryTurretBlockEntity.STATUS_ENGAGING -> "gui.tacztycoon.turret.engaging";
            case SentryTurretBlockEntity.STATUS_NO_GUN -> "gui.tacztycoon.turret.no_gun";
            case SentryTurretBlockEntity.STATUS_NO_AMMO -> "gui.tacztycoon.turret.no_ammo";
            case SentryTurretBlockEntity.STATUS_NO_POWER -> "gui.tacztycoon.turret.no_power";
            case SentryTurretBlockEntity.STATUS_REDSTONE -> "gui.tacztycoon.turret.redstone";
            case SentryTurretBlockEntity.STATUS_RELOADING -> "gui.tacztycoon.turret.reloading";
            default -> "gui.tacztycoon.turret.scanning";
        };
        int color = status == SentryTurretBlockEntity.STATUS_ENGAGING ? 0xFF6A50
                : status == SentryTurretBlockEntity.STATUS_SCANNING || status == SentryTurretBlockEntity.STATUS_RELOADING ? GuiDraw.GOOD : GuiDraw.BAD;
        GuiDraw.fit(g, this.font, Component.translatable(key).getString(), 8, 64, ENERGY_X - 12, color, false, 0.8F);
        int tx = 120;
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.turret.kills").getString(), tx, 27, 34, GuiDraw.TEXT, false, 0.7F);
        GuiDraw.fit(g, this.font, String.valueOf(this.menu.kills()), tx, 35, 34, 0xFFFFFF, false, 1.0F);
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.turret.range").getString(), tx, 47, 34, GuiDraw.TEXT, false, 0.7F);
        GuiDraw.fit(g, this.font, this.menu.range() + "m", tx, 55, 34, 0xFFFFFF, false, 1.0F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        if (redstone.tooltip(g, this.font, this.leftPos, this.topPos, this.menu.redstone(), mouseX, mouseY)) {
            return;
        }
        int ex = this.leftPos + ENERGY_X;
        int ey = this.topPos + ENERGY_Y;
        if (mouseX >= ex && mouseX < ex + ENERGY_W && mouseY >= ey && mouseY < ey + ENERGY_H) {
            g.renderTooltip(this.font, Component.literal(String.format(Locale.ROOT, "%,d / %,d FE",
                    this.menu.energy(), SentryTurretBlockEntity.CAPACITY)), mouseX, mouseY);
            return;
        }
        Slot gun = this.menu.slots.get(SentryTurretBlockEntity.GUN);
        if (isHovering(gun.x - 4, gun.y + 23, 26, 6, mouseX, mouseY)) {
            g.renderTooltip(this.font, Component.translatable("gui.tacztycoon.turret.loaded", this.menu.loaded(), this.menu.magazine()), mouseX, mouseY);
            return;
        }
        if (!gun.hasItem() && isHovering(gun.x, gun.y, 16, 16, mouseX, mouseY)) {
            g.renderComponentTooltip(this.font, List.of(Component.translatable("gui.tacztycoon.turret.gun_slot"),
                    Component.translatable("gui.tacztycoon.turret.gun_slot.desc").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return;
        }
        for (int i = SentryTurretBlockEntity.AMMO_START; i < SentryTurretBlockEntity.SLOTS; i++) {
            Slot s = this.menu.slots.get(i);
            if (!s.hasItem() && isHovering(s.x, s.y, 16, 16, mouseX, mouseY)) {
                g.renderTooltip(this.font, Component.translatable("gui.tacztycoon.turret.ammo_slot"), mouseX, mouseY);
                return;
            }
        }
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && redstone.click(mouseX, mouseY, this.leftPos, this.topPos, this.menu.containerId)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
