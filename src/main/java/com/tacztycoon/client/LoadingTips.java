package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A tip at the bottom of loading, connecting and death screens. Tips are lang keys tip.tacztycoon.0, .1, ... and (for a
 * modpack's own) tip.tacztycoon.extra.0, .1, ...; a resource pack can add or change them.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class LoadingTips {
    private static final Random RANDOM = new Random();
    private static Screen shownOn;
    private static Component tip;

    private LoadingTips() {
    }

    static boolean wanted(Screen s) {
        return s instanceof LevelLoadingScreen || s instanceof ReceivingLevelScreen || s instanceof ConnectScreen
                || s instanceof ProgressScreen || s instanceof GenericDirtMessageScreen || s instanceof DeathScreen;
    }

    /** All tip keys the current language has. */
    public static List<String> keys() {
        Language lang = Language.getInstance();
        List<String> out = new ArrayList<>();
        for (String prefix : new String[]{"tip.tacztycoon.", "tip.tacztycoon.extra."}) {
            for (int i = 0; i < 500 && lang.has(prefix + i); i++) {
                out.add(prefix + i);
            }
        }
        return out;
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen s = event.getScreen();
        if (!wanted(s) || !TycoonConfig.CLIENT.loadingTips.get() || s == shownOn) {
            return;
        }
        // loading screens follow each other quickly: keep the same tip across them for a few seconds
        if (tip != null && shownOn != null && !(s instanceof DeathScreen) && !(shownOn instanceof DeathScreen)
                && System.currentTimeMillis() - pickedAt < 8000L) {
            shownOn = s;
            return;
        }
        List<String> keys = keys();
        tip = keys.isEmpty() ? null : Component.translatable(keys.get(RANDOM.nextInt(keys.size())));
        shownOn = s;
        pickedAt = System.currentTimeMillis();
    }

    private static long pickedAt;

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen s = event.getScreen();
        if (tip == null || s != shownOn || !TycoonConfig.CLIENT.loadingTips.get()) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int w = Math.min(380, s.width - 40);
        Component label = Component.translatable("tip.tacztycoon.label").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        List<FormattedCharSequence> lines = font.split(tip, w);
        int y = s.height - 14 - lines.size() * 10;
        g.drawString(font, label, (s.width - font.width(label)) / 2, y - 12, 0xFFFFFFFF, true);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, (s.width - font.width(line)) / 2, y, 0xFFE0E0E0, true);
            y += 10;
        }
    }
}
