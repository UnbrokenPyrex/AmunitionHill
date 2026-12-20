package com.tacztycoon.menu;

import com.tacztycoon.item.AmmoPouchItem;
import com.tacztycoon.registry.ModMenus;
import com.tacztycoon.turret.TurretAmmo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * The Ammo Pouch's 3x3 grid (laid out like a dispenser) over the player's inventory. Only ammo boxes go in. The slot
 * holding the pouch itself is locked while it is open, and number-key or off-hand swaps that would move it are refused,
 * so the pouch can never be in two places at once.
 */
public class AmmoPouchMenu extends AbstractContainerMenu {
    public static final int SLOTS = AmmoPouchItem.SLOTS;
    private final int pouchSlot;
    /** Server: the very pouch stack in the player's inventory. Client: empty (the slots mirror what the server sends). */
    private final ItemStack pouch;
    private final ItemStackHandler items;

    /** Server side. */
    public AmmoPouchMenu(int id, Inventory inv, int pouchSlot) {
        this(id, inv, pouchSlot, inv.getItem(pouchSlot), null);
    }

    /** Client side. */
    public static AmmoPouchMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        return new AmmoPouchMenu(id, inv, buf.readVarInt(), ItemStack.EMPTY, new Mirror());
    }

    private AmmoPouchMenu(int id, Inventory inv, int pouchSlot, ItemStack pouch, ItemStackHandler mirror) {
        super(ModMenus.AMMO_POUCH.get(), id);
        this.pouchSlot = pouchSlot;
        this.pouch = pouch;
        this.items = mirror != null ? mirror : AmmoPouchItem.open(pouch);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new SlotItemHandler(items, col + row * 3, 62 + col * 18, 17 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(slot(inv, col, 8 + col * 18, 142));
        }
    }

    private Slot slot(Inventory inv, int index, int x, int y) {
        return index == pouchSlot ? new Locked(inv, index, x, y) : new Slot(inv, index, x, y);
    }

    public int pouchSlot() {
        return pouchSlot;
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (type == ClickType.SWAP && (button == pouchSlot || button == Inventory.SLOT_OFFHAND && pouchSlot == Inventory.SLOT_OFFHAND)) {
            return; // a number key or F would move the open pouch
        }
        if (slotId >= 0 && slotId < slots.size() && slots.get(slotId) instanceof Locked) {
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || slot instanceof Locked) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!TurretAmmo.isBox(stack) || !moveItemStackTo(stack, 0, SLOTS, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void broadcastChanges() {
        if (items instanceof AmmoPouchItem.Items live) {
            live.save(); // boxes topped up in place (TaCZ's right-click loading) reach the pouch too
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        if (pouch.isEmpty()) {
            return true; // client: the server decides
        }
        return player.isAlive() && player.getInventory().getItem(pouchSlot) == pouch;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (items instanceof AmmoPouchItem.Items live) {
            AmmoPouchItem.close(pouch, live);
        }
    }

    /** The pouch's own slot while it is open: it cannot be taken, swapped or dropped. */
    private static final class Locked extends Slot {
        Locked(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /** Client copy of the nine slots: same rules, no NBT. */
    private static final class Mirror extends ItemStackHandler {
        Mirror() {
            super(SLOTS);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return TurretAmmo.isBox(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    }
}
