package com.tacztycoon.orders;

import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Licenses;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.economy.Ranks;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Delivery orders: traders ask each player for a quantity of something by a deadline, for a bonus on top of the
 * normal sale price. Anything the player sells (Arms Dealer, Shipping Crate, handing in at the Order Board) counts.
 */
public class Orders extends SavedData {
    private static final String NAME = "tacztycoon_orders";
    public static final int CLIENTS = 12;

    private final Map<UUID, List<Order>> byPlayer = new HashMap<>();
    private long lastDay = -1;

    public static Orders get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Orders::load, Orders::new, NAME);
    }

    public static long today(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public static int slots(MinecraftServer server, UUID player) {
        return TycoonConfig.COMMON.ordersPerPlayer.get() + 2 * Bank.get(server).perk(player, Licenses.CONTRACTOR);
    }

    public List<Order> orders(UUID player) {
        return byPlayer.computeIfAbsent(player, k -> new ArrayList<>());
    }

    /** Drops expired orders (telling the player if online) and tops the list up to the player's number of slots. */
    public List<Order> refresh(MinecraftServer server, UUID player) {
        List<Order> list = orders(player);
        long day = today(server);
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        for (Iterator<Order> it = list.iterator(); it.hasNext(); ) {
            Order o = it.next();
            if (o.due < day) {
                it.remove();
                setDirty();
                if (online != null) {
                    online.sendSystemMessage(Component.translatable("message.tacztycoon.order_expired", o.title()).withStyle(ChatFormatting.RED));
                }
            }
        }
        int want = slots(server, player);
        int tries = 0;
        while (list.size() < want && tries++ < 40) {
            Order o = generate(server, player, list);
            if (o == null) {
                break;
            }
            list.add(o);
            setDirty();
            if (online != null) {
                online.sendSystemMessage(Component.translatable("message.tacztycoon.order_new", o.client(), o.title(), Money.format(o.reward), o.due - day)
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        return list;
    }

    @Nullable
    private Order generate(MinecraftServer server, UUID player, List<Order> current) {
        int rank = Ranks.rankFor(Bank.get(server).account(player).lifetime);
        List<OrderRegistry.Template> pool = new ArrayList<>();
        int total = 0;
        for (OrderRegistry.Template t : OrderRegistry.INSTANCE.templates()) {
            if (t.rank() > rank || current.stream().anyMatch(o -> o.item == t.item() && java.util.Objects.equals(o.nbt, t.nbt()))) {
                continue;
            }
            ItemStack probe = probe(t.item(), t.nbt());
            if (!TaczCompat.isAvailable(probe) || PriceTable.server().unitCents(probe) <= 0) {
                continue;
            }
            pool.add(t);
            total += t.weight();
        }
        if (pool.isEmpty()) {
            return null;
        }
        RandomSource rnd = server.overworld().getRandom();
        int pick = rnd.nextInt(total);
        OrderRegistry.Template t = pool.get(0);
        for (OrderRegistry.Template c : pool) {
            pick -= c.weight();
            if (pick < 0) {
                t = c;
                break;
            }
        }
        Order o = new Order();
        o.item = t.item();
        o.nbt = t.nbt() == null ? null : t.nbt().copy();
        o.amount = t.min() + rnd.nextInt(t.max() - t.min() + 1);
        long unit = PriceTable.server().unitCents(probe(o.item, o.nbt));
        double mult = (0.6D + rnd.nextDouble() * 0.5D) * TycoonConfig.COMMON.orderRewardMultiplier.get();
        o.reward = Math.max(100L, Math.round(unit * o.amount * mult / 100.0D) * 100L);
        o.due = today(server) + 2 + rnd.nextInt(3);
        o.client = rnd.nextInt(CLIENTS);
        o.id = rnd.nextInt(1_000_000);
        return o;
    }

    public static ItemStack probe(Item item, @Nullable CompoundTag nbt) {
        ItemStack s = new ItemStack(item);
        if (nbt != null) {
            s.setTag(nbt.copy());
        }
        return s;
    }

    /**
     * Counts a sold stack towards the owner's orders. Pays and replaces finished orders. Returns how many of the items
     * went to orders.
     */
    public int deliver(MinecraftServer server, UUID owner, ItemStack sold) {
        List<Order> list = byPlayer.get(owner);
        if (list == null || list.isEmpty() || sold.isEmpty()) {
            return 0;
        }
        int left = sold.getCount();
        int used = 0;
        long day = today(server);
        boolean finished = false;
        for (Iterator<Order> it = list.iterator(); it.hasNext() && left > 0; ) {
            Order o = it.next();
            if (o.due < day || !o.matches(sold)) {
                continue;
            }
            int n = Math.min(left, o.amount - o.delivered);
            o.delivered += n;
            left -= n;
            used += n;
            setDirty();
            if (o.delivered >= o.amount) {
                it.remove();
                complete(server, owner, o);
                finished = true;
            }
        }
        if (finished) {
            refresh(server, owner);
        }
        return used;
    }

    private void complete(MinecraftServer server, UUID owner, Order o) {
        Bank bank = Bank.get(server);
        bank.deposit(owner, o.reward, true);
        com.tacztycoon.economy.IncomeLog.record(server, owner, com.tacztycoon.economy.IncomeLog.Source.ORDERS, o.reward);
        Bank.Account a = bank.account(owner);
        a.ordersDone++;
        bank.setDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p != null) {
            p.sendSystemMessage(Component.translatable("message.tacztycoon.order_done", o.title(), o.client(), Money.format(o.reward))
                    .withStyle(ChatFormatting.GOLD));
            p.level().playSound(null, p.blockPosition(), ModSounds.ORDER_COMPLETE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            TycoonTrigger.fire(p, "order", a.ordersDone);
            EconomyService.sync(p);
        }
    }

    /** Replaces every order nothing has been delivered to yet (the Order Board's "new orders" button). */
    public void reroll(MinecraftServer server, UUID player) {
        orders(player).removeIf(o -> o.delivered == 0);
        setDirty();
        refresh(server, player);
    }

    /** Testing: replaces the player's orders with one for {@code amount} of {@code item}. */
    public Order force(MinecraftServer server, UUID player, Item item, int amount) {
        List<Order> list = orders(player);
        list.clear();
        Order o = new Order();
        o.item = item;
        o.amount = amount;
        o.reward = Math.max(100L, PriceTable.server().unitCents(new ItemStack(item)) * amount);
        o.due = today(server) + 3;
        o.client = 0;
        list.add(o);
        setDirty();
        return o;
    }

    /** Once per in-game day: expire and refill everyone's orders. */
    public void tick(MinecraftServer server) {
        long day = today(server);
        if (day == lastDay) {
            return;
        }
        lastDay = day;
        for (UUID id : new ArrayList<>(byPlayer.keySet())) {
            refresh(server, id);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            refresh(server, p.getUUID());
        }
    }

    public static Orders load(CompoundTag tag) {
        Orders data = new Orders();
        ListTag players = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag pt = players.getCompound(i);
            if (!pt.hasUUID("Id")) {
                continue;
            }
            List<Order> list = new ArrayList<>();
            for (Tag t : pt.getList("Orders", Tag.TAG_COMPOUND)) {
                Order o = Order.read((CompoundTag) t);
                if (o != null) {
                    list.add(o);
                }
            }
            data.byPlayer.put(pt.getUUID("Id"), list);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag players = new ListTag();
        byPlayer.forEach((id, list) -> {
            CompoundTag pt = new CompoundTag();
            pt.putUUID("Id", id);
            ListTag orders = new ListTag();
            list.forEach(o -> orders.add(o.write()));
            pt.put("Orders", orders);
            players.add(pt);
        });
        tag.put("Players", players);
        return tag;
    }

    public static final class Order {
        public Item item = Items.AIR;
        @Nullable
        public CompoundTag nbt;
        public int amount;
        public int delivered;
        public long reward;
        public long due;
        public int client;
        public int id;

        public boolean matches(ItemStack stack) {
            return stack.is(item) && (nbt == null || NbtUtils.compareNbt(nbt, stack.getTag(), true));
        }

        public ItemStack icon() {
            return probe(item, nbt);
        }

        public Component title() {
            return Component.translatable("message.tacztycoon.order_title", amount, TaczCompat.chatName(icon()));
        }

        public Component client() {
            return Component.translatable("order.tacztycoon.client." + Math.floorMod(client, CLIENTS));
        }

        CompoundTag write() {
            CompoundTag t = new CompoundTag();
            t.putString("Item", String.valueOf(ForgeRegistries.ITEMS.getKey(item)));
            if (nbt != null) {
                t.put("Nbt", nbt);
            }
            t.putInt("Amount", amount);
            t.putInt("Delivered", delivered);
            t.putLong("Reward", reward);
            t.putLong("Due", due);
            t.putInt("Client", client);
            t.putInt("Id", id);
            return t;
        }

        @Nullable
        static Order read(CompoundTag t) {
            ResourceLocation id = ResourceLocation.tryParse(t.getString("Item"));
            Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
            if (item == null || item == Items.AIR) {
                return null;
            }
            Order o = new Order();
            o.item = item;
            o.nbt = t.contains("Nbt") ? t.getCompound("Nbt") : null;
            o.amount = t.getInt("Amount");
            o.delivered = t.getInt("Delivered");
            o.reward = t.getLong("Reward");
            o.due = t.getLong("Due");
            o.client = t.getInt("Client");
            o.id = t.getInt("Id");
            return o;
        }
    }
}
