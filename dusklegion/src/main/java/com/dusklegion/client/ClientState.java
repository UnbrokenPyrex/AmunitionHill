package com.dusklegion.client;

import com.dusklegion.network.EventPacket;
import com.dusklegion.network.LegionPacket;
import com.dusklegion.network.ProfilePacket;
import com.dusklegion.registry.DLSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the client knows: its own profile and legion, which entities are shadows, and the moments the HUD is showing. */
public final class ClientState {
    @Nullable
    public static ProfilePacket profile;
    /** When the last profile arrived (cooldowns count down from it). */
    public static long profileAt;
    /** Per ability-bar slot: when it was last used, and the last refusal. */
    public static final long[] castAt = {-1000L, -1000L, -1000L, -1000L};
    public static int deniedSlot = -1;
    public static long deniedAt = -1000L;
    public static String deniedWhy = "";
    public static int deniedN;

    public static void profile(ProfilePacket m) {
        profile = m;
        profileAt = now();
    }

    /** Ticks until the ability in a slot is ready (0 = ready). */
    public static int coolingLeft(int slot) {
        ProfilePacket p = profile;
        if (p == null || p.cooling() == null || slot >= p.cooling().length) {
            return 0;
        }
        return (int) Math.max(0L, p.cooling()[slot] - (now() - profileAt));
    }

    /** The ability index in a slot, or -1. */
    public static int slotAbility(int slot) {
        ProfilePacket p = profile;
        return p == null || p.slots() == null || slot >= p.slots().length ? -1 : p.slots()[slot];
    }
    public static List<LegionPacket.Entry> legion = new ArrayList<>();
    /** Entity id -> shadow info, for the shadow look. */
    public static final Map<Integer, Shadow> SHADOWS = new HashMap<>();

    public record Shadow(boolean mine, int rank, long seen, int calling) {
    }

    /** The bind in progress: which echo, when it started, how long, at what chance. */
    public static int bindEcho = -1;
    public static long bindStart;
    public static int bindTicks;
    public static float bindChance;
    public static String bindName = "";
    /** The last bind's end: 1 bound, 2 failed, 3 released early, 4 refused; with when, and why. */
    public static int bindResult;
    public static long bindResultAt = -1000L;
    public static String bindResultText = "";

    /** Banner: a level gained, the legion unlocked, a shadow's rank. */
    public static int bannerKind = -1;
    public static long bannerAt = -1000L;
    public static int bannerA;
    public static int bannerB;
    public static String bannerText = "";
    public static long legionVersion;
    /** Open gates near the player (or the one they are in), and when the list came. */
    public static List<com.dusklegion.network.GatesPacket.Entry> gates = new ArrayList<>();
    public static long gatesAt;
    public static float bannerF;

    public static void gates(List<com.dusklegion.network.GatesPacket.Entry> list) {
        gates = new ArrayList<>(list);
        gatesAt = now();
    }

    /** The last thing a shadow said, and when. */
    @Nullable
    public static Component whisper;
    public static long whisperAt = -1000L;

    private ClientState() {
    }

    public static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void legion(List<LegionPacket.Entry> entries) {
        legion = new ArrayList<>(entries);
        legionVersion++;
    }

    public static void shadow(int entity, boolean shadow, boolean mine, int rank, int calling) {
        if (shadow) {
            SHADOWS.put(entity, new Shadow(mine, rank, now(), calling));
        } else {
            SHADOWS.remove(entity);
        }
    }

    @Nullable
    public static Shadow shadowInfo(int entity) {
        return SHADOWS.get(entity);
    }

    public static void event(EventPacket m) {
        Minecraft mc = Minecraft.getInstance();
        long now = now();
        switch (m.kind()) {
            case EventPacket.LEVEL, EventPacket.UNLOCK, EventPacket.RANK -> {
                bannerKind = m.kind();
                bannerAt = now;
                bannerA = m.a();
                bannerB = m.b();
                bannerText = m.text();
                if (m.kind() == EventPacket.UNLOCK) {
                    play(DLSounds.RANK_UP.get(), 0.8F);
                }
            }
            case EventPacket.BIND_START -> {
                bindEcho = m.a();
                bindStart = now;
                bindTicks = Math.max(1, m.b());
                bindChance = m.f();
                bindName = m.text();
            }
            case EventPacket.BIND_DONE -> {
                bindEcho = -1;
                bindResult = 1;
                bindResultAt = now;
                bindResultText = m.text();
                play(DLSounds.BIND_SUCCESS.get(), 1.0F);
            }
            case EventPacket.BIND_FAIL -> {
                bindEcho = -1;
                bindResult = m.b() == 1 ? 3 : 2;
                bindResultAt = now;
                bindResultText = m.text();
            }
            case EventPacket.CAST -> {
                if (m.b() >= 0 && m.b() < castAt.length) {
                    castAt[m.b()] = now;
                }
            }
            case EventPacket.CAST_DENIED -> {
                deniedSlot = m.a();
                deniedAt = now;
                deniedWhy = m.text();
                deniedN = m.b();
                play(DLSounds.UI_CLICK.get(), 0.5F);
            }
            case EventPacket.ABILITY -> {
                bannerKind = m.kind();
                bannerAt = now;
                bannerA = m.a();
                bannerB = 0;
                bannerText = "";
                play(DLSounds.RANK_UP.get(), 1.2F);
            }
            case EventPacket.GATE_OPEN, EventPacket.GATE_ENTER, EventPacket.GATE_CLEAR -> {
                bannerKind = m.kind();
                bannerAt = now;
                bannerA = m.a();
                bannerB = m.b();
                bannerF = m.f();
                bannerText = m.text();
                play(m.kind() == EventPacket.GATE_CLEAR ? DLSounds.RANK_UP.get() : DLSounds.SUMMON.get(), m.kind() == EventPacket.GATE_OPEN ? 0.6F : 0.8F);
            }
            case EventPacket.WHISPER -> {
                if (com.dusklegion.config.DLConfig.CLIENT.whispers.get()) {
                    String[] parts = m.text().split("\u0001");
                    Object[] args = new Object[parts.length - 1];
                    for (int i = 1; i < parts.length; i++) {
                        args[i - 1] = parts[i].startsWith("#") ? Component.translatable(parts[i].substring(1)) : parts[i];
                    }
                    whisper = Component.translatable(parts[0], args);
                    whisperAt = now;
                }
            }
            case EventPacket.DENIED -> {
                bindEcho = -1;
                bindResult = 4;
                bindResultAt = now;
                bindResultText = m.text();
                bannerB = m.b();
            }
            default -> {
            }
        }
        if (mc.player == null) {
            return;
        }
    }

    private static void play(net.minecraft.sounds.SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.45F));
    }

    public static void clear() {
        SHADOWS.clear();
        gates = new ArrayList<>();
        profile = null;
        legion = new ArrayList<>();
        bindEcho = -1;
    }
}
