package com.tacztycoon.menu;

import com.tacztycoon.economy.ShopOffer;
import com.tacztycoon.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Shopkeeper screen. Holds a snapshot of the offers so client and server agree on indices. */
public class ShopMenu extends AbstractContainerMenu {
    private final int npcId;
    private final List<ShopOffer> offers;

    public static ShopMenu fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        int npcId = buf.readVarInt();
        return new ShopMenu(containerId, inventory, npcId, ShopOffer.readList(buf));
    }

    public ShopMenu(int containerId, Inventory inventory, int npcId, List<ShopOffer> offers) {
        super(ModMenus.SHOP.get(), containerId);
        this.npcId = npcId;
        this.offers = List.copyOf(offers);
    }

    public List<ShopOffer> offers() {
        return offers;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        Entity npc = player.level().getEntity(npcId);
        return npc != null && npc.isAlive() && player.distanceToSqr(npc) < 64.0D;
    }
}
