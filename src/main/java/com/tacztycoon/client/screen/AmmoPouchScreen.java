package com.tacztycoon.client.screen;

import com.tacztycoon.item.AmmoPouchItem;
import com.tacztycoon.menu.AmmoPouchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Ammo Pouch: the vanilla dispenser frame (it is the same 3x3 grid), faded ammo boxes in the empty slots so it
 * is clear what goes in, the box count on the left and the rounds carried, by type, on the right.
 */
public class AmmoPouchScreen extends AbstractContainerScreen<AmmoPouchMenu> {
    private static final ResourceLocation BG = new ResourceLocation("minecraft", "textures/gui/container/dispenser.png");
    private static final int TEXT = GuiDraw.TEXT;
    private static final int MUTED = GuiDraw.TEXT_DIM;
    private ItemStack ghost = ItemStack.EMPTY;

    public AmmoPouchScreen(AmmoPouchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        Item box = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo_box"));
        ghost = box == null || box == Items.AIR ? ItemStack.EMPTY : new ItemStack(box);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (ghost.isEmpty()) {
            return;
        }
        for (int i = 0; i < AmmoPouchMenu.SLOTS; i++) {
            Slot s = menu.slots.get(i);
            if (s.hasItem()) {
                continue;
            }
            int x = leftPos + s.x;
            int y = topPos + s.y;
            g.renderFakeItem(ghost, x, y);
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            g.fill(x, y, x + 16, y + 16, 0xB816191D); // fade it into the slot
            g.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        AmmoPouchItem.Totals totals = new AmmoPouchItem.Totals();
        for (int i = 0; i < AmmoPouchMenu.SLOTS; i++) {
            totals.add(menu.slots.get(i).getItem());
        }
        // left: how full it is
        g.drawString(font, Component.translatable("container.tacztycoon.ammo_pouch.boxes"), 10, 24, MUTED, false);
        g.drawString(font, totals.boxes + " / " + AmmoPouchMenu.SLOTS, 10, 36, TEXT, false);
        // right: rounds by type
        List<Map.Entry<String, Long>> rows = new ArrayList<>(totals.rounds.entrySet());
        int shown = Math.min(rows.size(), rows.size() > 3 ? 2 : 3);
        for (int r = 0; r < shown; r++) {
            Map.Entry<String, Long> e = rows.get(r);
            int y = 17 + r * 18;
            ItemStack icon = e.getKey().isEmpty() ? ghost : AmmoPouchItem.rounds(e.getKey());
            if (!icon.isEmpty()) {
                g.renderItem(icon, 118, y);
            }
            String n = e.getValue() < 0 ? "\u221e" : compact(e.getValue());
            g.drawString(font, n, 136, y + 5, TEXT, false);
        }
        if (rows.size() > 3) {
            g.drawString(font, "+" + (rows.size() - 2), 136, 17 + 2 * 18 + 5, MUTED, false);
        }
        if (rows.isEmpty() && totals.boxes == 0) {
            g.drawString(font, Component.translatable("container.tacztycoon.ammo_pouch.empty"), 118, 40, MUTED, false);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        // the rounds panel: name each type on hover
        int rx = mouseX - leftPos - 118;
        int ry = mouseY - topPos - 17;
        if (menu.getCarried().isEmpty() && rx >= 0 && rx < 40 && ry >= 0 && ry < 54) {
            AmmoPouchItem.Totals totals = new AmmoPouchItem.Totals();
            for (int i = 0; i < AmmoPouchMenu.SLOTS; i++) {
                totals.add(menu.slots.get(i).getItem());
            }
            List<Map.Entry<String, Long>> rows = new ArrayList<>(totals.rounds.entrySet());
            int r = ry / 18;
            if (r < rows.size() && (rows.size() <= 3 || r < 2)) {
                Map.Entry<String, Long> e = rows.get(r);
                Component amount = e.getValue() < 0 ? Component.translatable("item.tacztycoon.ammo_pouch.unlimited")
                        : Component.literal(String.format("%,d", e.getValue()));
                g.renderTooltip(font, Component.translatable("item.tacztycoon.ammo_pouch.line", AmmoPouchItem.ammoName(e.getKey()), amount),
                        mouseX, mouseY);
            }
        }
    }

    private static String compact(long n) {
        if (n < 10_000) {
            return Long.toString(n);
        }
        if (n < 1_000_000) {
            return (n / 1000) + "k";
        }
        return (n / 1_000_000) + "M";
    }
}
