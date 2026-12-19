package com.tacztycoon.worldevent;

import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A supply crate's screen: a chest you can only take from. */
public class CrateMenu extends ChestMenu {
    public CrateMenu(int id, Inventory inv, Container crate) {
        super(ModMenus.SUPPLY_CRATE.get(), id, inv, crate, 3);
        for (int i = 0; i < 27; i++) {
            Slot old = slots.get(i);
            Slot takeOnly = new TakeOnlySlot(crate, old.getContainerSlot(), old.x, old.y);
            takeOnly.index = i;
            slots.set(i, takeOnly);
        }
    }

    public static CrateMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        return new CrateMenu(id, inv, new SimpleContainer(27));
    }

    /** Shift-click takes loot out; nothing moves the other way. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= 27) {
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, index);
    }

    private static final class TakeOnlySlot extends Slot {
        TakeOnlySlot(Container c, int slot, int x, int y) {
            super(c, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}
