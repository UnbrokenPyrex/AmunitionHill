package com.tacztycoon.client;

import com.tacztycoon.economy.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.Musics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The end of Operation Last Stand: "Evacuated", the player's numbers, then the credits roll through every mod in the game.
 * Esc or the button returns to the world (which keeps going: endless mode).
 */
public class EvacScreen extends Screen {
    private final long[] stats;
    private final boolean first;
    private final long opened = System.currentTimeMillis();
    private final List<Line> lines = new ArrayList<>();

    private record Line(FormattedCharSequence text, int color, float scale) {
    }

    public EvacScreen(long[] stats, boolean first) {
        super(Component.translatable("credits.tacztycoon.title"));
        this.stats = stats;
        this.first = first;
    }

    public static void open(long[] stats, boolean first) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            // you are off the helicopter now: make sure this side knows it (it could stay "seated" on the departed helicopter)
            if (mc.player != null && mc.player.getVehicle() instanceof com.tacztycoon.finale.EvacHelicopter) {
                mc.player.removeVehicle();
            }
            mc.setScreen(new EvacScreen(stats, first));
            mc.getMusicManager().startPlaying(Musics.CREDITS);
        });
    }

    private long stat(int i) {
        return i < stats.length ? stats[i] : 0L;
    }

    @Override
    protected void init() {
        lines.clear();
        int w = Math.min(360, width - 40);
        add(Component.translatable("credits.tacztycoon.title"), 0xFFF0C040, 3.0F, w);
        add(Component.translatable("credits.tacztycoon.subtitle"), 0xFFE0E0E0, 1.0F, w);
        gap(2);
        long ticks = stat(5);
        String time = String.format("%dh %02dm", ticks / 72000L, (ticks / 1200L) % 60L);
        String[][] rows = {
                {"credits.tacztycoon.days", Long.toString(stat(0))},
                {"credits.tacztycoon.hordes", Long.toString(stat(1))},
                {"credits.tacztycoon.kills", Long.toString(stat(2))},
                {"credits.tacztycoon.bosses", Long.toString(stat(3))},
                {"credits.tacztycoon.vehicles", Long.toString(stat(6))},
                {"credits.tacztycoon.money", Money.format(stat(4))},
                {"credits.tacztycoon.time", time}};
        for (String[] r : rows) {
            add(Component.translatable(r[0]).append(": ").append(Component.literal(r[1]).withStyle(ChatFormatting.WHITE)), 0xFFB0B0B0, 1.0F, w);
        }
        gap(4);
        if (first) {
            add(Component.translatable("credits.tacztycoon.endless"), 0xFFE06040, 1.0F, w);
            gap(4);
        }
        add(Component.translatable("credits.tacztycoon.built_with"), 0xFFF0C040, 1.5F, w);
        gap(1);
        List<IModInfo> mods = new ArrayList<>(ModList.get().getMods());
        mods.removeIf(m -> m.getModId().equals("minecraft") || m.getModId().equals("forge"));
        mods.sort(Comparator.comparing(m -> m.getDisplayName().toLowerCase(java.util.Locale.ROOT)));
        for (IModInfo m : mods) {
            add(Component.literal(m.getDisplayName()), 0xFFD0D0D0, 1.0F, w);
        }
        gap(4);
        add(Component.translatable("credits.tacztycoon.thanks"), 0xFFF0C040, 1.5F, w);
        addRenderableWidget(Button.builder(Component.translatable("credits.tacztycoon.back"), b -> onClose())
                .bounds(width - 130, height - 28, 120, 20).build());
    }

    private void add(Component c, int color, float scale, int w) {
        for (FormattedCharSequence s : font.split(c, (int) (w / scale))) {
            lines.add(new Line(s, color, scale));
        }
    }

    private void gap(int n) {
        for (int i = 0; i < n; i++) {
            lines.add(new Line(FormattedCharSequence.EMPTY, 0, 1.0F));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (System.currentTimeMillis() - opened) / 1000.0F;
        int alpha = (int) (Math.min(1.0F, t / 2.0F) * 255);
        g.fill(0, 0, width, height, alpha << 24);
        if (t > 1.0F) {
            // still for the first seconds, then the roll
            float scroll = Math.max(0.0F, t - 7.0F) * 22.0F;
            float y = height * 0.28F - scroll;
            for (Line l : lines) {
                int lh = (int) (11 * l.scale());
                if (y + lh > 0 && y < height) {
                    g.pose().pushPose();
                    g.pose().translate(width / 2.0F, y, 0);
                    g.pose().scale(l.scale(), l.scale(), 1.0F);
                    int fade = (int) (Math.min(1.0F, (t - 1.0F) / 1.5F) * 255);
                    g.drawString(font, l.text(), -font.width(l.text()) / 2, 0, (fade << 24) | (l.color() & 0xFFFFFF), true);
                    g.pose().popPose();
                }
                y += lh;
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().getMusicManager().stopPlaying();
        super.onClose();
    }
}
