package com.tacztycoon.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * A server-driven screen shown in a plain chest window: the top slots hold display items (with names and lore) and
 * clicking them runs {@link #onClick}. No client code needed, nothing in the display can be taken.
 */
public abstract class ServerChestMenu extends ChestMenu {
    protected final ServerPlayer player;
    protected final SimpleContainer display;
    private final int displaySlots;

    protected ServerChestMenu(int containerId, Inventory inventory, int rows) {
        super(rows == 6 ? MenuType.GENERIC_9x6 : rows == 5 ? MenuType.GENERIC_9x5 : rows == 4 ? MenuType.GENERIC_9x4
                : rows == 2 ? MenuType.GENERIC_9x2 : rows == 1 ? MenuType.GENERIC_9x1 : MenuType.GENERIC_9x3,
                containerId, inventory, new SimpleContainer(rows * 9), rows);
        this.player = (ServerPlayer) inventory.player;
        this.display = (SimpleContainer) getContainer();
        this.displaySlots = rows * 9;
    }

    /** Fill {@link #display} with the current state. */
    protected abstract void refresh();

    /** A display slot was clicked. */
    protected abstract void onClick(int slot, int button, ClickType type);

    @Override
    public void clicked(int slotId, int button, ClickType type, Player p) {
        if (slotId >= 0 && slotId < displaySlots) {
            if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
                onClick(slotId, button, type);
                refresh();
            }
            sendAllDataToRemote();
            return;
        }
        if (type == ClickType.PICKUP_ALL || type == ClickType.QUICK_MOVE) {
            sendAllDataToRemote();
            return;
        }
        super.clicked(slotId, button, type, p);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.container != display;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != display;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.isAlive();
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        display.clearContent();
    }

    // ------------------------------------------------------------------ display helpers

    protected static ItemStack named(ItemStack stack, Component name, List<Component> lore) {
        ItemStack s = stack.copy();
        s.setHoverName(name.copy().withStyle(st -> st.withItalic(false)));
        CompoundTag display = s.getOrCreateTagElement("display");
        ListTag lines = new ListTag();
        for (Component line : lore) {
            Component plain = line.copy().withStyle(st -> st.withItalic(false).withColor(st.getColor() == null
                    ? net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.GRAY) : st.getColor()));
            lines.add(StringTag.valueOf(Component.Serializer.toJson(plain)));
        }
        display.put("Lore", lines);
        return s;
    }

    /** Keeps the item's own name (TaCZ names guns and ammo on the client) and adds lines under its tooltip. */
    protected static ItemStack withLore(ItemStack stack, List<Component> lore) {
        ItemStack s = stack.copy();
        CompoundTag display = s.getOrCreateTagElement("display");
        ListTag lines = display.contains("Lore", net.minecraft.nbt.Tag.TAG_LIST) ? display.getList("Lore", net.minecraft.nbt.Tag.TAG_STRING) : new ListTag();
        for (Component line : lore) {
            Component plain = line.copy().withStyle(st -> st.withItalic(false).withColor(st.getColor() == null
                    ? net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.GRAY) : st.getColor()));
            lines.add(StringTag.valueOf(Component.Serializer.toJson(plain)));
        }
        display.put("Lore", lines);
        return s;
    }

    protected static ItemStack named(net.minecraft.world.item.Item item, Component name, List<Component> lore) {
        return named(new ItemStack(item), name, lore);
    }

    protected static ItemStack filler() {
        ItemStack s = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
        s.setHoverName(Component.literal(" "));
        return s;
    }

    protected static ItemStack glint(ItemStack stack) {
        stack.getOrCreateTag().putBoolean("tacztycoon_glint", true);
        stack.enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 1);
        stack.getOrCreateTag().putInt("HideFlags", 1);
        return stack;
    }
}
