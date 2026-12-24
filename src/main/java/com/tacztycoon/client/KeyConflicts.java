package com.tacztycoon.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * On start, key bindings that are on all the time (Essential's emote wheel, menu and chat peek, say) are moved off the
 * keys they share with the keys that matter in a fight: vanilla's, TaCZ's, this mod's and Dusk Legion's. Each is moved to
 * the first free key, once (the names moved are kept in config/tacztycoon-keys-moved.txt): a player who puts one back
 * keeps it there. The moves are logged and told in chat on the first join after.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class KeyConflicts {
    /** Where a moved binding goes: the first of these that nothing else uses. */
    private static final String[] FREE = {"key.keyboard.o", "key.keyboard.l", "key.keyboard.k", "key.keyboard.semicolon",
            "key.keyboard.apostrophe", "key.keyboard.backslash", "key.keyboard.f7", "key.keyboard.f8", "key.keyboard.f9",
            "key.keyboard.f10", "key.keyboard.f12", "key.keyboard.insert", "key.keyboard.home", "key.keyboard.page.up",
            "key.keyboard.page.down", "key.keyboard.end", "key.keyboard.delete", "key.keyboard.right.alt",
            "key.keyboard.right.control", "key.keyboard.keypad.0", "key.keyboard.keypad.1", "key.keyboard.keypad.2",
            "key.keyboard.keypad.3", "key.keyboard.keypad.4", "key.keyboard.keypad.5", "key.keyboard.keypad.6",
            "key.keyboard.keypad.7", "key.keyboard.keypad.8", "key.keyboard.keypad.9"};

    private static boolean done;
    private static final List<Component> told = new ArrayList<>();

    private KeyConflicts() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return;
        }
        done = true;
        try {
            if (TycoonConfig.CLIENT.fixKeyConflicts.get()) {
                fix(mc.options);
            }
        } catch (RuntimeException e) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not sort out the key bindings: {}", e.toString());
        }
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        if (told.isEmpty() || event.getPlayer() == null) {
            return;
        }
        event.getPlayer().displayClientMessage(Component.translatable("message.tacztycoon.keys_moved").withStyle(ChatFormatting.GOLD), false);
        for (Component c : told) {
            event.getPlayer().displayClientMessage(c, false);
        }
        told.clear();
    }

    private static void fix(Options options) {
        Set<KeyMapping> core = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Field f : Options.class.getFields()) {
            try {
                Object v = f.get(options);
                if (v instanceof KeyMapping k) {
                    core.add(k);
                } else if (v instanceof KeyMapping[] ks && ks != options.keyMappings) {
                    Collections.addAll(core, ks); // the hotbar slots (not the list of every binding)
                }
            } catch (IllegalAccessException ignored) {
                // not a key
            }
        }
        for (KeyMapping k : options.keyMappings) {
            String n = k.getName();
            if (n.startsWith("key.tacz.") || n.startsWith("key.tacztycoon.") || n.startsWith("key.dusklegion.")) {
                core.add(k);
            }
        }
        List<? extends String> movable = TycoonConfig.CLIENT.movableKeys.get();
        Path file = FMLPaths.CONFIGDIR.get().resolve("tacztycoon-keys-moved.txt");
        Set<String> moved = new LinkedHashSet<>();
        try {
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (!line.isBlank() && !line.startsWith("#")) {
                        moved.add(line.trim());
                    }
                }
            }
        } catch (IOException e) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not read {}: {}", file, e.toString());
        }
        int changed = 0;
        for (KeyMapping k : options.keyMappings) {
            if (core.contains(k) || k.isUnbound() || moved.contains(k.getName()) || !listed(k.getName(), movable)) {
                continue;
            }
            KeyMapping clash = null;
            for (KeyMapping c : core) {
                if (c != k && !c.isUnbound() && c.getKey().equals(k.getKey()) && c.getKeyModifier() == k.getKeyModifier()
                        && (c.getKeyConflictContext().conflicts(k.getKeyConflictContext())
                        || k.getKeyConflictContext().conflicts(c.getKeyConflictContext()))) {
                    clash = c;
                    break;
                }
            }
            if (clash == null) {
                continue;
            }
            InputConstants.Key to = free(options);
            Component was = k.getTranslatedKeyMessage();
            k.setKeyModifierAndCode(KeyModifier.NONE, to == null ? InputConstants.UNKNOWN : to);
            moved.add(k.getName());
            changed++;
            TaczTycoon.LOGGER.info("TaCZ Tycoon: key conflict sorted: {} moved from {} to {} (it shared the key with {})", k.getName(),
                    was.getString(), to == null ? "none" : to.getName(), clash.getName());
            told.add(Component.translatable("message.tacztycoon.key_moved", Component.translatable(k.getName()), was,
                    k.getTranslatedKeyMessage(), Component.translatable(clash.getName())).withStyle(ChatFormatting.GRAY));
        }
        if (changed > 0) {
            KeyMapping.resetMapping();
            options.save();
            try {
                List<String> out = new ArrayList<>();
                out.add("# Key bindings TaCZ Tycoon has moved off a key they shared with a vanilla, TaCZ, Tycoon or Dusk Legion key.");
                out.add("# Each is moved only once; take a name off this list to let it be moved again.");
                out.addAll(moved);
                Files.write(file, out, StandardCharsets.UTF_8);
            } catch (IOException e) {
                TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not write {}: {}", file, e.toString());
            }
        } else {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: no key conflicts to sort out");
        }
    }

    private static boolean listed(String name, List<? extends String> movable) {
        for (String m : movable) {
            if (!m.isEmpty() && name.startsWith(m)) {
                return true;
            }
        }
        return false;
    }

    /** The first key in {@link #FREE} that no binding uses (with or without a modifier). */
    private static InputConstants.Key free(Options options) {
        for (String name : FREE) {
            InputConstants.Key key;
            try {
                key = InputConstants.getKey(name);
            } catch (IllegalArgumentException e) {
                continue;
            }
            boolean used = false;
            for (KeyMapping k : options.keyMappings) {
                if (k.getKey().equals(key)) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return key;
            }
        }
        return null;
    }
}
