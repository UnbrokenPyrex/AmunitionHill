package com.tacztycoon.entity;

import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.ShopOffer;
import com.tacztycoon.economy.ShopRegistry;
import com.tacztycoon.menu.ShopMenu;
import com.tacztycoon.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/** Sells machines, materials, attachments and supplies for money. */
public class ShopkeeperEntity extends TycoonNpc {
    public ShopkeeperEntity(EntityType<? extends ShopkeeperEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void openFor(ServerPlayer player) {
        EconomyService.sync(player);
        final int npcId = this.getId();
        final List<ShopOffer> offers = new java.util.ArrayList<>(ShopRegistry.INSTANCE.offers());
        offers.addAll(com.tacztycoon.economy.BlackMarket.today(player.server));
        NetworkHooks.openScreen(player,
                new SimpleMenuProvider((containerId, inventory, p) -> new ShopMenu(containerId, inventory, npcId, offers), this.getDisplayName()),
                buf -> {
                    buf.writeVarInt(npcId);
                    ShopOffer.writeList(buf, offers);
                });
    }

    @Override
    protected ItemStack contractItem() {
        return new ItemStack(ModItems.SHOPKEEPER_CONTRACT.get());
    }
}
