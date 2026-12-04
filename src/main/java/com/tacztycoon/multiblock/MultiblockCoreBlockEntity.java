package com.tacztycoon.multiblock;

import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * A formed multiblock: a machine of its base type with more speed, parallel crafts and a 2M FE buffer, that remembers
 * the blocks it was built from so it can turn back into them when any part is broken.
 */
public class MultiblockCoreBlockEntity extends MachineBlockEntity {
    /** Offset from the core -> the block that stood there before forming. */
    private final Map<BlockPos, BlockState> originals = new HashMap<>();
    private boolean disassembling;

    public MultiblockCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MULTIBLOCK_CORE.get(), pos, state, MultiblockType.CAPACITY, MultiblockType.MAX_RECEIVE);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MultiblockCoreBlockEntity be) {
        MachineBlockEntity.serverTick(level, pos, state, be);
    }

    public MultiblockType multiblock() {
        return getBlockState().getBlock() instanceof MultiblockCoreBlock b ? b.multiblock() : MultiblockType.INDUSTRIAL_FOUNDRY;
    }

    @Override
    public int parallel() {
        return multiblock().parallel;
    }

    @Override
    public float speedBonus() {
        return multiblock().speed;
    }

    @Override
    public double energyFactor() {
        return multiblock().energy;
    }

    @Override
    protected boolean readPower(Level level) {
        for (BlockPos offset : BlockPos.betweenClosed(-1, -1, -1, 1, 1, 1)) {
            if (level.hasNeighborSignal(worldPosition.offset(offset))) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void comparatorChanged(Level level) {
        for (BlockPos offset : BlockPos.betweenClosed(-1, -1, -1, 1, 1, 1)) {
            if (!offset.equals(BlockPos.ZERO)) {
                BlockPos at = worldPosition.offset(offset);
                level.updateNeighbourForOutputSignal(at, level.getBlockState(at).getBlock());
            }
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent runSound() {
        return com.tacztycoon.registry.ModSounds.MULTIBLOCK_RUN.get();
    }

    public boolean disassembling() {
        return disassembling;
    }

    void remember(BlockPos offset, BlockState state) {
        originals.put(offset.immutable(), state);
        setChanged();
    }

    public BlockState original(BlockPos offset) {
        return originals.getOrDefault(offset, Blocks.AIR.defaultBlockState());
    }

    /**
     * Turns the structure back into the blocks it was made of. The block at {@code broken} is the one being removed
     * (its original drops as an item); the base machine gets back the core's items and energy.
     */
    public void disassemble(BlockPos broken) {
        if (disassembling || level == null || level.isClientSide) {
            return;
        }
        disassembling = true;
        Level lvl = level;
        BlockPos core = worldPosition;
        // the base machine's inventory and energy go back into it (or onto the floor if the core itself was destroyed)
        CompoundTag saved = new CompoundTag();
        saved.put("Items", items().serializeNBT());
        int energyLeft = energy().getEnergyStored();
        for (Map.Entry<BlockPos, BlockState> e : originals.entrySet()) {
            BlockPos pos = core.offset(e.getKey());
            if (pos.equals(broken) || pos.equals(core)) {
                continue;
            }
            if (lvl.getBlockState(pos).getBlock() instanceof MultiblockPartBlock) {
                lvl.setBlock(pos, e.getValue(), Block.UPDATE_ALL);
            }
        }
        BlockState base = original(BlockPos.ZERO);
        if (!broken.equals(core)) {
            for (int i = 0; i < items().getSlots(); i++) {
                items().setStackInSlot(i, ItemStack.EMPTY);
            }
            lvl.setBlock(core, base, Block.UPDATE_ALL);
            if (lvl.getBlockEntity(core) instanceof MachineBlockEntity machine) {
                machine.items().deserializeNBT(saved.getCompound("Items"));
                machine.energy().setEnergy(Math.min(energyLeft, machine.energy().getMaxEnergyStored()));
                machine.setChanged();
            }
            BlockState lost = original(broken.subtract(core));
            if (!lost.isAir()) {
                Block.popResource(lvl, broken, new ItemStack(lost.getBlock()));
            }
        } else if (!base.isAir()) {
            // the middle was blown up: its machine drops as an item (the core's contents drop with it)
            Block.popResource(lvl, core, new ItemStack(base.getBlock()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, BlockState> e : originals.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.put("Pos", NbtUtils.writeBlockPos(e.getKey()));
            t.put("State", NbtUtils.writeBlockState(e.getValue()));
            list.add(t);
        }
        tag.put("Originals", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        originals.clear();
        HolderGetter<Block> blocks = level != null ? level.holderLookup(Registries.BLOCK)
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup();
        for (Tag t : tag.getList("Originals", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            originals.put(NbtUtils.readBlockPos(c.getCompound("Pos")), NbtUtils.readBlockState(blocks, c.getCompound("State")));
        }
    }
}
