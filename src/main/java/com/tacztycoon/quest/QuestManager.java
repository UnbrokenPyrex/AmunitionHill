package com.tacztycoon.quest;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.network.QuestDefsPacket;
import com.tacztycoon.network.QuestProgressPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runs the quest book on the server: works out each player's task progress (inventory, kills, advancements, places,
 * ticked boxes), finishes quests whose tasks are all done, hands out rewards when they are claimed in the book, and keeps
 * every client's copy of the book and of its own progress up to date.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class QuestManager {
    public static final int ACTION_CHECK = 0;
    public static final int ACTION_CLAIM = 1;
    public static final int ACTION_CLAIM_ALL = 2;
    private static final Set<UUID> DIRTY = new HashSet<>();
    private static final Map<UUID, Integer> LAST_SENT = new HashMap<>();

    private QuestManager() {
    }

    public static QuestDefs defs() {
        return QuestRegistry.INSTANCE.defs();
    }

    // ---------------------------------------------------------------------------------------------- state
    public static boolean available(QuestDefs.Quest q, QuestProgress.Player p) {
        for (String n : q.needs()) {
            if (!p.done.contains(n)) {
                return false;
            }
        }
        return true;
    }

    /** How far each task of a quest is (capped at its count). */
    public static int[] taskProgress(ServerPlayer player, QuestDefs.Quest q, QuestProgress.Player p) {
        int[] out = new int[q.tasks().size()];
        for (int i = 0; i < out.length; i++) {
            QuestDefs.Task t = q.tasks().get(i);
            int have = switch (t.type()) {
                case "item" -> countItems(player, t.target());
                case "advancement" -> advancementDone(player, t.target()) ? 1 : 0;
                case "dimension" -> Math.max(p.count(q.id(), i),
                        player.level().dimension().location().toString().equals(t.target()) ? 1 : 0);
                default -> p.count(q.id(), i);
            };
            out[i] = Math.min(have, t.type().equals("advancement") || t.type().equals("dimension") || t.type().equals("check") ? 1 : t.count());
        }
        return out;
    }

    static boolean complete(QuestDefs.Quest q, int[] progress) {
        for (int i = 0; i < progress.length; i++) {
            QuestDefs.Task t = q.tasks().get(i);
            int need = t.type().equals("advancement") || t.type().equals("dimension") || t.type().equals("check") ? 1 : t.count();
            if (progress[i] < need) {
                return false;
            }
        }
        return true;
    }

    private static int countItems(ServerPlayer player, String target) {
        Inventory inv = player.getInventory();
        int n = 0;
        TagKey<Item> tag = target.startsWith("#")
                ? TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(target.substring(1))) : null;
        Item item = tag == null ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(target)) : null;
        for (List<ItemStack> list : List.of(inv.items, inv.armor, inv.offhand)) {
            for (ItemStack s : list) {
                if (!s.isEmpty() && (tag != null ? s.is(tag) : s.is(item))) {
                    n += s.getCount();
                }
            }
        }
        return n;
    }

    private static boolean advancementDone(ServerPlayer player, String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Advancement adv = rl == null ? null : player.server.getAdvancements().getAdvancement(rl);
        return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
    }

    /** Finishes every quest of a player whose tasks are all done (repeatedly, since one can unlock the next). */
    public static void evaluate(ServerPlayer player) {
        QuestDefs defs = defs();
        QuestProgress data = QuestProgress.get(player.server);
        QuestProgress.Player p = data.of(player.getUUID());
        boolean changed = true;
        int guard = 0;
        while (changed && guard++ < 20) {
            changed = false;
            for (QuestDefs.Quest q : defs.quests.values()) {
                if (p.done.contains(q.id()) || !available(q, p)) {
                    continue;
                }
                if (complete(q, taskProgress(player, q, p))) {
                    p.done.add(q.id());
                    data.setDirty();
                    changed = true;
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ORDER_COMPLETE.get(),
                            SoundSource.PLAYERS, 0.8F, 1.2F);
                    TaczTycoon.LOGGER.info("TaCZ Tycoon quests: {} finished {}", player.getGameProfile().getName(), q.id());
                }
            }
        }
        sync(player, false);
    }

    /** Sends the player's progress if anything changed (or always, when forced). */
    public static void sync(ServerPlayer player, boolean force) {
        QuestDefs defs = defs();
        QuestProgress.Player p = QuestProgress.get(player.server).of(player.getUUID());
        Map<String, int[]> live = new LinkedHashMap<>();
        for (QuestDefs.Quest q : defs.quests.values()) {
            if (!p.done.contains(q.id()) && available(q, p) && !q.tasks().isEmpty()) {
                live.put(q.id(), taskProgress(player, q, p));
            }
        }
        QuestProgressPacket pkt = new QuestProgressPacket(new ArrayList<>(p.done), new ArrayList<>(p.claimed), live);
        int hash = pkt.hash();
        Integer last = LAST_SENT.get(player.getUUID());
        if (force || last == null || last != hash) {
            LAST_SENT.put(player.getUUID(), hash);
            TycoonNetwork.sendTo(player, pkt);
        }
    }

    // ---------------------------------------------------------------------------------------------- actions from the book
    public static void action(ServerPlayer player, int action, String questId, int task) {
        QuestDefs defs = defs();
        QuestProgress data = QuestProgress.get(player.server);
        QuestProgress.Player p = data.of(player.getUUID());
        if (action == ACTION_CHECK) {
            QuestDefs.Quest q = defs.quest(questId);
            if (q != null && task >= 0 && task < q.tasks().size() && q.tasks().get(task).type().equals("check") && available(q, p)) {
                p.counts.put(q.id() + "#" + task, 1);
                data.setDirty();
            }
        } else if (action == ACTION_CLAIM) {
            claim(player, defs.quest(questId), p, data);
        } else if (action == ACTION_CLAIM_ALL) {
            for (QuestDefs.Quest q : defs.quests.values()) {
                if (p.done.contains(q.id()) && !p.claimed.contains(q.id())) {
                    claim(player, q, p, data);
                }
            }
        }
        evaluate(player);
    }

    private static void claim(ServerPlayer player, QuestDefs.Quest q, QuestProgress.Player p, QuestProgress data) {
        if (q == null || !p.done.contains(q.id()) || p.claimed.contains(q.id())) {
            return;
        }
        p.claimed.add(q.id());
        data.setDirty();
        for (QuestDefs.Reward r : q.rewards()) {
            switch (r.type()) {
                case "item" -> {
                    Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(r.target()));
                    if (item != null) {
                        int left = r.count();
                        while (left > 0) {
                            int n = Math.min(left, item.getMaxStackSize());
                            ItemStack s = new ItemStack(item, n);
                            if (!player.getInventory().add(s)) {
                                player.drop(s, false);
                            }
                            left -= n;
                        }
                    }
                }
                case "xp" -> player.giveExperienceLevels(r.count());
                case "cash" -> {
                    Bank.get(player.server).deposit(player.getUUID(), Money.toCents(r.count()), true);
                    EconomyService.sync(player);
                }
                default -> {
                }
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SALE.get(), SoundSource.PLAYERS, 0.7F, 1.1F);
        TaczTycoon.LOGGER.info("TaCZ Tycoon quests: {} claimed {}", player.getGameProfile().getName(), q.id());
    }

    // ---------------------------------------------------------------------------------------------- admin
    public static boolean forceComplete(ServerPlayer player, String questId) {
        QuestDefs.Quest q = defs().quest(questId);
        if (q == null) {
            return false;
        }
        QuestProgress data = QuestProgress.get(player.server);
        data.of(player.getUUID()).done.add(q.id());
        data.setDirty();
        evaluate(player);
        return true;
    }

    public static void reset(ServerPlayer player) {
        QuestProgress.get(player.server).reset(player.getUUID());
        sync(player, true);
    }

    // ---------------------------------------------------------------------------------------------- events
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // spread the inventory checks over the second
            if (DIRTY.remove(p.getUUID()) || (tick + (p.getId() & 15)) % 20 == 0) {
                evaluate(p);
            }
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        QuestDefs defs = defs();
        QuestProgress data = QuestProgress.get(player.server);
        QuestProgress.Player p = data.of(player.getUUID());
        for (QuestDefs.Quest q : defs.quests.values()) {
            if (p.done.contains(q.id()) || !available(q, p)) {
                continue;
            }
            for (int i = 0; i < q.tasks().size(); i++) {
                QuestDefs.Task t = q.tasks().get(i);
                if (t.type().equals("kill") && QuestRegistry.entityMatches(t.target(), event.getEntity().getType())) {
                    String key = q.id() + "#" + i;
                    p.counts.put(key, Math.min(t.count(), p.counts.getOrDefault(key, 0) + 1));
                    data.setDirty();
                    DIRTY.add(player.getUUID());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        QuestProgress data = QuestProgress.get(player.server);
        QuestProgress.Player p = data.of(player.getUUID());
        String dim = event.getTo().location().toString();
        for (QuestDefs.Quest q : defs().quests.values()) {
            for (int i = 0; i < q.tasks().size(); i++) {
                QuestDefs.Task t = q.tasks().get(i);
                if (t.type().equals("dimension") && t.target().equals(dim) && available(q, p)) {
                    p.counts.put(q.id() + "#" + i, 1);
                    data.setDirty();
                }
            }
        }
        DIRTY.add(player.getUUID());
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        DIRTY.add(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            TycoonNetwork.sendTo(p, QuestDefsPacket.of(defs()));
            LAST_SENT.remove(p.getUUID());
            DIRTY.add(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        QuestDefsPacket pkt = QuestDefsPacket.of(defs());
        List<ServerPlayer> to = event.getPlayer() != null ? List.of(event.getPlayer()) : event.getPlayerList().getPlayers();
        for (ServerPlayer p : to) {
            TycoonNetwork.sendTo(p, pkt);
            LAST_SENT.remove(p.getUUID());
            DIRTY.add(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        QuestRegistry.INSTANCE.validate(event.getServer());
    }
}
