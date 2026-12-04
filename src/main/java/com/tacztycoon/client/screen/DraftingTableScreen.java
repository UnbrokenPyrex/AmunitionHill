package com.tacztycoon.client.screen;

import com.tacztycoon.drafting.DraftingTableMenu;
import com.tacztycoon.item.BlueprintItem;
import com.tacztycoon.network.DraftPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Drafting Table: category tabs, a searchable list of every blueprint with its cost, click to draw one. */
public class DraftingTableScreen extends AbstractContainerScreen<DraftingTableMenu> {
    private static final int ROW_H = 19;
    private static final int VISIBLE_ROWS = 5;
    private static final int LIST_X = 8;
    private static final int TAB_Y = 17;
    private static final int TAB_H = 18;
    private static final int LIST_Y = TAB_Y + TAB_H + 2;
    private static final int SCROLL_W = 6;
    private static final int COST_STEP = 18;

    private final List<DraftingRecipe> all = new ArrayList<>();
    private final List<String> categories = new ArrayList<>();
    private final List<DraftingRecipe> visible = new ArrayList<>();
    private final Map<DraftingRecipe, Boolean> affordable = new HashMap<>();
    private final Map<DraftingRecipe, ItemStack> icons = new HashMap<>();
    private String selected;
    private int scroll;
    private boolean dragging;
    private EditBox search;
    private String lastQuery = "";

    public DraftingTableScreen(DraftingTableMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 248;
        this.imageHeight = DraftingTableMenu.INV_Y + 82;
        this.inventoryLabelX = DraftingTableMenu.INV_X;
        this.inventoryLabelY = DraftingTableMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        this.all.clear();
        this.categories.clear();
        if (this.minecraft != null && this.minecraft.level != null) {
            this.all.addAll(DraftingTableMenu.recipes(this.minecraft.level));
        }
        for (DraftingRecipe r : this.all) {
            if (!this.categories.contains(r.category())) {
                this.categories.add(r.category());
            }
        }
        if (this.selected == null || !this.categories.contains(this.selected)) {
            this.selected = this.categories.isEmpty() ? "" : this.categories.get(0);
        }
        this.search = new EditBox(this.font, this.leftPos + this.imageWidth - 8 - 92, this.topPos + 4, 92, 12,
                Component.translatable("gui.tacztycoon.drafting.search"));
        this.search.setMaxLength(40);
        this.search.setBordered(true);
        this.search.setHint(Component.translatable("gui.tacztycoon.drafting.search").withStyle(ChatFormatting.DARK_GRAY));
        this.search.setValue(this.lastQuery);
        this.addRenderableWidget(this.search);
        refilter();
    }

    private void refilter() {
        this.visible.clear();
        String q = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
        for (DraftingRecipe r : this.all) {
            boolean inTab = q.isEmpty() ? r.category().equals(this.selected) : true;
            if (inTab && (q.isEmpty() || name(r).toLowerCase(Locale.ROOT).contains(q))) {
                this.visible.add(r);
            }
        }
        this.scroll = Mth.clamp(this.scroll, 0, maxScroll());
        updateAffordable();
    }

    private void updateAffordable() {
        this.affordable.clear();
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        Inventory inv = this.minecraft.player.getInventory();
        for (DraftingRecipe r : this.visible) {
            this.affordable.put(r, r.canAfford(inv));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!this.search.getValue().equals(this.lastQuery)) {
            this.lastQuery = this.search.getValue();
            this.scroll = 0;
            refilter();
        } else if (this.minecraft != null && this.minecraft.player != null && this.minecraft.player.tickCount % 5 == 0) {
            updateAffordable();
        }
    }

    // ------------------------------------------------------------------ geometry

    private int listWidth() {
        return this.imageWidth - LIST_X * 2 - SCROLL_W - 2;
    }

    private int maxScroll() {
        return Math.max(0, this.visible.size() - VISIBLE_ROWS);
    }

    private int tabWidth() {
        return this.categories.isEmpty() ? 0 : (this.imageWidth - 16) / this.categories.size();
    }

    private int tabAt(double mx, double my) {
        int tw = tabWidth();
        for (int i = 0; i < this.categories.size(); i++) {
            int tx = this.leftPos + 8 + i * tw;
            int ty = this.topPos + TAB_Y;
            if (mx >= tx && mx < tx + tw - 2 && my >= ty && my < ty + TAB_H) {
                return i;
            }
        }
        return -1;
    }

    private int rowAt(double mx, double my) {
        int x0 = this.leftPos + LIST_X;
        int y0 = this.topPos + LIST_Y;
        if (mx < x0 || mx >= x0 + listWidth() || my < y0 || my >= y0 + VISIBLE_ROWS * ROW_H) {
            return -1;
        }
        int row = (int) ((my - y0) / ROW_H) + this.scroll;
        return row < this.visible.size() ? row : -1;
    }

    // ------------------------------------------------------------------ content helpers

    private static String name(DraftingRecipe r) {
        ResourceLocation gun = BlueprintItem.gun(r.result());
        if (gun == null) {
            return r.result().getHoverName().getString();
        }
        String key = gun.getNamespace() + ".gun." + gun.getPath() + ".name";
        return I18n.exists(key) ? ChatFormatting.stripFormatting(I18n.get(key)) : gun.getPath();
    }

    /** The gun itself (TaCZ draws its picture), or the blueprint if TaCZ is missing. */
    private ItemStack icon(DraftingRecipe r) {
        return this.icons.computeIfAbsent(r, k -> {
            ResourceLocation gun = BlueprintItem.gun(k.result());
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "modern_kinetic_gun"));
            if (gun == null || item == null || item == Items.AIR) {
                return k.result();
            }
            ItemStack stack = new ItemStack(item);
            CompoundTag tag = stack.getOrCreateTag();
            tag.putString("GunId", gun.toString());
            return stack;
        });
    }

    /** One of the ingredient's items, cycling once a second (tags like blue dye show each option). */
    private ItemStack shown(MachineRecipe.Input in) {
        ItemStack[] items = in.ingredient().getItems();
        if (items.length == 0) {
            return ItemStack.EMPTY;
        }
        long t = this.minecraft != null && this.minecraft.level != null ? this.minecraft.level.getGameTime() / 20 : 0;
        return items[(int) (t % items.length)].copyWithCount(in.count());
    }

    private final Map<String, ItemStack> tabIcons = new HashMap<>();

    /** Tier tabs show that tier's receiver; the others show their first gun. */
    private ItemStack tabIcon(String category) {
        return this.tabIcons.computeIfAbsent(category, c -> {
            String id = switch (c) {
                case "scrap", "standard", "military", "elite" -> c + "_receiver";
                case "elemental" -> "blaze_gun_barrel";
                case "legendary" -> "legendary_core";
                default -> null;
            };
            if (id != null) {
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacztycoon", id));
                if (item != null && item != Items.AIR) {
                    return new ItemStack(item);
                }
            }
            for (DraftingRecipe r : this.all) {
                if (r.category().equals(c)) {
                    return icon(r);
                }
            }
            return new ItemStack(Items.PAPER);
        });
    }

    private static Component categoryName(String id) {
        String key = "gui.tacztycoon.drafting.category." + id;
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(id);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        GuiDraw.panel(g, x, y, this.imageWidth, this.imageHeight);

        boolean searching = !this.search.getValue().isBlank();
        int tw = tabWidth();
        int hoveredTab = tabAt(mouseX, mouseY);
        for (int i = 0; i < this.categories.size(); i++) {
            int tx = x + 8 + i * tw;
            int ty = y + TAB_Y;
            boolean active = !searching && this.categories.get(i).equals(this.selected);
            int color = active ? 0xFF3E5F8A : (i == hoveredTab ? 0xFF6E6E6E : 0xFF5A5A5A);
            g.fill(tx, ty, tx + tw - 2, ty + TAB_H, 0xFF202020);
            g.fill(tx + 1, ty + 1, tx + tw - 3, ty + TAB_H - 1, color);
            if (active) {
                g.fill(tx + 1, ty + TAB_H - 3, tx + tw - 3, ty + TAB_H - 1, 0xFF8FC2FF);
            }
            g.renderItem(tabIcon(this.categories.get(i)), tx + (tw - 2 - 16) / 2, ty + 1);
        }

        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        GuiDraw.inset(g, lx - 1, ly - 1, listWidth() + 2, VISIBLE_ROWS * ROW_H + 2, 0xFF1B2230);
        int hovered = rowAt(mouseX, mouseY);
        Inventory inv = this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.getInventory() : null;
        for (int r = 0; r < VISIBLE_ROWS; r++) {
            int idx = this.scroll + r;
            if (idx >= this.visible.size()) {
                break;
            }
            DraftingRecipe recipe = this.visible.get(idx);
            boolean ok = this.affordable.getOrDefault(recipe, false);
            int ry = ly + r * ROW_H;
            int bg = idx == hovered ? (ok ? 0xFF2D4A6B : 0xFF3A2C34) : (r % 2 == 0 ? 0xFF222A38 : 0xFF263040);
            g.fill(lx, ry, lx + listWidth(), ry + ROW_H, bg);
            // faint blueprint grid
            for (int gx = lx + 4; gx < lx + listWidth(); gx += 8) {
                g.fill(gx, ry, gx + 1, ry + ROW_H, 0x10FFFFFF);
            }
            g.renderItem(icon(recipe), lx + 2, ry + 2);

            List<MachineRecipe.Input> inputs = recipe.inputs();
            int costW = inputs.size() * COST_STEP;
            int cx = lx + listWidth() - 2 - costW;
            for (MachineRecipe.Input in : inputs) {
                ItemStack shown = shown(in);
                boolean have = inv != null && DraftingRecipe.count(inv, in.ingredient()) >= in.count();
                if (!have) {
                    g.fill(cx, ry + 1, cx + 18, ry + 19, 0x60B02020);
                }
                g.renderItem(shown, cx + 1, ry + 2);
                g.renderItemDecorations(this.font, shown, cx + 1, ry + 2);
                cx += COST_STEP;
            }
            int nameX = lx + 22;
            int nameW = listWidth() - 22 - costW - 8;
            GuiDraw.fit(g, this.font, name(recipe), nameX, ry + 6, nameW, ok ? 0xFFFFFF : 0x9AA6B8, false);
        }
        if (this.visible.isEmpty()) {
            GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.drafting.none"), lx + 6, ly + 6, listWidth() - 12, 0x8090A8, false);
        }

        // scrollbar
        int sx = lx + listWidth() + 2;
        int trackH = VISIBLE_ROWS * ROW_H;
        g.fill(sx, ly, sx + SCROLL_W, ly + trackH, 0xFF1E1E1E);
        int max = maxScroll();
        int thumbH = max == 0 ? trackH : Math.max(12, trackH * VISIBLE_ROWS / Math.max(1, this.visible.size()));
        int thumbY = max == 0 ? ly : ly + (trackH - thumbH) * this.scroll / max;
        g.fill(sx, thumbY, sx + SCROLL_W, thumbY + thumbH, this.dragging ? 0xFFDDDDDD : 0xFFA0A0A0);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                GuiDraw.slot(g, x + DraftingTableMenu.INV_X - 1 + col * 18, y + DraftingTableMenu.INV_Y - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            GuiDraw.slot(g, x + DraftingTableMenu.INV_X - 1 + col * 18, y + DraftingTableMenu.INV_Y + 57);
        }
        // the automatic job: input buffer on the left, output on the right, the job and redstone mode under them
        for (int i = DraftingTableMenu.PLAYER_SLOTS; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            GuiDraw.slot(g, x + s.x - 1, y + s.y - 1);
        }
        GuiDraw.inset(g, x + JOB_X, y + JOB_Y, 18, 18, this.menu.job() != null ? 0xFF4C7A52 : GuiDraw.SLOT_FACE);
        DraftingRecipe job = jobRecipe();
        if (job != null) {
            g.renderItem(icon(job), x + JOB_X + 1, y + JOB_Y + 1);
        }
        redstone.render(g, x, y, this.menu.redstone(), mouseX, mouseY);
    }

    private static final int JOB_X = DraftingTableMenu.AUTO_OUT_X - 1;
    private static final int JOB_Y = DraftingTableMenu.INV_Y + 40;
    private final RedstoneButton redstone = new RedstoneButton(DraftingTableMenu.AUTO_OUT_X + 19, DraftingTableMenu.INV_Y + 42,
            DraftingTableMenu.REDSTONE_BUTTON);

    @javax.annotation.Nullable
    private DraftingRecipe jobRecipe() {
        if (this.menu.job() == null || this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        return this.minecraft.level.getRecipeManager().byKey(this.menu.job())
                .filter(r -> r instanceof DraftingRecipe).map(r -> (DraftingRecipe) r).orElse(null);
    }

    private boolean overJob(double mx, double my) {
        return mx >= this.leftPos + JOB_X && mx < this.leftPos + JOB_X + 18 && my >= this.topPos + JOB_Y && my < this.topPos + JOB_Y + 18;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        boolean searching = !this.search.getValue().isBlank();
        Component head = searching ? Component.translatable("gui.tacztycoon.drafting.results", this.visible.size())
                : Component.translatable("gui.tacztycoon.drafting.title", this.title, categoryName(this.selected));
        GuiDraw.fit(g, this.font, head, 8, 6, this.imageWidth - 16 - 92 - 6, 0x404040, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.drafting.auto_in").getString(), DraftingTableMenu.AUTO_IN_X - 1,
                DraftingTableMenu.INV_Y - 10, 36, 0x404040, false, 0.75F);
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.drafting.auto_out").getString(), DraftingTableMenu.AUTO_OUT_X - 1,
                DraftingTableMenu.INV_Y - 10, 36, 0x404040, false, 0.75F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0) {
            g.renderTooltip(this.font, categoryName(this.categories.get(tab)), mouseX, mouseY);
            return;
        }
        if (redstone.tooltip(g, this.font, this.leftPos, this.topPos, this.menu.redstone(), mouseX, mouseY)) {
            return;
        }
        if (overJob(mouseX, mouseY)) {
            DraftingRecipe job = jobRecipe();
            List<Component> lines = new ArrayList<>();
            if (job != null) {
                lines.add(Component.translatable("gui.tacztycoon.drafting.job", name(job)).withStyle(ChatFormatting.GREEN));
                lines.add(Component.translatable("gui.tacztycoon.drafting.job_help").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.tacztycoon.drafting.job_clear").withStyle(ChatFormatting.DARK_GRAY));
            } else {
                lines.add(Component.translatable("gui.tacztycoon.drafting.no_job").withStyle(ChatFormatting.YELLOW));
                lines.add(Component.translatable("gui.tacztycoon.drafting.job_how").withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        int row = rowAt(mouseX, mouseY);
        if (row >= 0) {
            DraftingRecipe r = this.visible.get(row);
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, r.result()));
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.tacztycoon.drafting.needs").withStyle(ChatFormatting.GRAY));
            Inventory inv = this.minecraft.player.getInventory();
            for (MachineRecipe.Input in : r.inputs()) {
                int have = DraftingRecipe.count(inv, in.ingredient());
                ItemStack shown = shown(in);
                lines.add(Component.literal(" " + in.count() + "x ").append(shown.getHoverName())
                        .append(Component.literal("  (" + Math.min(have, 999) + ")"))
                        .withStyle(have >= in.count() ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            lines.add(Component.translatable(this.affordable.getOrDefault(r, false)
                    ? "gui.tacztycoon.drafting.click" : "gui.tacztycoon.drafting.missing")
                    .withStyle(this.affordable.getOrDefault(r, false) ? ChatFormatting.AQUA : ChatFormatting.DARK_RED));
            lines.add(Component.translatable(r.getId().equals(this.menu.job())
                    ? "gui.tacztycoon.drafting.is_job" : "gui.tacztycoon.drafting.right_click").withStyle(ChatFormatting.DARK_GREEN));
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY, r.result());
            return;
        }
        this.renderTooltip(g, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && redstone.click(mouseX, mouseY, this.leftPos, this.topPos, this.menu.containerId)) {
            return true;
        }
        if (overJob(mouseX, mouseY) && this.menu.job() != null) {
            TycoonNetwork.sendToServer(new DraftPacket(this.menu.containerId, this.menu.job(), DraftPacket.CLEAR_JOB));
            this.menu.setJobClient(null);
            playClick();
            return true;
        }
        if (button == 1) {
            int row = rowAt(mouseX, mouseY);
            if (row >= 0) {
                DraftingRecipe r = this.visible.get(row);
                TycoonNetwork.sendToServer(new DraftPacket(this.menu.containerId, r.getId(), DraftPacket.SET_JOB));
                this.menu.setJobClient(r.getId());
                playClick();
                return true;
            }
        }
        if (button == 0) {
            int tab = tabAt(mouseX, mouseY);
            if (tab >= 0) {
                this.selected = this.categories.get(tab);
                this.search.setValue("");
                this.lastQuery = "";
                this.scroll = 0;
                refilter();
                playClick();
                return true;
            }
            int sx = this.leftPos + LIST_X + listWidth() + 2;
            int ly = this.topPos + LIST_Y;
            if (mouseX >= sx && mouseX < sx + SCROLL_W && mouseY >= ly && mouseY < ly + VISIBLE_ROWS * ROW_H) {
                this.dragging = true;
                scrollTo(mouseY);
                return true;
            }
            int row = rowAt(mouseX, mouseY);
            if (row >= 0) {
                DraftingRecipe r = this.visible.get(row);
                if (this.affordable.getOrDefault(r, false)) {
                    TycoonNetwork.sendToServer(new DraftPacket(this.menu.containerId, r.getId(), 1));
                    playClick();
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (this.search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                this.search.setFocused(false);
                return true;
            }
            this.search.keyPressed(key, scan, mods);
            return true; // typing "e" must not close the screen
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll() > 0) {
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(delta), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private void scrollTo(double mouseY) {
        float t = (float) ((mouseY - this.topPos - LIST_Y) / (VISIBLE_ROWS * ROW_H));
        this.scroll = Mth.clamp(Math.round(t * maxScroll()), 0, maxScroll());
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
