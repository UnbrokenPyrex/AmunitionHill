package com.tacztycoon.worldevent;

import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class SupplyCrateBlockEntity extends RandomizableContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    /** The world event this crate belongs to (null once someone opened it). */
    private UUID eventId;

    public SupplyCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUPPLY_CRATE.get(), pos, state);
    }

    public void setEvent(UUID id) {
        eventId = id;
        setChanged();
    }

    public UUID event() {
        return eventId;
    }

    /** First opening: the event is secured and the flare goes out. */
    public void opened(ServerPlayer player) {
        if (level == null) {
            return;
        }
        if (getBlockState().getValue(SupplyCrateBlock.SIGNAL)) {
            level.setBlock(worldPosition, getBlockState().setValue(SupplyCrateBlock.SIGNAL, false), 3);
        }
        if (eventId != null) {
            UUID id = eventId;
            eventId = null;
            setChanged();
            WorldEventManager.claim(player.server, id, player);
        }
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.tacztycoon.supply_crate");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        return ChestMenu.threeRows(id, inv, this);
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(tag)) {
            ContainerHelper.loadAllItems(tag, items);
        }
        eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!trySaveLootTable(tag)) {
            ContainerHelper.saveAllItems(tag, items);
        }
        if (eventId != null) {
            tag.putUUID("Event", eventId);
        }
    }
}
