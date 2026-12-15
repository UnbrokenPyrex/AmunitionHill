package com.tacztycoon.client.quest;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.QuestActionPacket;
import com.tacztycoon.network.QuestProgressPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.quest.QuestDefs;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The client's copy of the quest book and of its progress; the U key; quest-complete toasts. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class QuestClient {
    public static final KeyMapping OPEN = new KeyMapping("key.tacztycoon.quests", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.tacztycoon");

    private static QuestDefs defs = QuestDefs.EMPTY;
    private static final Set<String> done = new HashSet<>();
    private static final Set<String> claimed = new HashSet<>();
    private static final Map<String, int[]> progress = new HashMap<>();
    private static boolean seenProgress;
    /** Quests finished since the last look, for the book's burst effect. */
    static final Map<String, Long> justFinished = new java.util.LinkedHashMap<>();

    private QuestClient() {
    }

    public enum State { LOCKED, AVAILABLE, IN_PROGRESS, CLAIMABLE, DONE }

    public static QuestDefs defs() {
        return defs;
    }

    public static void setDefs(QuestDefs d) {
        defs = d;
    }

    public static void setProgress(QuestProgressPacket p) {
        Set<String> before = new HashSet<>(done);
        done.clear();
        done.addAll(p.done());
        claimed.clear();
        claimed.addAll(p.claimed());
        progress.clear();
        progress.putAll(p.progress());
        if (seenProgress) {
            for (String id : p.done()) {
                if (!before.contains(id)) {
                    QuestDefs.Quest q = defs.quest(id);
                    if (q != null) {
                        Minecraft.getInstance().getToasts().addToast(new QuestToast(q));
                        justFinished.put(id, net.minecraft.Util.getMillis());
                    }
                }
            }
        }
        seenProgress = true;
    }

    public static boolean isDone(String id) {
        return done.contains(id);
    }

    public static boolean isClaimed(String id) {
        return claimed.contains(id);
    }

    public static int[] progress(String id) {
        return progress.get(id);
    }

    public static State state(QuestDefs.Quest q) {
        if (done.contains(q.id())) {
            return claimed.contains(q.id()) || q.rewards().isEmpty() ? State.DONE : State.CLAIMABLE;
        }
        for (String n : q.needs()) {
            if (!done.contains(n)) {
                return State.LOCKED;
            }
        }
        int[] p = progress.get(q.id());
        if (p != null) {
            for (int v : p) {
                if (v > 0) {
                    return State.IN_PROGRESS;
                }
            }
        }
        return State.AVAILABLE;
    }

    /** 0..1 how far a quest is. */
    public static float fraction(QuestDefs.Quest q) {
        if (done.contains(q.id())) {
            return 1.0F;
        }
        int[] p = progress.get(q.id());
        if (p == null || q.tasks().isEmpty()) {
            return 0.0F;
        }
        float sum = 0;
        for (int i = 0; i < q.tasks().size() && i < p.length; i++) {
            sum += Math.min(1.0F, p[i] / (float) need(q.tasks().get(i)));
        }
        return sum / q.tasks().size();
    }

    public static int need(QuestDefs.Task t) {
        return t.type().equals("advancement") || t.type().equals("dimension") || t.type().equals("check") ? 1 : t.count();
    }

    public static int claimableCount(QuestDefs.Chapter c) {
        int n = 0;
        for (QuestDefs.Quest q : c == null ? defs.quests.values() : c.quests()) {
            if (state(q) == State.CLAIMABLE) {
                n++;
            }
        }
        return n;
    }

    public static int doneCount(QuestDefs.Chapter c) {
        int n = 0;
        for (QuestDefs.Quest q : c == null ? defs.quests.values() : c.quests()) {
            if (done.contains(q.id())) {
                n++;
            }
        }
        return n;
    }

    /** The stack to show for an item id or #tag (a tag cycles through its items once a second). */
    public static ItemStack stack(String id, int count) {
        if (id == null || id.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (id.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(id.substring(1));
            if (tag == null) {
                return new ItemStack(Items.BARRIER);
            }
            List<Item> items = new ArrayList<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag))
                    .forEach(h -> items.add(h.value()));
            if (items.isEmpty()) {
                return new ItemStack(Items.BARRIER);
            }
            int i = (int) ((System.currentTimeMillis() / 1000L) % items.size());
            return new ItemStack(items.get(i), Math.max(1, Math.min(count, 64)));
        }
        String nbt = null;
        int brace = id.indexOf('{');
        if (brace > 0) {
            nbt = id.substring(brace);
            id = id.substring(0, brace);
        }
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id));
        ItemStack stack = new ItemStack(item == null ? Items.BARRIER : item, Math.max(1, Math.min(count, 64)));
        if (nbt != null) {
            try {
                stack.setTag(net.minecraft.nbt.TagParser.parseTag(nbt));
            } catch (Exception ignored) {
                // a bad tag just shows the plain item
            }
        }
        return stack;
    }

    public static void check(QuestDefs.Quest q, int task) {
        TycoonNetwork.sendToServer(new QuestActionPacket(com.tacztycoon.quest.QuestManager.ACTION_CHECK, q.id(), task));
        click();
    }

    public static void claim(QuestDefs.Quest q) {
        TycoonNetwork.sendToServer(new QuestActionPacket(com.tacztycoon.quest.QuestManager.ACTION_CLAIM, q.id(), 0));
    }

    public static void claimAll() {
        TycoonNetwork.sendToServer(new QuestActionPacket(com.tacztycoon.quest.QuestManager.ACTION_CLAIM_ALL, "", 0));
    }

    public static String tracked() {
        return TycoonConfig.CLIENT.trackedQuest.get();
    }

    public static void track(String id) {
        TycoonConfig.CLIENT.trackedQuest.set(id == null ? "" : id);
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        while (OPEN.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                QuestBookScreen.open();
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        defs = QuestDefs.EMPTY;
        done.clear();
        claimed.clear();
        progress.clear();
        seenProgress = false;
        justFinished.clear();
    }

    @Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        private Keys() {
        }

        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(OPEN);
            event.register(com.tacztycoon.client.nightops.NightOpsClient.NVG_KEY);
            event.register(com.tacztycoon.client.combat.CombatHud.PING_KEY);
        }
    }
}
