package com.tacztycoon.tablet;

import com.tacztycoon.bench.GunsmithBenchBlockEntity;
import com.tacztycoon.block.ShippingCrateBlockEntity;
import com.tacztycoon.drafting.DraftingTableBlockEntity;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.Companies;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.IncomeLog;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import com.tacztycoon.machine.GeneratorBlockEntity;
import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.multiblock.MultiblockCoreBlockEntity;
import com.tacztycoon.multiblock.MultiblockStructure;
import com.tacztycoon.orders.Orders;
import com.tacztycoon.recipe.DraftingRecipe;
import com.tacztycoon.turret.SentryTurretBlockEntity;
import com.tacztycoon.turret.TurretAmmo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Builds what the Tycoon Tablet shows: account and income (overview), owned machines, delivery orders. */
public final class TabletData {
    public static final int OVERVIEW = 0;
    public static final int MACHINES = 1;
    public static final int ORDERS = 2;

    private TabletData() {
    }

    public static CompoundTag build(ServerPlayer player, int tab) {
        CompoundTag out = new CompoundTag();
        out.putInt("Tab", tab);
        out.putLong("Day", Orders.today(player.server));
        out.putLong("DayTime", player.server.overworld().getDayTime());
        switch (tab) {
            case MACHINES -> machines(player, out);
            case ORDERS -> orders(player, out);
            default -> overview(player, out);
        }
        return out;
    }

    // ------------------------------------------------------------------ overview

    private static void overview(ServerPlayer player, CompoundTag out) {
        MinecraftServer server = player.server;
        UUID id = player.getUUID();
        Bank.Account a = Bank.get(server).account(id);
        int rank = Ranks.rankFor(a.lifetime);
        out.putLong("Balance", a.balance);
        out.putLong("Lifetime", a.lifetime);
        out.putInt("Rank", rank);
        out.putLong("RankFloor", rank == 0 ? 0L : Ranks.nextThresholdCents(rank - 1));
        out.putLong("NextRank", Ranks.nextThresholdCents(rank));
        out.putDouble("SaleMultiplier", EconomyService.saleMultiplier(a));
        out.putInt("Prestige", a.prestige);
        out.putInt("OrdersDone", a.ordersDone);
        Companies.Company c = Companies.get(server).of(id);
        if (c != null) {
            out.putString("Company", c.name);
            out.putLong("CompanyBalance", c.balance);
            out.putInt("CompanyShare", c.share);
        }
        IncomeLog log = IncomeLog.get(server);
        long hour = IncomeLog.hourNow(server);
        long day = IncomeLog.dayNow(server);
        out.put("Hours", new LongArrayTag(log.lastHours(id, hour)));
        out.put("Today", new LongArrayTag(log.day(id, day)));
        long[] week = new long[7];
        for (int i = 0; i < 7; i++) {
            long[] d = log.day(id, day - (6 - i));
            for (long v : d) {
                week[i] += v;
            }
        }
        out.put("Week", new LongArrayTag(week));
        int total = 0;
        int busy = 0;
        int problems = 0;
        for (Entry e : entries(player)) {
            total++;
            if (TabletStates.busy(e.state)) {
                busy++;
            }
            if (TabletStates.problem(e.state)) {
                problems++;
            }
        }
        out.putInt("Machines", total);
        out.putInt("Busy", busy);
        out.putInt("Problems", problems);
    }

    // ------------------------------------------------------------------ machines

    public record Entry(GlobalPos pos, ItemStack icon, Component name, int state, int energy, int progress, Component detail, boolean turret,
                        ItemStack extra) {
        CompoundTag write() {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", pos.dimension().location().toString());
            t.putLong("Pos", pos.pos().asLong());
            t.put("Icon", icon.save(new CompoundTag()));
            t.putString("Name", Component.Serializer.toJson(name));
            t.putInt("State", state);
            t.putInt("Energy", energy);
            t.putInt("Progress", progress);
            t.putString("Detail", Component.Serializer.toJson(detail));
            t.putBoolean("Turret", turret);
            if (!extra.isEmpty()) {
                t.put("Extra", extra.save(new CompoundTag()));
            }
            return t;
        }
    }

    private static void machines(ServerPlayer player, CompoundTag out) {
        List<Entry> list = entries(player);
        list.sort(Comparator.comparingInt((Entry e) -> TabletStates.problem(e.state) ? 0 : TabletStates.busy(e.state) ? 1
                        : e.state == TabletStates.UNLOADED ? 3 : 2)
                .thenComparing(e -> e.name.getString()));
        ListTag tags = new ListTag();
        for (Entry e : list) {
            tags.add(e.write());
        }
        out.put("List", tags);
    }

    /** Status of every block the player owns (pruning ones that are gone). */
    public static List<Entry> entries(ServerPlayer player) {
        MachineIndex index = MachineIndex.get(player.server);
        List<Entry> out = new ArrayList<>();
        for (GlobalPos g : index.of(player.getUUID())) {
            ServerLevel level = player.server.getLevel(g.dimension());
            if (level == null) {
                continue;
            }
            Entry e = status(level, g, index);
            if (e == null) {
                index.remove(g);
            } else {
                out.add(e);
            }
        }
        return out;
    }

    /** One block's status, or null if it is no longer a Tycoon block. */
    @Nullable
    public static Entry status(ServerLevel level, GlobalPos g, MachineIndex index) {
        BlockPos pos = g.pos();
        if (!level.isLoaded(pos)) {
            net.minecraft.resources.ResourceLocation kind = index.kind(g);
            net.minecraft.world.level.block.Block block = kind == null ? null : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(kind);
            ItemStack icon = block instanceof com.tacztycoon.multiblock.MultiblockCoreBlock core
                    ? new ItemStack(MultiblockStructure.coreItem(core.multiblock()))
                    : block == null || block.asItem() == Items.AIR ? new ItemStack(Items.BARRIER) : new ItemStack(block.asItem());
            Component name = block == null ? Component.translatable("gui.tacztycoon.tablet.unloaded_name") : block.getName();
            return new Entry(g, icon, name, TabletStates.UNLOADED, -1, -1, Component.translatable("gui.tacztycoon.tablet.unloaded"), false,
                    ItemStack.EMPTY);
        }
        BlockState state = level.getBlockState(pos);
        if (!MachineIndex.tracked(state)) {
            return null;
        }
        index.noteKind(g, net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock()));
        boolean ticking = level.shouldTickBlocksAt(pos);
        BlockEntity be = level.getBlockEntity(pos);
        ItemStack icon = new ItemStack(state.getBlock().asItem());
        Component name = state.getBlock().getName();
        int st = TabletStates.IDLE;
        int energy = -1;
        int progress = -1;
        Component detail = Component.empty();
        boolean turret = false;
        ItemStack extra = ItemStack.EMPTY;
        if (be instanceof MachineBlockEntity m) {
            if (m instanceof MultiblockCoreBlockEntity core) {
                icon = new ItemStack(MultiblockStructure.coreItem(core.multiblock()));
            }
            energy = permille(m.energy().getEnergyStored(), m.energy().getMaxEnergyStored());
            st = switch (m.status()) {
                case MachineBlockEntity.STATUS_WORKING -> TabletStates.WORKING;
                case MachineBlockEntity.STATUS_SELECT -> TabletStates.CHOOSE;
                case MachineBlockEntity.STATUS_NO_POWER -> TabletStates.NO_POWER;
                case MachineBlockEntity.STATUS_BLOCKED -> TabletStates.BLOCKED;
                case MachineBlockEntity.STATUS_REDSTONE -> TabletStates.REDSTONE;
                default -> TabletStates.IDLE;
            };
            if (st == TabletStates.WORKING) {
                progress = m.progressPermille();
                detail = m.lastBatch() > 1
                        ? Component.translatable("gui.tacztycoon.tablet.batch", m.lastBatch(), m.lastEnergyPerTick())
                        : Component.translatable("gui.tacztycoon.tablet.fe_t", m.lastEnergyPerTick());
            }
        } else if (be instanceof GeneratorBlockEntity gen) {
            energy = permille(gen.energyStorage().getEnergyStored(), gen.energyStorage().getMaxEnergyStored());
            if (gen.burnPermille() > 0) {
                st = TabletStates.WORKING;
                progress = gen.burnPermille();
                detail = Component.translatable("gui.tacztycoon.tablet.burning");
            } else {
                st = gen.hasFuel() ? TabletStates.IDLE : TabletStates.NO_FUEL;
            }
        } else if (be instanceof SentryTurretBlockEntity t) {
            turret = true;
            energy = permille(t.energy().getEnergyStored(), SentryTurretBlockEntity.CAPACITY);
            st = switch (t.status()) {
                case SentryTurretBlockEntity.STATUS_ENGAGING -> TabletStates.ENGAGING;
                case SentryTurretBlockEntity.STATUS_NO_GUN -> TabletStates.NO_GUN;
                case SentryTurretBlockEntity.STATUS_NO_AMMO -> TabletStates.NO_AMMO;
                case SentryTurretBlockEntity.STATUS_NO_POWER -> TabletStates.NO_POWER;
                case SentryTurretBlockEntity.STATUS_REDSTONE -> TabletStates.REDSTONE;
                case SentryTurretBlockEntity.STATUS_RELOADING -> TabletStates.RELOADING;
                default -> TabletStates.IDLE;
            };
            ItemStack gun = t.items().getStackInSlot(SentryTurretBlockEntity.GUN);
            int rounds = TurretAmmo.count(t.items(), SentryTurretBlockEntity.AMMO_START, SentryTurretBlockEntity.SLOTS, TurretAmmo.ammoFor(gun));
            detail = Component.translatable("gui.tacztycoon.tablet.turret", t.kills(), Math.min(rounds, 99999));
        } else if (be instanceof GunsmithBenchBlockEntity bench) {
            boolean full = true;
            for (int i = 0; i < bench.output().getSlots(); i++) {
                if (bench.output().getStackInSlot(i).isEmpty()) {
                    full = false;
                }
            }
            st = full ? TabletStates.BLOCKED : bench.autoPending() ? TabletStates.WORKING : TabletStates.IDLE;
        } else if (be instanceof DraftingTableBlockEntity table) {
            DraftingRecipe job = table.recipe();
            if (job == null) {
                detail = Component.translatable("gui.tacztycoon.tablet.no_job");
            } else {
                boolean room = false;
                for (int i = 0; i < table.outputs().getSlots(); i++) {
                    ItemStack s = table.outputs().getStackInSlot(i);
                    if (s.isEmpty() || (ItemStack.isSameItemSameTags(s, job.result()) && s.getCount() < s.getMaxStackSize())) {
                        room = true;
                    }
                }
                st = !room ? TabletStates.BLOCKED : DraftingTableBlockEntity.affords(job, table.inputs()) ? TabletStates.WORKING
                        : TabletStates.NEEDS_INPUT;
                detail = Component.translatable("gui.tacztycoon.tablet.job", table.made());
                extra = job.result().copy();
            }
        } else if (be instanceof ShippingCrateBlockEntity crate) {
            detail = Component.translatable("gui.tacztycoon.tablet.crate", Money.format(crate.totalPaid()));
        }
        if (icon.isEmpty() || icon.is(Items.AIR)) {
            icon = new ItemStack(Items.BARRIER);
        }
        if (!ticking) {
            st = TabletStates.UNLOADED;
            detail = Component.translatable("gui.tacztycoon.tablet.not_ticking");
        }
        return new Entry(g, icon, name, st, energy, progress, detail, turret, extra);
    }

    private static int permille(int value, int max) {
        return max <= 0 ? -1 : (int) Math.min(1000L, value * 1000L / max);
    }

    // ------------------------------------------------------------------ orders

    private static void orders(ServerPlayer player, CompoundTag out) {
        MinecraftServer server = player.server;
        List<Orders.Order> list = Orders.get(server).refresh(server, player.getUUID());
        long day = Orders.today(server);
        ListTag tags = new ListTag();
        for (Orders.Order o : list) {
            CompoundTag t = new CompoundTag();
            t.put("Icon", o.icon().save(new CompoundTag()));
            t.putInt("Amount", o.amount);
            t.putInt("Delivered", o.delivered);
            t.putLong("Reward", o.reward);
            t.putLong("DaysLeft", o.due - day);
            t.putString("Client", Component.Serializer.toJson(o.client()));
            tags.add(t);
        }
        out.put("List", tags);
        out.putInt("Done", Bank.get(server).account(player.getUUID()).ordersDone);
        out.putInt("Slots", Orders.slots(server, player.getUUID()));
    }
}
