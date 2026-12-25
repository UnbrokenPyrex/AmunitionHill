package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.hardcore.HardcoreRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;

/** Hardcore-only play: the Create New World screen stays on Hardcore. Otherwise it may start on Survival, Hard. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class HardcoreScreens {

    private static Field uiStateField;
    private static java.lang.ref.WeakReference<CreateWorldScreen> defaulted = new java.lang.ref.WeakReference<>(null);

    private HardcoreScreens() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CreateWorldScreen screen)) {
            return;
        }
        if (!HardcoreRules.enabled()) {
            // Survival on Hard to start with, once per screen (it re-inits when coming back from its sub-screens)
            if (com.tacztycoon.config.TycoonConfig.COMMON.newWorldsOnHard.get() && defaulted.get() != screen) {
                WorldCreationUiState state = uiState(screen);
                if (state != null) {
                    defaulted = new java.lang.ref.WeakReference<>(screen);
                    state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
                    state.setDifficulty(net.minecraft.world.Difficulty.HARD);
                    TaczTycoon.LOGGER.info("[Last Stand] Create World screen starts on Survival, Hard");
                }
            }
            return;
        }
        WorldCreationUiState state = uiState(screen);
        if (state == null) {
            return;
        }
        state.setGameMode(WorldCreationUiState.SelectedGameMode.HARDCORE);
        state.addListener(s -> {
            if (s.getGameMode() != WorldCreationUiState.SelectedGameMode.HARDCORE) {
                s.setGameMode(WorldCreationUiState.SelectedGameMode.HARDCORE);
            }
        });
        TaczTycoon.LOGGER.info("[Last Stand] Create World screen locked to Hardcore");
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof CreateWorldScreen screen && HardcoreRules.enabled()) {
            event.getGuiGraphics().drawString(screen.getMinecraft().font,
                    Component.translatable("screen.tacztycoon.hardcore_only").withStyle(ChatFormatting.RED),
                    6, screen.height - 14, 0xFFFFFF);
        }
    }

    /** The screen's settings object, found by type so it works whatever the field is called. */
    private static WorldCreationUiState uiState(CreateWorldScreen screen) {
        try {
            if (uiStateField == null) {
                for (Field f : CreateWorldScreen.class.getDeclaredFields()) {
                    if (f.getType() == WorldCreationUiState.class) {
                        f.setAccessible(true);
                        uiStateField = f;
                        break;
                    }
                }
            }
            return uiStateField == null ? null : (WorldCreationUiState) uiStateField.get(screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            TaczTycoon.LOGGER.error("[Last Stand] could not lock the Create World screen to Hardcore", e);
            return null;
        }
    }
}
