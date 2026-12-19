package com.tacztycoon.worldevent;

import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * A supply crate: cargo to take, never a box to keep things in. Nothing can be put in (by hand, hopper or pipe), and a
 * crate that came with loot vanishes once it has been emptied, leaving the ground as it was before it landed.
 */
public class SupplyCrateBlockEntity extends RandomizableContainerBlockEntity {
    public static final ResourceLocation CRASH_LOOT = new ResourceLocation("tacztycoon", "chests/crash_site");
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    /** The world event this crate belongs to (null once someone opened it). */
    private UUID eventId;
    /** Came with loot: vanishes when emptied. */
    private boolean scavenge;
    /** What stood here before the crate (put back when it vanishes). */
    @Nullable
    private CompoundTag under;
    private int openers;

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

    public void setUnder(BlockState was) {
        under = was.isAir() || was.getBlock() instanceof SupplyCrateBlock ? null : NbtUtils.writeBlockState(was);
        setChanged();
    }

    @Override
    public void setLootTable(ResourceLocation table, long seed) {
        super.setLootTable(table, seed);
        if (table != null) {
            scavenge = true;
        }
    }

    /** Whether the loot still to come is the old crash site's (checked before the crate is first opened). */
    public boolean holdsCrashLoot() {
        return CRASH_LOOT.equals(lootTable);
    }

    /** First opening: the event is secured and the flare goes out. */
    public void opened(ServerPlayer player, boolean crashLoot) {
        if (level == null) {
            return;
        }
        if (getBlockState().getValue(SupplyCrateBlock.SIGNAL)) {
            level.setBlock(worldPosition, getBlockState().setValue(SupplyCrateBlock.SIGNAL, false), 3);
        }
        if (crashLoot) {
            com.tacztycoon.advancement.TycoonTrigger.fire(player, "crash_site");
        }
        if (eventId != null) {
            UUID id = eventId;
            eventId = null;
            setChanged();
            WorldEventManager.claim(player.server, id, player);
        }
    }

    /** Nothing left in it (and no loot still to roll). */
    public boolean emptyNow() {
        if (lootTable != null) {
            return false;
        }
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Empties it without spilling anything (an expired event's crate going away). */
    public void discardContents() {
        lootTable = null;
        items.clear();
        scavenge = false;
    }

    /** Gone: the ground as it was before the crate, a puff of dust and the creak of the lid. */
    public void vanish() {
        if (!(level instanceof ServerLevel sl) || !scavenge) {
            return;
        }
        BlockState was = Blocks.AIR.defaultBlockState();
        if (under != null) {
            was = NbtUtils.readBlockState(sl.holderLookup(Registries.BLOCK), under);
        }
        scavenge = false;
        BlockPos p = worldPosition;
        sl.sendParticles(ParticleTypes.POOF, p.getX() + 0.5D, p.getY() + 0.4D, p.getZ() + 0.5D, 14, 0.3D, 0.25D, 0.3D, 0.02D);
        sl.playSound(null, p, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
        sl.setBlock(p, was, 3);
        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: an emptied supply crate at {} is gone", p.toShortString());
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide && scavenge && emptyNow()) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 2);
        }
    }

    /** Called from the block's scheduled tick: vanish if empty and nobody is looking inside. */
    void checkEmpty() {
        if (scavenge && openers <= 0 && emptyNow()) {
            vanish();
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public void startOpen(Player player) {
        if (!player.isSpectator()) {
            openers++;
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!player.isSpectator()) {
            openers = Math.max(0, openers - 1);
        }
        if (level != null && !level.isClientSide && openers == 0 && scavenge && emptyNow()) {
            vanish();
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
        return new CrateMenu(id, inv, this);
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        boolean loot = tryLoadLootTable(tag);
        if (!loot) {
            ContainerHelper.loadAllItems(tag, items);
        }
        eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
        // crates from before this version: the ones that came with loot (or an event) are scavenge crates too
        scavenge = tag.getBoolean("Scavenge") || loot || eventId != null;
        under = tag.contains("Under") ? tag.getCompound("Under") : null;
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
        tag.putBoolean("Scavenge", scavenge);
        if (under != null) {
            tag.put("Under", under);
        }
    }
}
