package com.tacztycoon.tablet;

import com.tacztycoon.bench.GunsmithBenchBlock;
import com.tacztycoon.block.ShippingCrateBlock;
import com.tacztycoon.drafting.DraftingTableBlock;
import com.tacztycoon.machine.MachineBlock;
import com.tacztycoon.turret.SentryTurretBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who owns which Tycoon block (machines, multiblocks, generators, benches, Drafting Tables, turrets, Shipping Crates):
 * set when a player places one, or claimed by the first player to open an unowned one. The Tycoon Tablet lists a
 * player's blocks from here; entries whose block is gone are dropped when the tablet looks at them.
 */
public class MachineIndex extends SavedData {
    private static final String NAME = "tacztycoon_machines";
    public static final int MAX_PER_PLAYER = 512;

    private final Map<GlobalPos, UUID> owners = new HashMap<>();
    private final Map<UUID, Set<GlobalPos>> byOwner = new HashMap<>();
    /** Last block seen at each position, to name machines in unloaded chunks. */
    private final Map<GlobalPos, ResourceLocation> kinds = new HashMap<>();

    public static MachineIndex get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(MachineIndex::load, MachineIndex::new, NAME);
    }

    /** Blocks the tablet follows. Multiblock parts are not (their core is). */
    public static boolean tracked(BlockState state) {
        var b = state.getBlock();
        return b instanceof MachineBlock || b instanceof GunsmithBenchBlock || b instanceof DraftingTableBlock
                || b instanceof SentryTurretBlock || b instanceof ShippingCrateBlock;
    }

    @Nullable
    public UUID owner(Level level, BlockPos pos) {
        return owners.get(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public void set(Level level, BlockPos pos, UUID owner) {
        GlobalPos g = GlobalPos.of(level.dimension(), pos.immutable());
        UUID old = owners.put(g, owner);
        if (old != null && !old.equals(owner)) {
            Set<GlobalPos> s = byOwner.get(old);
            if (s != null) {
                s.remove(g);
            }
        }
        Set<GlobalPos> mine = byOwner.computeIfAbsent(owner, k -> new LinkedHashSet<>());
        if (mine.size() < MAX_PER_PLAYER || mine.contains(g)) {
            mine.add(g);
        }
        setDirty();
    }

    /** Claims an unowned block. Returns true if the player now owns it. */
    public boolean claim(Level level, BlockPos pos, UUID player) {
        UUID now = owner(level, pos);
        if (now == null) {
            set(level, pos, player);
            return true;
        }
        return now.equals(player);
    }

    public void noteKind(GlobalPos g, ResourceLocation block) {
        if (owners.containsKey(g) && !block.equals(kinds.get(g))) {
            kinds.put(g, block);
            setDirty();
        }
    }

    @Nullable
    public ResourceLocation kind(GlobalPos g) {
        return kinds.get(g);
    }

    public void remove(GlobalPos g) {
        kinds.remove(g);
        UUID old = owners.remove(g);
        if (old != null) {
            Set<GlobalPos> s = byOwner.get(old);
            if (s != null) {
                s.remove(g);
            }
            setDirty();
        }
    }

    public List<GlobalPos> of(UUID owner) {
        Set<GlobalPos> s = byOwner.get(owner);
        return s == null ? List.of() : new ArrayList<>(s);
    }

    public static MachineIndex load(CompoundTag tag) {
        MachineIndex idx = new MachineIndex();
        for (Tag t : tag.getList("Machines", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("Dim"));
            if (dim == null || !c.hasUUID("Owner")) {
                continue;
            }
            GlobalPos g = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(c.getLong("Pos")));
            UUID owner = c.getUUID("Owner");
            idx.owners.put(g, owner);
            ResourceLocation kind = ResourceLocation.tryParse(c.getString("Block"));
            if (kind != null && !c.getString("Block").isEmpty()) {
                idx.kinds.put(g, kind);
            }
            idx.byOwner.computeIfAbsent(owner, k -> new LinkedHashSet<>()).add(g);
        }
        return idx;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        owners.forEach((g, owner) -> {
            CompoundTag c = new CompoundTag();
            c.putString("Dim", g.dimension().location().toString());
            c.putLong("Pos", g.pos().asLong());
            c.putUUID("Owner", owner);
            ResourceLocation kind = kinds.get(g);
            if (kind != null) {
                c.putString("Block", kind.toString());
            }
            list.add(c);
        });
        tag.put("Machines", list);
        return tag;
    }
}
