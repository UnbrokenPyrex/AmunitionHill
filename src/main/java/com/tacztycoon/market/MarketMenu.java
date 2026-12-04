package com.tacztycoon.market;

import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.menu.ServerChestMenu;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The player market screen (Trading Post, /tycoon market): 45 listings per page. Click someone else's listing twice to
 * buy it, click your own to take it back.
 */
public class MarketMenu extends ServerChestMenu {
    private static final int PER_PAGE = 45;
    private static final int PREV = 45;
    private static final int MINE = 47;
    private static final int INFO = 49;
    private static final int HELP = 51;
    private static final int NEXT = 53;

    private int page;
    private boolean onlyMine;
    private long confirmId = -1;
    private long confirmUntil;
    private final List<Market.Listing> shown = new ArrayList<>();

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new MarketMenu(id, inv), Component.translatable("gui.tacztycoon.market.title")));
    }

    public MarketMenu(int containerId, Inventory inventory) {
        super(containerId, inventory, 6);
        refresh();
    }

    private List<Market.Listing> filtered() {
        List<Market.Listing> out = new ArrayList<>();
        for (Market.Listing l : Market.get(player.server).listings()) {
            if (!onlyMine || l.seller().equals(player.getUUID())) {
                out.add(l);
            }
        }
        return out;
    }

    @Override
    protected void refresh() {
        List<Market.Listing> all = filtered();
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        shown.clear();
        for (int i = 0; i < display.getContainerSize(); i++) {
            display.setItem(i, i < PER_PAGE ? ItemStack.EMPTY : filler());
        }
        boolean confirming = confirmId >= 0 && player.level().getGameTime() < confirmUntil;
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < all.size(); i++) {
            Market.Listing l = all.get(page * PER_PAGE + i);
            shown.add(l);
            boolean mine = l.seller().equals(player.getUUID());
            List<Component> lore = new ArrayList<>();
            lore.add(Component.translatable("gui.tacztycoon.market.price", Money.format(l.price())).withStyle(ChatFormatting.GREEN));
            lore.add(Component.translatable("gui.tacztycoon.market.seller", l.sellerName()).withStyle(ChatFormatting.GRAY));
            lore.add(Component.empty());
            if (mine) {
                lore.add(Component.translatable("gui.tacztycoon.market.yours").withStyle(ChatFormatting.YELLOW));
            } else if (confirming && confirmId == l.id()) {
                lore.add(Component.translatable("gui.tacztycoon.market.confirm").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            } else {
                lore.add(Component.translatable("gui.tacztycoon.market.buy").withStyle(ChatFormatting.AQUA));
            }
            ItemStack icon = withLore(l.stack(), lore);
            if (confirming && confirmId == l.id()) {
                glint(icon);
            }
            display.setItem(i, icon);
        }
        long balance = Bank.get(player.server).account(player.getUUID()).balance;
        display.setItem(PREV, page > 0 ? named(Items.ARROW, Component.translatable("gui.tacztycoon.market.prev"), List.of()) : filler());
        display.setItem(NEXT, page < pages - 1 ? named(Items.ARROW, Component.translatable("gui.tacztycoon.market.next"), List.of()) : filler());
        display.setItem(MINE, named(onlyMine ? Items.CHEST : Items.ENDER_CHEST,
                Component.translatable(onlyMine ? "gui.tacztycoon.market.show_all" : "gui.tacztycoon.market.show_mine"),
                List.of(Component.translatable("gui.tacztycoon.market.listed", Market.get(player.server).countBy(player.getUUID()),
                        TycoonConfig.COMMON.marketMaxListings.get()))));
        display.setItem(INFO, named(Items.GOLD_INGOT, Component.translatable("gui.tacztycoon.market.balance", Money.format(balance))
                .withStyle(ChatFormatting.GOLD), List.of(Component.translatable("gui.tacztycoon.market.page", page + 1, pages))));
        int fee = (int) Math.round(TycoonConfig.COMMON.marketFee.get() * 100.0D);
        display.setItem(HELP, named(Items.WRITABLE_BOOK, Component.translatable("gui.tacztycoon.market.help"), List.of(
                Component.translatable("gui.tacztycoon.market.help1"),
                Component.translatable("gui.tacztycoon.market.help2"),
                Component.translatable("gui.tacztycoon.market.help3", fee))));
    }

    @Override
    protected void onClick(int slot, int button, ClickType type) {
        if (slot == PREV) {
            page--;
            return;
        }
        if (slot == NEXT) {
            page++;
            return;
        }
        if (slot == MINE) {
            onlyMine = !onlyMine;
            page = 0;
            return;
        }
        if (slot >= PER_PAGE || slot >= shown.size()) {
            return;
        }
        Market.Listing l = shown.get(slot);
        Market market = Market.get(player.server);
        if (market.byId(l.id()) == null) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.market_gone").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (l.seller().equals(player.getUUID())) {
            market.remove(l);
            give(player, l.stack().copy());
            player.displayClientMessage(Component.translatable("message.tacztycoon.market_cancelled", com.tacztycoon.compat.TaczCompat.chatName(l.stack()))
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        long now = player.level().getGameTime();
        if (confirmId != l.id() || now >= confirmUntil) {
            confirmId = l.id();
            confirmUntil = now + 100;
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
            return;
        }
        confirmId = -1;
        buy(player, l);
    }

    /** Buys a listing for the player. Returns true on success. */
    public static boolean buy(ServerPlayer player, Market.Listing l) {
        Market market = Market.get(player.server);
        Bank bank = Bank.get(player.server);
        if (market.byId(l.id()) == null) {
            return false;
        }
        if (!bank.withdraw(player.getUUID(), l.price())) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.not_enough_money", Money.format(l.price()))
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        market.remove(l);
        long fee = Math.round(l.price() * TycoonConfig.COMMON.marketFee.get());
        bank.deposit(l.seller(), l.price() - fee, false);
        com.tacztycoon.economy.IncomeLog.record(player.server, l.seller(), com.tacztycoon.economy.IncomeLog.Source.MARKET, l.price() - fee);
        give(player, l.stack().copy());
        player.sendSystemMessage(Component.translatable("message.tacztycoon.market_bought", com.tacztycoon.compat.TaczCompat.chatName(l.stack()), l.sellerName(),
                Money.format(l.price())).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), ModSounds.SALE.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
        TycoonTrigger.fire(player, "market_buy");
        EconomyService.sync(player);
        ServerPlayer seller = player.server.getPlayerList().getPlayer(l.seller());
        if (seller != null) {
            seller.sendSystemMessage(Component.translatable("message.tacztycoon.market_sold", player.getDisplayName(), com.tacztycoon.compat.TaczCompat.chatName(l.stack()),
                    Money.format(l.price() - fee)).withStyle(ChatFormatting.GOLD));
            seller.level().playSound(null, seller.blockPosition(), ModSounds.SALE.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
            TycoonTrigger.fire(seller, "market_sale");
            EconomyService.sync(seller);
        }
        return true;
    }

    /** Puts the stack in the player's hand up for sale. Returns a problem, or null when listed. */
    public static Component list(ServerPlayer player, long price) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return Component.translatable("message.tacztycoon.market_hold");
        }
        if (price <= 0) {
            return Component.translatable("message.tacztycoon.market_price");
        }
        Market market = Market.get(player.server);
        int max = TycoonConfig.COMMON.marketMaxListings.get();
        if (market.countBy(player.getUUID()) >= max) {
            return Component.translatable("message.tacztycoon.market_full", max);
        }
        ItemStack stack = held.copy();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        market.add(player.getUUID(), player.getGameProfile().getName(), stack, price);
        player.sendSystemMessage(Component.translatable("message.tacztycoon.market_listed", stack.getCount(), com.tacztycoon.compat.TaczCompat.chatName(stack),
                Money.format(price)).withStyle(ChatFormatting.GREEN));
        return null;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }
}
