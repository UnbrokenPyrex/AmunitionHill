package com.tacztycoon.orders;

import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.economy.Ranks;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.menu.ServerChestMenu;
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

/** The Order Board: the player's delivery orders, a "hand in" click per order and a paid "new orders" button. */
public class OrderBoardMenu extends ServerChestMenu {
    private static final int FIRST = 2;
    private static final int INFO = 18;
    private static final int REROLL = 22;
    private static final int CLOSE = 26;

    public static void open(ServerPlayer player) {
        Orders.get(player.server).refresh(player.server, player.getUUID());
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new OrderBoardMenu(id, inv),
                Component.translatable("gui.tacztycoon.orders.title")));
    }

    public OrderBoardMenu(int containerId, Inventory inventory) {
        super(containerId, inventory, 3);
        refresh();
    }

    private List<Orders.Order> orders() {
        return Orders.get(player.server).orders(player.getUUID());
    }

    public static long rerollCost(ServerPlayer player) {
        int rank = Ranks.rankFor(Bank.get(player.server).account(player.getUUID()).lifetime);
        return Money.toCents(TycoonConfig.COMMON.orderRerollCost.get()) * (rank + 1L);
    }

    @Override
    protected void refresh() {
        for (int i = 0; i < display.getContainerSize(); i++) {
            display.setItem(i, filler());
        }
        long day = Orders.today(player.server);
        List<Orders.Order> list = orders();
        int start = Math.max(0, FIRST + (5 - list.size()) / 2);
        for (int i = 0; i < list.size() && i < 7; i++) {
            Orders.Order o = list.get(i);
            int have = count(o);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.translatable("gui.tacztycoon.orders.deliver", o.amount).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            lore.add(Component.translatable("gui.tacztycoon.orders.from", o.client()).withStyle(ChatFormatting.GRAY));
            lore.add(Component.translatable("gui.tacztycoon.orders.progress", o.delivered, o.amount).withStyle(ChatFormatting.YELLOW));
            lore.add(Component.translatable("gui.tacztycoon.orders.reward", Money.format(o.reward)).withStyle(ChatFormatting.GREEN));
            long left = o.due - day;
            lore.add(Component.translatable(left <= 0 ? "gui.tacztycoon.orders.due_today" : "gui.tacztycoon.orders.due", left)
                    .withStyle(left <= 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
            lore.add(Component.empty());
            lore.add(Component.translatable(have > 0 ? "gui.tacztycoon.orders.hand_in" : "gui.tacztycoon.orders.how", have)
                    .withStyle(have > 0 ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            ItemStack icon = withLore(o.icon(), lore);
            icon.setCount(Math.max(1, Math.min(64, o.amount - o.delivered)));
            display.setItem(start + i, icon);
        }
        Bank.Account a = Bank.get(player.server).account(player.getUUID());
        display.setItem(INFO, named(Items.BOOK, Component.translatable("gui.tacztycoon.orders.info").withStyle(ChatFormatting.WHITE), List.of(
                Component.translatable("gui.tacztycoon.orders.done", a.ordersDone),
                Component.translatable("gui.tacztycoon.orders.slots", Orders.slots(player.server, player.getUUID())),
                Component.translatable("gui.tacztycoon.orders.help1"),
                Component.translatable("gui.tacztycoon.orders.help2"))));
        display.setItem(REROLL, named(Items.PAPER, Component.translatable("gui.tacztycoon.orders.reroll").withStyle(ChatFormatting.WHITE), List.of(
                Component.translatable("gui.tacztycoon.orders.reroll_cost", Money.format(rerollCost(player))).withStyle(ChatFormatting.GREEN),
                Component.translatable("gui.tacztycoon.orders.reroll_desc"))));
        display.setItem(CLOSE, named(Items.BARRIER, Component.translatable("gui.tacztycoon.close").withStyle(ChatFormatting.RED), List.of()));
    }

    private int count(Orders.Order o) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) {
            if (o.matches(s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    @Override
    protected void onClick(int slot, int button, ClickType type) {
        if (slot == CLOSE) {
            player.closeContainer();
            return;
        }
        if (slot == REROLL) {
            long cost = rerollCost(player);
            if (!Bank.get(player.server).withdraw(player.getUUID(), cost)) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.not_enough_money", Money.format(cost))
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            Orders.get(player.server).reroll(player.server, player.getUUID());
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
            EconomyService.sync(player);
            return;
        }
        List<Orders.Order> list = orders();
        int start = Math.max(0, FIRST + (5 - list.size()) / 2);
        int idx = slot - start;
        if (slot < 9 && idx >= 0 && idx < list.size()) {
            handIn(player, list.get(idx));
        }
    }

    /** Sells matching items from the inventory to the order's trader (normal price, plus the order when it is done). */
    public static int handIn(ServerPlayer player, Orders.Order o) {
        int need = o.amount - o.delivered;
        int took = 0;
        long value = 0L;
        for (ItemStack s : player.getInventory().items) {
            if (need <= 0) {
                break;
            }
            if (o.matches(s)) {
                int n = Math.min(need, s.getCount());
                value += PriceTable.server().unitCents(s) * n;
                s.shrink(n);
                need -= n;
                took += n;
            }
        }
        if (took == 0) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.order_nothing").withStyle(ChatFormatting.RED), true);
            return 0;
        }
        ItemStack sold = o.icon();
        sold.setCount(took);
        EconomyService.sellFromMenu(player, value, took);
        Orders.get(player.server).deliver(player.server, player.getUUID(), sold);
        EconomyService.sync(player);
        return took;
    }
}
