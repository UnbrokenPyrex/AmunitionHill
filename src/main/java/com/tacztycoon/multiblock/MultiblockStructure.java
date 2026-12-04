package com.tacztycoon.multiblock;

import com.tacztycoon.machine.MachineBlock;
import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/**
 * The shape every multiblock shares, around a machine in the middle (front = the side you hit with the wrench):
 *
 * <pre>
 *   top layer        middle layer        bottom layer
 *   C C C            C M C               C C C
 *   C P C            M X M               C P C
 *   C C C            C M C               C C C
 * </pre>
 * C = Gunmetal Casing, M = Arms Machinery, P = Power Coil, X = an Arms Foundry, Rifling Lathe, Cartridge Loader or
 * Arms Fabricator (that decides which multiblock it becomes). Hit the middle Arms Machinery of any side with the
 * Gunsmith Wrench. Once formed, the four Arms Machinery blocks are item ports (insert ingredients, pull products) and
 * the two Power Coils take FE.
 */
public final class MultiblockStructure {
    private MultiblockStructure() {
    }

    public enum Slot {
        CASING, MACHINERY, COIL, MACHINE
    }

    public static Slot slotAt(int dx, int dy, int dz) {
        boolean centre = dx == 0 && dz == 0;
        boolean corner = dx != 0 && dz != 0;
        if (dy != 0) {
            return centre ? Slot.COIL : Slot.CASING;
        }
        if (centre) {
            return Slot.MACHINE;
        }
        return corner ? Slot.CASING : Slot.MACHINERY;
    }

    public static Block blockFor(Slot slot) {
        return switch (slot) {
            case CASING -> ModBlocks.GUNMETAL_CASING.get();
            case MACHINERY -> ModBlocks.ARMS_MACHINERY.get();
            case COIL -> ModBlocks.POWER_COIL.get();
            case MACHINE -> ModBlocks.ARMS_FOUNDRY.get();
        };
    }

    public static Item coreItem(MultiblockType type) {
        Block b = ForgeRegistries.BLOCKS.getValue(com.tacztycoon.TaczTycoon.id(type.machine.id()));
        return b == null ? net.minecraft.world.item.Items.AIR : b.asItem();
    }

    public static Block coreBlock(MultiblockType type) {
        return switch (type) {
            case INDUSTRIAL_FOUNDRY -> ModBlocks.INDUSTRIAL_FOUNDRY.get();
            case PRECISION_LATHE -> ModBlocks.PRECISION_LATHE.get();
            case AMMUNITION_PLANT -> ModBlocks.AMMUNITION_PLANT.get();
            case ASSEMBLY_LINE -> ModBlocks.ASSEMBLY_LINE.get();
        };
    }

    /**
     * Tries to form a multiblock: {@code clicked} must be the middle Arms Machinery block of a side, {@code face} the
     * side that was hit (it becomes the machine's front). Returns null on success, otherwise why not.
     */
    @Nullable
    public static Component tryForm(Level level, BlockPos clicked, Direction face) {
        if (face.getAxis().isVertical()) {
            return Component.translatable("message.tacztycoon.multiblock.side");
        }
        BlockPos core = clicked.relative(face.getOpposite());
        BlockState middle = level.getBlockState(core);
        MultiblockType type = middle.getBlock() instanceof MachineBlock mb ? MultiblockType.of(mb.machineType()) : null;
        if (type == null || middle.getBlock() instanceof MultiblockCoreBlock) {
            return Component.translatable("message.tacztycoon.multiblock.no_machine");
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Slot slot = slotAt(dx, dy, dz);
                    if (slot == Slot.MACHINE) {
                        continue;
                    }
                    BlockPos p = core.offset(dx, dy, dz);
                    if (!level.getBlockState(p).is(blockFor(slot))) {
                        return Component.translatable("message.tacztycoon.multiblock.missing",
                                blockFor(slot).getName(), p.getX(), p.getY(), p.getZ());
                    }
                }
            }
        }
        // form: remember every block, move the machine's contents into the core, swap the shell for parts
        MachineBlockEntity old = level.getBlockEntity(core) instanceof MachineBlockEntity m ? m : null;
        CompoundTag items = old != null ? old.items().serializeNBT() : null;
        int energy = old != null ? old.energy().getEnergyStored() : 0;
        if (old != null) {
            for (int i = 0; i < old.items().getSlots(); i++) {
                old.items().setStackInSlot(i, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
        BlockState[][][] was = new BlockState[3][3][3];
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    was[dx + 1][dy + 1][dz + 1] = level.getBlockState(core.offset(dx, dy, dz));
                }
            }
        }
        level.setBlock(core, coreBlock(type).defaultBlockState().setValue(MachineBlock.FACING, face), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(core) instanceof MultiblockCoreBlockEntity be)) {
            return Component.translatable("message.tacztycoon.multiblock.no_machine");
        }
        if (items != null) {
            be.items().deserializeNBT(items);
        }
        be.energy().setEnergy(energy);
        BlockState part = ModBlocks.MULTIBLOCK_PART.get().defaultBlockState();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos off = new BlockPos(dx, dy, dz);
                    be.remember(off, was[dx + 1][dy + 1][dz + 1]);
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = core.offset(off);
                    level.setBlock(p, part, Block.UPDATE_ALL);
                    if (level.getBlockEntity(p) instanceof MultiblockPartBlockEntity pe) {
                        Slot slot = slotAt(dx, dy, dz);
                        pe.setup(core, slot == Slot.MACHINERY ? MultiblockPartBlockEntity.ITEMS
                                : slot == Slot.COIL ? MultiblockPartBlockEntity.ENERGY : MultiblockPartBlockEntity.NONE);
                    }
                }
            }
        }
        be.setChanged();
        // let pipes and cables next to the ports notice them
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = core.offset(dx, dy, dz);
                    level.updateNeighborsAt(p, level.getBlockState(p).getBlock());
                }
            }
        }
        level.playSound(null, core, com.tacztycoon.registry.ModSounds.MULTIBLOCK_FORM.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
        net.minecraft.server.level.ServerPlayer nearest = level instanceof net.minecraft.server.level.ServerLevel sl
                ? (net.minecraft.server.level.ServerPlayer) sl.getNearestPlayer(core.getX() + 0.5, core.getY() + 0.5, core.getZ() + 0.5, 8.0D, false) : null;
        if (nearest != null && level.getBlockState(core).getBlock() instanceof MultiblockCoreBlock mb) {
            com.tacztycoon.advancement.TycoonTrigger.fire(nearest, "multiblock:" + mb.multiblock().name().toLowerCase(java.util.Locale.ROOT));
            com.tacztycoon.advancement.TycoonTrigger.fire(nearest, "multiblock");
        }
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, core.getX() + 0.5, core.getY() + 1.6, core.getZ() + 0.5,
                    30, 1.2, 0.6, 1.2, 0.02);
        }
        return null;
    }

    /** What the wrench says about a formed multiblock. */
    public static Component describe(MultiblockCoreBlockEntity core, int port) {
        MultiblockType t = core.multiblock();
        Component name = core.getDisplayName();
        String portKey = switch (port) {
            case MultiblockPartBlockEntity.ITEMS -> "message.tacztycoon.multiblock.port_items";
            case MultiblockPartBlockEntity.ENERGY -> "message.tacztycoon.multiblock.port_energy";
            default -> "message.tacztycoon.multiblock.port_none";
        };
        return Component.translatable("message.tacztycoon.multiblock.info", name.copy().withStyle(ChatFormatting.GOLD),
                t.parallel, String.format(java.util.Locale.ROOT, "%.0f", t.speed * 100), Math.round(t.energy * 100),
                fe(core.energy().getEnergyStored()), fe(core.energy().getMaxEnergyStored()),
                Component.translatable(portKey).withStyle(ChatFormatting.AQUA));
    }

    static String fe(long v) {
        if (v >= 1_000_000) {
            return String.format(java.util.Locale.ROOT, "%.1fM FE", v / 1_000_000.0);
        }
        if (v >= 10_000) {
            return String.format(java.util.Locale.ROOT, "%.1fk FE", v / 1000.0);
        }
        return v + " FE";
    }
}
