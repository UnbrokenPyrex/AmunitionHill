package com.tacztycoon.client.screen;

import com.tacztycoon.client.ClientData;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import com.tacztycoon.economy.ShopOffer;
import com.tacztycoon.menu.ShopMenu;
import com.tacztycoon.network.BuyPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Shopkeeper: category tabs, a scrolling list of offers, click to buy. */
public class ShopScreen extends AbstractContainerScreen<ShopMenu> {
    private static final int ROW_H = 20;
    private static final int MAX_ROWS = 8;
    /** Rows shown: up to eight, fewer when the window is too short for the whole panel. */
    private int visibleRows = MAX_ROWS;
    private static final int LIST_X = 8;
    private static final int TAB_Y = 29;
    private static final int TABS_PER_ROW = 7;
    private static final int TAB_H = 13;
    private static final int SCROLL_W = 6;

    private final List<String> categories = new ArrayList<>();
    private final List<Integer> visible = new ArrayList<>();
    private String selected = "all";
    private int scroll;
    private boolean dragging;
    private int listY = 46;

    public ShopScreen(ShopMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 300;
        this.categories.add("all");
        for (ShopOffer offer : menu.offers()) {
            if (!this.categories.contains(offer.category())) {
                this.categories.add(offer.category());
            }
        }
        this.listY = TAB_Y + tabRows() * (TAB_H + 2) + 2;
        this.imageHeight = this.listY + visibleRows * ROW_H + 10;
        refilter();
    }

    @Override
    protected void init() {
        // keep the whole panel on screen: drop rows rather than push the header off the top
        int room = (this.height - 4 - this.listY - 10) / ROW_H;
        this.visibleRows = Math.max(4, Math.min(MAX_ROWS, room));
        this.imageHeight = this.listY + visibleRows * ROW_H + 10;
        this.scroll = Mth.clamp(this.scroll, 0, maxScroll());
        super.init();
    }

    private void refilter() {
        this.visible.clear();
        List<ShopOffer> offers = this.menu.offers();
        for (int i = 0; i < offers.size(); i++) {
            if ("all".equals(this.selected) || offers.get(i).category().equals(this.selected)) {
                this.visible.add(i);
            }
        }
        this.scroll = Mth.clamp(this.scroll, 0, maxScroll());
    }

    private int listWidth() {
        return this.imageWidth - LIST_X * 2 - SCROLL_W - 2;
    }

    private int maxScroll() {
        return Math.max(0, this.visible.size() - visibleRows);
    }

    private int tabRows() {
        return Math.max(1, (this.categories.size() + TABS_PER_ROW - 1) / TABS_PER_ROW);
    }

    private int tabsPerRow() {
        return Math.min(TABS_PER_ROW, this.categories.size());
    }

    private int tabWidth() {
        return (this.imageWidth - 16) / tabsPerRow();
    }

    private int tabX(int i) {
        return 8 + (i % tabsPerRow()) * tabWidth();
    }

    private int tabY(int i) {
        return TAB_Y + (i / tabsPerRow()) * (TAB_H + 2);
    }

    private static Component categoryName(String id) {
        String key = "shop.tacztycoon.category." + id;
        if (I18n.exists(key)) {
            return Component.translatable(key);
        }
        return Component.literal(id.isEmpty() ? "?" : Character.toUpperCase(id.charAt(0)) + id.substring(1));
    }

    private int rowAt(double mouseX, double mouseY) {
        int x0 = this.leftPos + LIST_X;
        int y0 = this.topPos + this.listY;
        if (mouseX < x0 || mouseX >= x0 + listWidth() || mouseY < y0 || mouseY >= y0 + visibleRows * ROW_H) {
            return -1;
        }
        int row = (int) ((mouseY - y0) / ROW_H) + this.scroll;
        return row < this.visible.size() ? row : -1;
    }

    private int tabAt(double mouseX, double mouseY) {
        for (int i = 0; i < this.categories.size(); i++) {
            int tx = this.leftPos + tabX(i);
            int ty = this.topPos + tabY(i);
            if (mouseX >= tx && mouseX < tx + tabWidth() - 2 && mouseY >= ty && mouseY < ty + TAB_H) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        GuiDraw.panel(g, x, y, this.imageWidth, this.imageHeight);

        // tabs
        int tw = tabWidth();
        int hoveredTab = tabAt(mouseX, mouseY);
        for (int i = 0; i < this.categories.size(); i++) {
            int tx = x + tabX(i);
            int ty = y + tabY(i);
            boolean active = this.categories.get(i).equals(this.selected);
            GuiDraw.tab(g, tx, ty, tw - 2, TAB_H, active, i == hoveredTab);
            String label = categoryName(this.categories.get(i)).getString();
            int lw = Math.min(tw - 6, this.font.width(label));
            GuiDraw.fit(g, this.font, label, tx + (tw - 2 - lw) / 2, ty + 3, tw - 6, active ? 0xFFF2E3BE : 0xCCD2D8, false);
        }

        // list background
        int lx = x + LIST_X;
        int ly = y + this.listY;
        GuiDraw.inset(g, lx - 1, ly - 1, listWidth() + 2, visibleRows * ROW_H + 2, 0xFF14171A);

        int hovered = rowAt(mouseX, mouseY);
        int rank = ClientData.rank();
        long balance = ClientData.balance();
        List<ShopOffer> offers = this.menu.offers();
        for (int r = 0; r < visibleRows; r++) {
            int idx = this.scroll + r;
            if (idx >= this.visible.size()) {
                break;
            }
            ShopOffer offer = offers.get(this.visible.get(idx));
            boolean locked = rank < offer.minRank();
            int ry = ly + r * ROW_H;
            int bg = idx == hovered ? (locked ? 0xFF3A2C2C : 0xFF2C4230) : (r % 2 == 0 ? 0xFF1E2226 : 0xFF23282D);
            g.fill(lx, ry, lx + listWidth(), ry + ROW_H, bg);
            g.fill(lx, ry + ROW_H - 1, lx + listWidth(), ry + ROW_H, 0x18FFFFFF);
            if (idx == hovered) {
                g.fill(lx, ry, lx + 2, ry + ROW_H, locked ? 0xFFB05050 : GuiDraw.BRASS);
            }
            // a dark well for the item
            g.fill(lx + 1, ry + 1, lx + 19, ry + 19, 0x40000000);

            ItemStack stack = offer.stack();
            g.renderItem(stack, lx + 2, ry + 2);
            g.renderItemDecorations(this.font, stack, lx + 2, ry + 2);

            String price = Money.format(offer.priceCents());
            int priceW = this.font.width(price);
            int nameMax = listWidth() - 24 - priceW - 16;
            GuiDraw.fit(g, this.font, stack.getHoverName().getString(), lx + 22, ry + 6, nameMax, locked ? 0x808080 : 0xFFFFFF, false);

            int priceColor = locked ? GuiDraw.TEXT_DIM : (balance >= offer.priceCents() ? 0x7CF07C : 0xF07C7C);
            int px = lx + listWidth() - 4 - priceW;
            g.drawString(this.font, price, px, ry + 6, priceColor, false);
            if (locked) {
                GuiDraw.padlock(g, px - 11, ry + 6, 0xFFB0A060);
            }
        }

        // scrollbar
        int sx = lx + listWidth() + 2;
        int trackH = visibleRows * ROW_H;
        int max = maxScroll();
        int thumbH = max == 0 ? trackH : Math.max(12, trackH * visibleRows / Math.max(1, this.visible.size()));
        int thumbY = max == 0 ? ly : ly + (trackH - thumbH) * this.scroll / max;
        GuiDraw.scrollbar(g, sx, ly, SCROLL_W, trackH, thumbY, thumbH, this.dragging);

        // progress to the next rank, under the header
        long nextAt = ClientData.nextThreshold();
        float t = nextAt <= 0 ? 1.0F : (float) Math.min(1.0D, ClientData.lifetime() / (double) nextAt);
        GuiDraw.bar(g, x + 8, y + TAB_Y - 4, this.imageWidth - 16, 3, t, 0xFFE8C277, 0xFF9C7A35);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        String balance = Money.format(ClientData.balance());
        int balanceW = this.font.width(balance);
        GuiDraw.fit(g, this.font, this.title, 8, 6, this.imageWidth - 16 - balanceW - 6, GuiDraw.TITLE, false);
        g.drawString(this.font, balance, this.imageWidth - 8 - balanceW, 6, GuiDraw.GOOD, false);

        Component rank = Component.translatable("gui.tacztycoon.rank", Ranks.name(ClientData.rank()));
        long next = ClientData.nextThreshold();
        Component progress = next < 0
                ? Component.translatable("gui.tacztycoon.max_rank")
                : Component.translatable("gui.tacztycoon.next_rank", Money.format(next));
        // rank on the left, progress on the right, each in its own half
        int half = (this.imageWidth - 16) / 2 - 3;
        GuiDraw.fit(g, this.font, rank.getString(), 8, 17, half, GuiDraw.TEXT, false, 0.8F);
        String prog = progress.getString();
        int pw = Math.min(half, Math.round(this.font.width(prog) * 0.8F));
        GuiDraw.fit(g, this.font, prog, this.imageWidth - 8 - pw, 17, half, GuiDraw.TEXT_DIM, false, 0.8F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int row = rowAt(mouseX, mouseY);
        if (row >= 0) {
            ShopOffer offer = this.menu.offers().get(this.visible.get(row));
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, offer.stack()));
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.tacztycoon.price", Money.format(offer.priceCents())).withStyle(ChatFormatting.GREEN));
            if ("black_market".equals(offer.category())) {
                lines.add(Component.translatable("gui.tacztycoon.black_market_hint").withStyle(ChatFormatting.DARK_PURPLE));
            }
            if (ClientData.rank() < offer.minRank()) {
                lines.add(Component.translatable("gui.tacztycoon.requires_rank", Ranks.name(offer.minRank())).withStyle(ChatFormatting.RED));
            } else {
                lines.add(Component.translatable("gui.tacztycoon.shop_hint").withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY, offer.stack());
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int tab = tabAt(mouseX, mouseY);
            if (tab >= 0) {
                this.selected = this.categories.get(tab);
                this.scroll = 0;
                refilter();
                playClick();
                return true;
            }
            int sx = this.leftPos + LIST_X + listWidth() + 2;
            int ly = this.topPos + this.listY;
            if (mouseX >= sx && mouseX < sx + SCROLL_W && mouseY >= ly && mouseY < ly + visibleRows * ROW_H) {
                this.dragging = true;
                scrollTo(mouseY);
                return true;
            }
            int row = rowAt(mouseX, mouseY);
            if (row >= 0) {
                int offerIndex = this.visible.get(row);
                TycoonNetwork.sendToServer(new BuyPacket(this.menu.containerId, offerIndex, hasShiftDown() ? 10 : 1));
                playClick();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
        int ly = this.topPos + this.listY;
        float t = (float) ((mouseY - ly) / (visibleRows * ROW_H));
        this.scroll = Mth.clamp(Math.round(t * maxScroll()), 0, maxScroll());
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
