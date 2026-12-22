package com.tacztycoon.client.screen;

import com.tacztycoon.client.ClientData;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.menu.SellMenu;
import com.tacztycoon.network.SellPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Arms Dealer: drop items into the grid, see the offer, press Sell All. */
public class SellScreen extends AbstractContainerScreen<SellMenu> {
    private static final int INFO_Y = 76;
    private Button sellButton;
    private long offerCents;

    public SellScreen(SellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = SellMenu.INV_Y + 82;
        this.inventoryLabelY = SellMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        this.sellButton = this.addRenderableWidget(new TycoonButton(this.leftPos + this.imageWidth - 8 - 62, this.topPos + INFO_Y, 62, 20,
                Component.translatable("gui.tacztycoon.sell_all"), b -> TycoonNetwork.sendToServer(new SellPacket(this.menu.containerId)), true));
        updateOffer();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateOffer();
    }

    private void updateOffer() {
        PriceTable table = ClientData.prices();
        long base = 0L;
        for (int i = 0; i < SellMenu.SELL_SLOTS; i++) {
            base += table.stackCents(this.menu.getSlot(i).getItem());
        }
        this.offerCents = Math.round(base * ClientData.saleMultiplier());
        if (this.sellButton != null) {
            this.sellButton.active = this.offerCents > 0;
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiDraw.panel(g, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        for (Slot slot : this.menu.slots) {
            GuiDraw.slot(g, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
        }
        GuiDraw.inset(g, this.leftPos + 7, this.topPos + INFO_Y - 1, this.imageWidth - 14 - 66, 22, 0xFF1D2A1F);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        String balance = Money.format(ClientData.balance());
        int balanceW = this.font.width(balance);
        GuiDraw.fit(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 16 - balanceW - 6, GuiDraw.TITLE, false);
        g.drawString(this.font, balance, this.imageWidth - 8 - balanceW, this.titleLabelY, GuiDraw.GOOD, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GuiDraw.TEXT, false);

        Component offer = Component.translatable("gui.tacztycoon.offer", Money.format(this.offerCents));
        int infoW = this.imageWidth - 14 - 66 - 8;
        GuiDraw.fit(g, this.font, offer, 11, INFO_Y + 2, infoW, this.offerCents > 0 ? 0x7CF07C : 0x8FA08F, true);
        int bonus = (int) Math.round((ClientData.saleMultiplier() - 1.0D) * 100.0D);
        Component sub = bonus != 0
                ? Component.translatable("gui.tacztycoon.bonus", bonus)
                : Component.translatable("gui.tacztycoon.sell_hint");
        GuiDraw.fit(g, this.font, sub.getString(), 11, INFO_Y + 12, infoW, 0xB8C8B8, false, 0.75F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        java.util.List<String> hot = com.tacztycoon.economy.MarketDemand.hot();
        net.minecraft.world.item.ItemStack hovered = demandPanel(g, hot, mouseX, mouseY);
        if (!hovered.isEmpty()) {
            g.renderTooltip(this.font, hovered, mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }

    /** "In demand today": the day's guns beside the counter, each with its icon and price. Returns the one under the mouse. */
    private net.minecraft.world.item.ItemStack demandPanel(GuiGraphics g, java.util.List<String> hot, int mx, int my) {
        net.minecraft.world.item.Item gunItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                new net.minecraft.resources.ResourceLocation("tacz", "modern_kinetic_gun"));
        if (hot.isEmpty() || gunItem == null || gunItem == net.minecraft.world.item.Items.AIR) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        int w = 112, rowH = 20;
        int h = 30 + hot.size() * rowH + 4;
        int x = this.leftPos - w - 4, y = this.topPos;
        if (x < 2) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        GuiDraw.panel(g, x, y, w, h);
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.demand").getString(), x + 8, y + 7, w - 16, GuiDraw.TITLE, false);
        GuiDraw.fit(g, this.font, Component.translatable("gui.tacztycoon.demand_sub",
                Math.round(com.tacztycoon.economy.MarketDemand.bonus() * 100.0D)).getString(), x + 8, y + 18, w - 16, GuiDraw.GOOD, false, 0.75F);
        net.minecraft.world.item.ItemStack under = net.minecraft.world.item.ItemStack.EMPTY;
        for (int i = 0; i < hot.size(); i++) {
            net.minecraft.world.item.ItemStack gun = new net.minecraft.world.item.ItemStack(gunItem);
            gun.getOrCreateTag().putString("GunId", hot.get(i));
            int ry = y + 28 + i * rowH;
            GuiDraw.inset(g, x + 6, ry, w - 12, rowH - 2, 0xFF1A1E22);
            g.renderItem(gun, x + 8, ry + 1);
            GuiDraw.fit(g, this.font, gun.getHoverName().getString(), x + 27, ry + 2, w - 36, GuiDraw.TEXT, false, 0.75F);
            long cents = Math.round(ClientData.prices().unitCents(gun) * ClientData.saleMultiplier());
            if (cents > 0) {
                GuiDraw.fit(g, this.font, Money.format(cents), x + 27, ry + 10, w - 36, GuiDraw.GOOD, false, 0.7F);
            }
            if (mx >= x + 6 && mx < x + w - 6 && my >= ry && my < ry + rowH - 2) {
                under = gun;
            }
        }
        return under;
    }
}
