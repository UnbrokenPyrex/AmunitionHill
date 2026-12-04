package com.tacztycoon.menu;

import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Arms Dealer screen: 27 "sell" slots plus the player inventory. */
public class SellMenu extends AbstractContainerMenu {
    public static final int ROWS = 3;
    public static final int SELL_SLOTS = ROWS * 9;
    public static final int GRID_Y = 18;
    public static final int INV_Y = 112;

    private final SimpleContainer sellContainer = new SimpleContainer(SELL_SLOTS);
    private final int npcId;

    public static SellMenu fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        return new SellMenu(containerId, inventory, buf.readVarInt());
    }

    public SellMenu(int containerId, Inventory inventory, int npcId) {
        super(ModMenus.SELL.get(), containerId);
        this.npcId = npcId;
        final boolean clientSide = inventory.player.level().isClientSide;
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(sellContainer, col + row * 9, 8 + col * 18, GRID_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return PriceTable.forSide(clientSide).isSellable(stack);
                    }
                });
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, INV_Y + 58));
        }
    }

    public void sellAll(ServerPlayer player) {
        PriceTable table = PriceTable.server();
        long total = 0L;
        int count = 0;
        java.util.List<ItemStack> sold = new java.util.ArrayList<>();
        for (int i = 0; i < SELL_SLOTS; i++) {
            ItemStack stack = sellContainer.getItem(i);
            long value = table.stackCents(stack);
            if (value > 0) {
                total += value;
                count += stack.getCount();
                sold.add(stack.copy());
                sellContainer.setItem(i, ItemStack.EMPTY);
            }
        }
        if (total > 0) {
            EconomyService.sellFromMenu(player, total, count);
            com.tacztycoon.orders.Orders orders = com.tacztycoon.orders.Orders.get(player.server);
            for (ItemStack s : sold) {
                orders.deliver(player.server, player.getUUID(), s);
            }
        } else {
            player.displayClientMessage(Component.translatable("message.tacztycoon.nothing_to_sell").withStyle(ChatFormatting.RED), true);
        }
        this.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < SELL_SLOTS) {
                if (!this.moveItemStackTo(stack, SELL_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!PriceTable.forSide(player.level().isClientSide).isSellable(stack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stack, 0, SELL_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        Entity npc = player.level().getEntity(npcId);
        return npc != null && npc.isAlive() && player.distanceToSqr(npc) < 64.0D;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, sellContainer);
    }
}
