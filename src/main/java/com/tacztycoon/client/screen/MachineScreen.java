package com.tacztycoon.client.screen;

import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.machine.MachineMenu;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.network.SelectRecipePacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int ENERGY_X = 158;
    private static final int ENERGY_Y = 17;
    private static final int ENERGY_W = 10;
    private static final int ENERGY_H = 54;
    public static final int ARROW_X = 92;
    public static final int ARROW_Y = 34;

    private List<MachineRecipe> candidates = new ArrayList<>();
    private final RedstoneButton redstone = new RedstoneButton(176 - 20, 1, MachineMenu.REDSTONE_BUTTON);

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.level != null) {
            this.candidates = MachineBlockEntity.candidates(this.minecraft.level.getRecipeManager(), this.menu.type(), this.menu.inputStacks());
        }
    }

    /** More columns when many recipes share the same inputs (for example attachments). */
    private int pickCols() {
        int n = this.candidates.size();
        return n > 24 ? 8 : n > 12 ? 6 : n > 6 ? 4 : 3;
    }

    private boolean showPicker() {
        return this.candidates.size() > 1;
    }

    /** The recipe picker beside the GUI, so JEI keeps its item list clear of it. */
    public List<net.minecraft.client.renderer.Rect2i> extraAreas() {
        if (!showPicker()) {
            return List.of();
        }
        int rows = (this.candidates.size() + pickCols() - 1) / pickCols();
        return List.of(new net.minecraft.client.renderer.Rect2i(pickerX(), pickerY(), pickCols() * 18 + 8, 20 + rows * 18));
    }

    private int pickerX() {
        return this.leftPos + this.imageWidth + 3;
    }

    private int pickerY() {
        return this.topPos;
    }

    private int pickerIndexAt(double mx, double my) {
        if (!showPicker()) {
            return -1;
        }
        int x0 = pickerX() + 4;
        int y0 = pickerY() + 16;
        if (mx < x0 || my < y0) {
            return -1;
        }
        int col = (int) ((mx - x0) / 18);
        int row = (int) ((my - y0) / 18);
        if (col >= pickCols()) {
            return -1;
        }
        int idx = row * pickCols() + col;
        return idx < this.candidates.size() ? idx : -1;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        GuiDraw.panel(g, x, y, this.imageWidth, this.imageHeight);
        int machineSlots = this.menu.type().inputs() + 1 + MachineBlockEntity.UPGRADE_SLOTS;
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            if (i == this.menu.type().inputs()) {
                GuiDraw.inset(g, x + s.x - 5, y + s.y - 5, 26, 26, GuiDraw.SLOT_FACE);
            } else {
                GuiDraw.slot(g, x + s.x - 1, y + s.y - 1);
            }
            if (i >= this.menu.type().inputs() + 1 && i < machineSlots && !s.hasItem()) {
                g.fill(x + s.x + 3, y + s.y + 3, x + s.x + 13, y + s.y + 13, 0x40306030);
            }
        }
        // progress arrow
        int ax = x + ARROW_X;
        int ay = y + ARROW_Y;
        g.fill(ax, ay + 3, ax + 20, ay + 7, 0xFF3A4148);
        g.fill(ax + 20, ay, ax + 22, ay + 10, 0xFF3A4148);
        g.fill(ax + 22, ay + 2, ax + 24, ay + 8, 0xFF3A4148);
        int fill = (int) (24 * this.menu.progress());
        if (fill > 0) {
            g.fill(ax, ay + 3, ax + Math.min(20, fill), ay + 7, 0xFF3FAE4A);
            if (fill > 20) {
                g.fill(ax + 20, ay, ax + Math.min(22, fill), ay + 10, 0xFF3FAE4A);
            }
            if (fill > 22) {
                g.fill(ax + 22, ay + 2, ax + fill, ay + 8, 0xFF3FAE4A);
            }
        }
        // energy bar
        GuiDraw.inset(g, x + ENERGY_X - 1, y + ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, 0xFF202020);
        int e = (int) ((long) ENERGY_H * this.menu.energy() / this.menu.capacity());
        if (e > 0) {
            g.fillGradient(x + ENERGY_X, y + ENERGY_Y + ENERGY_H - e, x + ENERGY_X + ENERGY_W, y + ENERGY_Y + ENERGY_H, 0xFFE04040, 0xFF801818);
        }
        redstone.render(g, x, y, this.menu.redstone(), mouseX, mouseY);
        // recipe picker
        if (showPicker()) {
            int rows = (this.candidates.size() + pickCols() - 1) / pickCols();
            int pw = pickCols() * 18 + 8;
            int ph = 20 + rows * 18;
            GuiDraw.panel(g, pickerX(), pickerY(), pw, ph);
            int hovered = pickerIndexAt(mouseX, mouseY);
            for (int i = 0; i < this.candidates.size(); i++) {
                int cx = pickerX() + 4 + (i % pickCols()) * 18;
                int cy = pickerY() + 16 + (i / pickCols()) * 18;
                boolean sel = this.candidates.get(i).getId().equals(this.menu.selected());
                GuiDraw.inset(g, cx, cy, 18, 18, sel ? GuiDraw.SELECTED : (i == hovered ? GuiDraw.HOVER : GuiDraw.SLOT_FACE));
                ItemStack out = this.candidates.get(i).result();
                g.renderItem(out, cx + 1, cy + 1);
                g.renderItemDecorations(this.font, out, cx + 1, cy + 1);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GuiDraw.fit(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 16 - 14, GuiDraw.TITLE, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GuiDraw.TEXT, false);
        String key = switch (this.menu.status()) {
            case MachineBlockEntity.STATUS_WORKING -> "gui.tacztycoon.machine.working";
            case MachineBlockEntity.STATUS_SELECT -> "gui.tacztycoon.machine.select";
            case MachineBlockEntity.STATUS_NO_POWER -> "gui.tacztycoon.machine.no_power";
            case MachineBlockEntity.STATUS_BLOCKED -> "gui.tacztycoon.machine.blocked";
            case MachineBlockEntity.STATUS_REDSTONE -> "gui.tacztycoon.machine.redstone";
            default -> "gui.tacztycoon.machine.idle";
        };
        int color = this.menu.status() == MachineBlockEntity.STATUS_WORKING ? GuiDraw.GOOD
                : this.menu.status() == MachineBlockEntity.STATUS_IDLE ? GuiDraw.TEXT_DIM : GuiDraw.BAD;
        Component status = Component.translatable(key);
        if (this.menu.status() == MachineBlockEntity.STATUS_WORKING) {
            status = this.menu.batch() > 1
                    ? Component.translatable("gui.tacztycoon.machine.working_batch", this.menu.batch(), GuiDraw.fe(this.menu.energyPerTick()))
                    : Component.translatable("gui.tacztycoon.machine.working_fe", this.menu.energyPerTick());
        }
        // between the upgrade slots and the energy bar
        if (this.menu.type().inputs() > 6) {
            // three rows of inputs fill the left: the status goes under the output slot
            GuiDraw.fit(g, this.font, status.getString(), 92, 56, ENERGY_X - 4 - 92, color, false, 0.8F);
        } else {
            GuiDraw.fit(g, this.font, status.getString(), 28, 61, ENERGY_X - 4 - 28, color, false, 0.8F);
        }
        if (showPicker()) {
            GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.machine.pick"), this.imageWidth + 7, 5,
                    pickCols() * 18, GuiDraw.TEXT, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int idx = pickerIndexAt(mouseX, mouseY);
        if (idx >= 0) {
            ItemStack out = this.candidates.get(idx).result();
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, out));
            lines.add(Component.translatable("gui.tacztycoon.machine.click_select").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY, out);
            return;
        }
        if (redstone.tooltip(g, this.font, this.leftPos, this.topPos, this.menu.redstone(), mouseX, mouseY)) {
            return;
        }
        int ex = this.leftPos + ENERGY_X;
        int ey = this.topPos + ENERGY_Y;
        if (mouseX >= ex && mouseX < ex + ENERGY_W && mouseY >= ey && mouseY < ey + ENERGY_H) {
            g.renderTooltip(this.font, Component.literal(String.format(Locale.ROOT, "%,d / %,d FE",
                    this.menu.energy(), this.menu.capacity())), mouseX, mouseY);
            return;
        }
        for (int i = this.menu.type().inputs() + 1; i < this.menu.type().inputs() + 1 + MachineBlockEntity.UPGRADE_SLOTS; i++) {
            Slot s = this.menu.slots.get(i);
            if (!s.hasItem() && isHovering(s.x, s.y, 16, 16, mouseX, mouseY)) {
                g.renderTooltip(this.font, Component.translatable("gui.tacztycoon.machine.upgrade_slot"), mouseX, mouseY);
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
        int idx = pickerIndexAt(mouseX, mouseY);
        if (idx >= 0) {
            MachineRecipe r = this.candidates.get(idx);
            TycoonNetwork.sendToServer(new SelectRecipePacket(this.menu.containerId, r.getId()));
            this.menu.setSelectedClient(r.getId());
            if (this.minecraft != null) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        if (showPicker() && mouseX >= pickerX() && mouseX < pickerX() + pickCols() * 18 + 8
                && mouseY >= pickerY() && mouseY < pickerY() + 20 + ((this.candidates.size() + pickCols() - 1) / pickCols()) * 18) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }
}
