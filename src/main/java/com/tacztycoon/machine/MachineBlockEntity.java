package com.tacztycoon.machine;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.recipe.MachineRecipe;
import com.tacztycoon.recipe.ModRecipes;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Recipe machine: FE powered, upgradeable, automation friendly. */
public class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 200_000;
    public static final int MAX_RECEIVE = 4_000;
    public static final int UPGRADE_SLOTS = 2;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_WORKING = 1;
    public static final int STATUS_SELECT = 2;
    public static final int STATUS_NO_POWER = 3;
    public static final int STATUS_BLOCKED = 4;
    public static final int STATUS_REDSTONE = 5;

    private static final Map<RecipeManager, Map<MachineType, Set<Item>>> VALID_INPUTS = new WeakHashMap<>();
    private static final Map<RecipeManager, Map<MachineType, List<MachineRecipe>>> RECIPES = new WeakHashMap<>();

    private final MachineType type;
    private final ItemStackHandler items;
    private TycoonEnergyStorage energy; // set in the constructor (bigger for multiblocks)
    private final IItemHandler automation = new AutomationHandler();
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> automation);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> this.energy);

    private float progress;
    private int recipeTime = 1;
    private int status;
    private int lastEnergyPerTick;
    @Nullable
    private ResourceLocation selected;
    @Nullable
    private MachineRecipe current;
    private boolean inputsChanged = true;
    private int lastBatch;
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    private boolean powered;
    private final ComparatorOutput comparator = new ComparatorOutput();
    private int soundCooldown;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> recipeTime <= 0 ? 0 : (int) Math.min(1000, progress * 1000 / recipeTime);
                case 1 -> energy.getEnergyStored() & 0x7FFF;
                case 2 -> energy.getEnergyStored() >> 15;
                case 3 -> status;
                case 4 -> Math.min(Short.MAX_VALUE, lastEnergyPerTick);
                case 5 -> Math.min(Short.MAX_VALUE, energy.getMaxEnergyStored() / 1000);
                case 6 -> Math.min(Short.MAX_VALUE, lastBatch);
                case 7 -> redstone.ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public static final int DATA_COUNT = 8;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.MACHINE.get(), pos, state, CAPACITY, MAX_RECEIVE);
    }

    /** For bigger machines built on this one (the multiblocks): their own block entity type and energy buffer. */
    protected MachineBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> beType, BlockPos pos, BlockState state,
                                 int capacity, int maxReceive) {
        super(beType, pos, state);
        this.type = state.getBlock() instanceof MachineBlock mb && mb.machineType() != null ? mb.machineType() : MachineType.ARMS_FOUNDRY;
        this.energy = new TycoonEnergyStorage(capacity, maxReceive, 0, this::setChanged);
        this.items = new ItemStackHandler(type.inputs() + 1 + UPGRADE_SLOTS) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                if (slot < type.inputs() || slot >= upgradeStart()) {
                    inputsChanged = true;
                }
            }

            @Override
            public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
                if (slot == outputSlot()) {
                    return false;
                }
                if (slot >= upgradeStart()) {
                    return isUpgrade(stack);
                }
                return true;
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot >= upgradeStart() ? 4 : 64;
            }
        };
    }

    public MachineType type() {
        return type;
    }

    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    public int outputSlot() {
        return type.inputs();
    }

    public int upgradeStart() {
        return type.inputs() + 1;
    }

    @Nullable
    public ResourceLocation selected() {
        return selected;
    }

    public void setSelected(@Nullable ResourceLocation id) {
        this.selected = id;
        this.inputsChanged = true;
        this.progress = 0;
        setChanged();
    }

    public static boolean isUpgrade(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && TaczTycoon.MODID.equals(id.getNamespace())
                && (id.getPath().equals("overclock_chip") || id.getPath().equals("efficiency_chip"));
    }

    private int countUpgrade(String path) {
        int n = 0;
        for (int i = upgradeStart(); i < upgradeStart() + UPGRADE_SLOTS; i++) {
            ItemStack s = items.getStackInSlot(i);
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
            if (!s.isEmpty() && id != null && id.getPath().equals(path) && TaczTycoon.MODID.equals(id.getNamespace())) {
                n += s.getCount();
            }
        }
        return n;
    }

    public float speed() {
        return (1.0F + 0.5F * countUpgrade("overclock_chip")) * speedBonus();
    }

    /** Multiblocks: how many crafts run side by side. */
    public int parallel() {
        return 1;
    }

    /** Multiblocks: speed on top of overclock chips. */
    public float speedBonus() {
        return 1.0F;
    }

    /** Multiblocks: energy per craft, as a share of a single machine's. */
    public double energyFactor() {
        return 1.0D;
    }

    public TycoonEnergyStorage energy() {
        return energy;
    }

    public RedstoneMode redstone() {
        return redstone;
    }

    /** One of the STATUS_ constants. */
    public int status() {
        return status;
    }

    /** Progress of the current craft, 0-1000. */
    public int progressPermille() {
        return data.get(0);
    }

    /** Crafts running side by side last tick (multiblocks). */
    public int lastBatch() {
        return lastBatch;
    }

    public int lastEnergyPerTick() {
        return lastEnergyPerTick;
    }

    public void cycleRedstone() {
        redstone = redstone.next();
        setChanged();
    }

    /** Whether a redstone signal reaches the machine (multiblocks: any of their 27 blocks). */
    protected boolean readPower(Level level) {
        return level.hasNeighborSignal(worldPosition);
    }

    /** Comparator level: how full the inputs and the output are. */
    public int comparatorSignal() {
        return ComparatorOutput.of(items, 0, type.inputs() + 1);
    }

    /** Called when the comparator level changed (multiblocks also tell the comparators at their other blocks). */
    protected void comparatorChanged(Level level) {
    }

    protected net.minecraft.sounds.SoundEvent runSound() {
        return com.tacztycoon.registry.ModSounds.MACHINE_RUN.get();
    }

    /** How many crafts of this recipe the inputs and the output slot allow right now (up to {@link #parallel()}). */
    private int batch(MachineRecipe recipe) {
        int n = parallel();
        if (n <= 1) {
            return 1;
        }
        MachineRecipe.Group[] groups = recipe.assign(inputStacks());
        if (groups == null) {
            return 1;
        }
        for (int i = 0; i < groups.length; i++) {
            MachineRecipe.Input in = recipe.inputs().get(i);
            if (in.consume()) {
                n = Math.min(n, groups[i].total / Math.max(1, in.count()));
            }
        }
        ItemStack result = recipe.result();
        ItemStack out = items.getStackInSlot(outputSlot());
        int room = out.isEmpty() ? result.getMaxStackSize() : out.getMaxStackSize() - out.getCount();
        n = Math.min(n, room / Math.max(1, result.getCount()));
        return Math.max(1, n);
    }

    public int energyPerTick(MachineRecipe recipe) {
        int oc = countUpgrade("overclock_chip");
        int eff = countUpgrade("efficiency_chip");
        double mult = (1.0D + 0.4D * oc) * Math.max(0.2D, 1.0D - 0.15D * eff);
        return (int) Math.ceil(recipe.energyPerTick() * mult);
    }

    public List<ItemStack> inputStacks() {
        List<ItemStack> list = new ArrayList<>(type.inputs());
        for (int i = 0; i < type.inputs(); i++) {
            list.add(items.getStackInSlot(i));
        }
        return list;
    }

    // ------------------------------------------------------------------ recipes

    /** Recipes changed (data reload, pruning, or a new list from the server): forget cached lookups. */
    public static void clearCaches() {
        synchronized (VALID_INPUTS) {
            VALID_INPUTS.clear();
        }
        synchronized (RECIPES) {
            RECIPES.clear();
        }
    }

    public static List<MachineRecipe> recipesFor(RecipeManager manager, MachineType type) {
        Map<MachineType, List<MachineRecipe>> byType;
        synchronized (RECIPES) {
            byType = RECIPES.computeIfAbsent(manager, m -> new java.util.EnumMap<>(MachineType.class));
        }
        synchronized (byType) {
            return byType.computeIfAbsent(type, t -> {
                List<MachineRecipe> list = new ArrayList<>();
                for (MachineRecipe r : manager.getAllRecipesFor(ModRecipes.MACHINE_TYPE.get())) {
                    if (r.machine() == t) {
                        list.add(r);
                    }
                }
                list.sort((a, b) -> a.getId().toString().compareTo(b.getId().toString()));
                return List.copyOf(list);
            });
        }
    }

    public static List<MachineRecipe> candidates(RecipeManager manager, MachineType type, List<ItemStack> stacks) {
        boolean empty = stacks.stream().allMatch(ItemStack::isEmpty);
        if (empty) {
            return Collections.emptyList();
        }
        List<MachineRecipe> out = new ArrayList<>();
        for (MachineRecipe r : recipesFor(manager, type)) {
            if (r.matches(stacks)) {
                out.add(r);
            }
        }
        return out;
    }

    public static boolean isValidInput(RecipeManager manager, MachineType type, ItemStack stack) {
        Map<MachineType, Set<Item>> byType;
        synchronized (VALID_INPUTS) {
            byType = VALID_INPUTS.computeIfAbsent(manager, m -> new HashMap<>());
        }
        Set<Item> valid = byType.computeIfAbsent(type, t -> {
            Set<Item> set = new HashSet<>();
            for (MachineRecipe r : recipesFor(manager, t)) {
                for (MachineRecipe.Input in : r.inputs()) {
                    Ingredient ing = in.ingredient();
                    for (ItemStack s : ing.getItems()) {
                        set.add(s.getItem());
                    }
                }
            }
            return set;
        });
        return valid.contains(stack.getItem());
    }

    @Nullable
    private MachineRecipe findRecipe(Level level) {
        List<ItemStack> stacks = inputStacks();
        if (!inputsChanged && current != null) {
            return current.matches(stacks) ? current : null;
        }
        if (!inputsChanged) {
            return null;
        }
        inputsChanged = false;
        List<MachineRecipe> found = candidates(level.getRecipeManager(), type, stacks);
        current = null;
        if (selected != null) {
            for (MachineRecipe r : found) {
                if (r.getId().equals(selected)) {
                    current = r;
                }
            }
        }
        if (current == null && found.size() == 1) {
            current = found.get(0);
        }
        status = current == null && found.size() > 1 ? STATUS_SELECT : STATUS_IDLE;
        return current;
    }

    private boolean canOutput(ItemStack result) {
        ItemStack out = items.getStackInSlot(outputSlot());
        if (out.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameTags(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity be) {
        be.tick(level, pos, state);
    }

    private void tick(Level level, BlockPos pos, BlockState state) {
        if ((level.getGameTime() + pos.asLong()) % 5L == 0L) {
            powered = readPower(level);
        }
        if (comparator.tick(level, pos, state.getBlock(), this::comparatorSignal)) {
            comparatorChanged(level);
        }
        MachineRecipe recipe = findRecipe(level);
        boolean active = false;
        if (!redstone.allows(powered)) {
            status = STATUS_REDSTONE;
            lastEnergyPerTick = 0;
        } else if (recipe == null) {
            progress = 0;
            if (status != STATUS_SELECT) {
                status = STATUS_IDLE;
            }
            lastEnergyPerTick = 0;
        } else if (!canOutput(recipe.result())) {
            status = STATUS_BLOCKED;
        } else {
            int batch = batch(recipe);
            int cost = (int) Math.ceil(energyPerTick(recipe) * batch * energyFactor());
            lastEnergyPerTick = cost;
            lastBatch = batch;
            recipeTime = recipe.time();
            if (energy.getEnergyStored() < cost) {
                status = STATUS_NO_POWER;
            } else {
                energy.consume(cost);
                progress += speed();
                status = STATUS_WORKING;
                active = true;
                if (progress >= recipe.time()) {
                    for (int i = 0; i < batch; i++) {
                        if (i > 0 && !(recipe.matches(inputStacks()) && canOutput(recipe.result()))) {
                            break;
                        }
                        craft(recipe);
                    }
                    progress = 0;
                }
            }
        }
        if (active && --soundCooldown <= 0) {
            soundCooldown = 50 + level.getRandom().nextInt(20);
            level.playSound(null, pos, runSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.35F,
                    0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        if (state.hasProperty(MachineBlock.LIT) && state.getValue(MachineBlock.LIT) != active) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    private void craft(MachineRecipe recipe) {
        MachineRecipe.Group[] groups = recipe.assign(inputStacks());
        if (groups == null) {
            return;
        }
        ItemStack made = recipe.assemble(inputStacks());
        for (int i = 0; i < groups.length; i++) {
            MachineRecipe.Input in = recipe.inputs().get(i);
            if (!in.consume()) {
                continue;
            }
            int left = in.count();
            for (int slot : groups[i].slots) {
                if (left <= 0) {
                    break;
                }
                ItemStack s = items.getStackInSlot(slot);
                int take = Math.min(left, s.getCount());
                ItemStack remainder = s.getCraftingRemainingItem();
                items.extractItem(slot, take, false);
                left -= take;
                if (!remainder.isEmpty() && items.getStackInSlot(slot).isEmpty()) {
                    items.setStackInSlot(slot, remainder.copy());
                }
            }
        }
        ItemStack out = items.getStackInSlot(outputSlot());
        if (out.isEmpty()) {
            items.setStackInSlot(outputSlot(), made);
        } else {
            ItemStack grown = out.copy();
            grown.grow(made.getCount());
            items.setStackInSlot(outputSlot(), grown);
        }
        inputsChanged = true;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MachineMenu(containerId, inventory, this, data, selected);
    }

    public void writeOpenData(FriendlyByteBuf buf) {
        buf.writeBlockPos(worldPosition);
        buf.writeBoolean(selected != null);
        if (selected != null) {
            buf.writeResourceLocation(selected);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                Block.popResource(level, pos, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    // ------------------------------------------------------------------ capabilities & save

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemCap.cast();
        }
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCap = LazyOptional.of(() -> automation);
        energyCap = LazyOptional.of(() -> energy);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putFloat("Progress", progress);
        tag.putByte("Redstone", (byte) redstone.ordinal());
        if (selected != null) {
            tag.putString("Selected", selected.toString());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            CompoundTag saved = tag.getCompound("Items").copy();
            int want = type.inputs() + 1 + UPGRADE_SLOTS;
            int had = saved.getInt("Size");
            if (had > 1 + UPGRADE_SLOTS && had != want) {
                // saved when this machine had fewer (or more) input slots: its output and upgrades sit after the inputs
                int oldInputs = had - 1 - UPGRADE_SLOTS;
                net.minecraft.nbt.ListTag list = saved.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
                for (int i = list.size() - 1; i >= 0; i--) {
                    CompoundTag st = list.getCompound(i);
                    int slot = st.getInt("Slot");
                    if (slot >= oldInputs) {
                        st.putInt("Slot", slot - oldInputs + type.inputs());
                    } else if (slot >= type.inputs()) {
                        list.remove(i);
                    }
                }
                saved.putInt("Size", want);
            }
            items.deserializeNBT(saved);
        }
        energy.setEnergy(tag.getInt("Energy"));
        progress = tag.getFloat("Progress");
        redstone = RedstoneMode.byId(tag.getByte("Redstone"));
        selected = tag.contains("Selected") ? ResourceLocation.tryParse(tag.getString("Selected")) : null;
        inputsChanged = true;
    }

    /** What hoppers, funnels and pipes see: inputs can be inserted, only the output can be extracted. */
    private final class AutomationHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot >= type.inputs() || stack.isEmpty() || level == null) {
                return stack;
            }
            if (!isValidInput(level.getRecipeManager(), type, stack)) {
                return stack;
            }
            // keep one item type per slot so pooled matching stays tidy
            ItemStack here = items.getStackInSlot(slot);
            if (here.isEmpty()) {
                for (int j = 0; j < type.inputs(); j++) {
                    if (j != slot && ItemStack.isSameItemSameTags(items.getStackInSlot(j), stack)
                            && items.getStackInSlot(j).getCount() < items.getStackInSlot(j).getMaxStackSize()) {
                        return stack;
                    }
                }
            }
            return items.insertItem(slot, stack, simulate);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != outputSlot()) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot < type.inputs() && level != null && isValidInput(level.getRecipeManager(), type, stack);
        }
    }
}
