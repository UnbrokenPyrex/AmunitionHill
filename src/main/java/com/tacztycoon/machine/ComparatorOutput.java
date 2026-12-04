package com.tacztycoon.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.function.IntSupplier;

/** Watches a block's comparator level and tells neighbouring comparators when it changes (checked twice a second). */
public final class ComparatorOutput {
    private int last = -1;

    /** @return true if the level changed and comparators next to {@code pos} were told. */
    public boolean tick(Level level, BlockPos pos, Block block, IntSupplier signal) {
        if ((level.getGameTime() + pos.asLong()) % 10L != 0L) {
            return false;
        }
        int now = signal.getAsInt();
        if (now == last) {
            return false;
        }
        last = now;
        level.updateNeighbourForOutputSignal(pos, block);
        return true;
    }

    public static int of(IItemHandler handler) {
        return ItemHandlerHelper.calcRedstoneFromInventory(handler);
    }

    /** Like {@link #of(IItemHandler)} for a range of slots. */
    public static int of(IItemHandler handler, int from, int to) {
        float fill = 0.0F;
        boolean any = false;
        int slots = 0;
        for (int i = from; i < Math.min(to, handler.getSlots()); i++) {
            slots++;
            var stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                fill += (float) stack.getCount() / Math.min(handler.getSlotLimit(i), stack.getMaxStackSize());
                any = true;
            }
        }
        if (slots == 0) {
            return 0;
        }
        return (int) Math.floor(fill / slots * 14.0F) + (any ? 1 : 0);
    }
}
