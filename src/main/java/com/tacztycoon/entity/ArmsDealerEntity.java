package com.tacztycoon.entity;

import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.menu.SellMenu;
import com.tacztycoon.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Buys guns, ammunition, parts and materials. */
public class ArmsDealerEntity extends TycoonNpc {
    public ArmsDealerEntity(EntityType<? extends ArmsDealerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void openFor(ServerPlayer player) {
        EconomyService.sync(player);
        final int npcId = this.getId();
        NetworkHooks.openScreen(player,
                new SimpleMenuProvider((containerId, inventory, p) -> new SellMenu(containerId, inventory, npcId), this.getDisplayName()),
                buf -> buf.writeVarInt(npcId));
    }

    @Override
    protected ItemStack contractItem() {
        return new ItemStack(ModItems.ARMS_DEALER_CONTRACT.get());
    }
}
