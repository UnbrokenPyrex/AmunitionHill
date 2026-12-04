package com.tacztycoon.drafting;

import com.tacztycoon.machine.ComparatorOutput;
import com.tacztycoon.machine.RedstoneMode;
import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.recipe.MachineRecipe;
import com.tacztycoon.recipe.ModRecipes;
import com.tacztycoon.registry.ModBlockEntities;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/**
 * The Drafting Table's automatic job: a blueprint picked in the screen (right-click a row) is drawn on its own,
 * every two seconds, from materials piped into its input buffer; finished blueprints wait in the output buffer.
 */
public class DraftingTableBlockEntity extends BlockEntity {
    public static final int INPUTS = 6;
    public static final int OUTPUTS = 4;
    public static final int TIME = 40;

    private final ItemStackHandler inputs = new ItemStackHandler(INPUTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler outputs = new ItemStackHandler(OUTPUTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return false;
        }
    };
    @Nullable
    private ResourceLocation job;
    @Nullable
    private DraftingRecipe cached;
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    private int progress;
    private int made;
    private final ComparatorOutput comparator = new ComparatorOutput();
    private final IItemHandler automation = new Automation();
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> automation);

    public DraftingTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRAFTING_TABLE.get(), pos, state);
    }

    public ItemStackHandler inputs() {
        return inputs;
    }

    public ItemStackHandler outputs() {
        return outputs;
    }

    @Nullable
    public ResourceLocation job() {
        return job;
    }

    public void setJob(@Nullable ResourceLocation id) {
        this.job = id;
        this.cached = null;
        this.progress = 0;
        setChanged();
    }

    public RedstoneMode redstone() {
        return redstone;
    }

    public void setRedstone(RedstoneMode mode) {
        this.redstone = mode;
        setChanged();
    }

    public int made() {
        return made;
    }

    public int comparatorSignal() {
        return ComparatorOutput.of(outputs);
    }

    @Nullable
    public DraftingRecipe recipe() {
        if (job == null || level == null) {
            return null;
        }
        if (cached == null || !cached.getId().equals(job)) {
            cached = level.getRecipeManager().byKey(job).filter(r -> r instanceof DraftingRecipe).map(r -> (DraftingRecipe) r).orElse(null);
        }
        return cached;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DraftingTableBlockEntity be) {
        be.comparator.tick(level, pos, state.getBlock(), be::comparatorSignal);
        DraftingRecipe recipe = be.recipe();
        if (recipe == null || !be.redstone.allows(level.hasNeighborSignal(pos))) {
            return;
        }
        if (++be.progress < TIME) {
            return;
        }
        be.progress = 0;
        if (!affords(recipe, be.inputs) || !hasRoom(be.outputs, recipe.result())) {
            return;
        }
        be.consume(recipe);
        insertOutput(be.outputs, recipe.result().copy());
        be.made++;
        be.setChanged();
        level.playSound(null, pos, ModSounds.DRAFTING.get(), SoundSource.BLOCKS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    private static boolean hasRoom(ItemStackHandler out, ItemStack stack) {
        int left = stack.getCount();
        for (int i = 0; i < out.getSlots() && left > 0; i++) {
            ItemStack here = out.getStackInSlot(i);
            if (here.isEmpty()) {
                left -= stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameTags(here, stack)) {
                left -= here.getMaxStackSize() - here.getCount();
            }
        }
        return left <= 0;
    }

    private static void insertOutput(ItemStackHandler out, ItemStack stack) {
        for (int i = 0; i < out.getSlots() && !stack.isEmpty(); i++) {
            ItemStack here = out.getStackInSlot(i);
            if (here.isEmpty()) {
                out.setStackInSlot(i, stack.copy());
                stack.setCount(0);
                return;
            }
            if (ItemStack.isSameItemSameTags(here, stack) && here.getCount() < here.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), here.getMaxStackSize() - here.getCount());
                out.setStackInSlot(i, here.copyWithCount(here.getCount() + move));
                stack.shrink(move);
            }
        }
    }

    /** True if the buffer holds every input (each stack counts towards one input only). */
    public static boolean affords(DraftingRecipe recipe, IItemHandler items) {
        int[] left = new int[items.getSlots()];
        for (int i = 0; i < left.length; i++) {
            left[i] = items.getStackInSlot(i).getCount();
        }
        for (MachineRecipe.Input in : recipe.inputs()) {
            int need = in.count();
            for (int i = 0; i < left.length && need > 0; i++) {
                ItemStack s = items.getStackInSlot(i);
                if (left[i] > 0 && !s.isEmpty() && in.ingredient().test(s)) {
                    int take = Math.min(need, left[i]);
                    left[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) {
                return false;
            }
        }
        return true;
    }

    private void consume(DraftingRecipe recipe) {
        for (MachineRecipe.Input in : recipe.inputs()) {
            if (!in.consume()) {
                continue;
            }
            int need = in.count();
            for (int i = 0; i < inputs.getSlots() && need > 0; i++) {
                ItemStack s = inputs.getStackInSlot(i);
                if (!s.isEmpty() && in.ingredient().test(s)) {
                    int take = Math.min(need, s.getCount());
                    ItemStack remainder = s.hasCraftingRemainingItem() ? s.getCraftingRemainingItem().copyWithCount(take) : ItemStack.EMPTY;
                    inputs.extractItem(i, take, false);
                    need -= take;
                    if (!remainder.isEmpty()) {
                        insertOutput(outputs, remainder);
                        if (!remainder.isEmpty() && level != null) {
                            Block.popResource(level, worldPosition.above(), remainder);
                        }
                    }
                }
            }
        }
    }

    /** Can this item go into the input buffer? (Anything the job uses; with no job, anything a blueprint needs.) */
    public boolean accepts(ItemStack stack) {
        DraftingRecipe recipe = recipe();
        if (recipe != null) {
            for (MachineRecipe.Input in : recipe.inputs()) {
                if (in.ingredient().test(stack)) {
                    return true;
                }
            }
            return false;
        }
        if (level == null) {
            return false;
        }
        return allInputs(level).contains(stack.getItem());
    }

    private static Set<net.minecraft.world.item.Item> ALL_INPUTS;
    private static Object allInputsKey;

    private static synchronized Set<net.minecraft.world.item.Item> allInputs(Level level) {
        Object key = level.getRecipeManager();
        if (ALL_INPUTS == null || allInputsKey != key) {
            Set<net.minecraft.world.item.Item> set = new HashSet<>();
            for (DraftingRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.DRAFTING_TYPE.get())) {
                for (MachineRecipe.Input in : r.inputs()) {
                    Ingredient ing = in.ingredient();
                    for (ItemStack s : ing.getItems()) {
                        set.add(s.getItem());
                    }
                }
            }
            ALL_INPUTS = set;
            allInputsKey = key;
        }
        return ALL_INPUTS;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (ItemStackHandler h : new ItemStackHandler[]{inputs, outputs}) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!h.getStackInSlot(i).isEmpty()) {
                    Block.popResource(level, pos, h.getStackInSlot(i).copy());
                    h.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCap = LazyOptional.of(() -> automation);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inputs", inputs.serializeNBT());
        tag.put("Outputs", outputs.serializeNBT());
        if (job != null) {
            tag.putString("Job", job.toString());
        }
        tag.putByte("Redstone", (byte) redstone.ordinal());
        tag.putInt("Progress", progress);
        tag.putInt("Made", made);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inputs")) {
            inputs.deserializeNBT(tag.getCompound("Inputs"));
        }
        if (tag.contains("Outputs")) {
            outputs.deserializeNBT(tag.getCompound("Outputs"));
        }
        job = tag.contains("Job") ? ResourceLocation.tryParse(tag.getString("Job")) : null;
        cached = null;
        redstone = RedstoneMode.byId(tag.getByte("Redstone"));
        progress = tag.getInt("Progress");
        made = tag.getInt("Made");
    }

    /** Hoppers and pipes: slots 0-5 take materials, slots 6-9 give finished blueprints. */
    private final class Automation implements IItemHandler {
        @Override
        public int getSlots() {
            return INPUTS + OUTPUTS;
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < INPUTS ? inputs.getStackInSlot(slot) : outputs.getStackInSlot(slot - INPUTS);
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot >= INPUTS || stack.isEmpty() || !accepts(stack)) {
                return stack;
            }
            return inputs.insertItem(slot, stack, simulate);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < INPUTS) {
                return ItemStack.EMPTY;
            }
            return outputs.extractItem(slot - INPUTS, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot < INPUTS && accepts(stack);
        }
    }
}
