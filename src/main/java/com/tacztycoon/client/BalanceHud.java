package com.tacztycoon.client;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Small money counter in a screen corner. The figure rolls to a new balance, every change floats off the box as a
 * green "+$45" or a red "-$300" (quick changes in a row add up into one), and a thin bar shows how far the next rank is.
 */
public class BalanceHud implements IGuiOverlay {
    private static final long POP_MS = 2200L;
    private static final java.util.List<long[]> POPS = new java.util.ArrayList<>(); // {cents, startMs}
    private static long last = Long.MIN_VALUE;
    private static double shown;
    private static long lastFrame;

    private static void track(long balance) {
        long now = net.minecraft.Util.getMillis();
        if (last == Long.MIN_VALUE) {
            last = balance;
            shown = balance;
            lastFrame = now;
            return;
        }
        if (balance != last) {
            long delta = balance - last;
            last = balance;
            long[] top = POPS.isEmpty() ? null : POPS.get(POPS.size() - 1);
            if (top != null && now - top[1] < 700L && Long.signum(top[0]) == Long.signum(delta)) {
                top[0] += delta;
                top[1] = now;
            } else {
                POPS.add(new long[]{delta, now});
                if (POPS.size() > 4) {
                    POPS.remove(0);
                }
            }
        }
        // roll the shown figure towards the real one (about a third of a second)
        float dt = Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        shown += (balance - shown) * Math.min(1.0D, dt * 9.0D);
        if (Math.abs(balance - shown) < 1.0D) {
            shown = balance;
        }
        POPS.removeIf(p -> now - p[1] > POP_MS);
    }
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null
                || !ClientData.hasAccount() || !TycoonConfig.CLIENT.showBalanceHud.get()) {
            return;
        }
        Font font = mc.font;
        track(ClientData.balance());
        String money = Money.compact(Math.round(shown));
        Component rank = Ranks.name(ClientData.rank());
        if (ClientData.prestige() > 0) {
            rank = rank.copy().append(Component.literal(" \u2605" + (ClientData.prestige() > 1 ? ClientData.prestige() : ""))
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        String company = ClientData.company().isEmpty() ? null
                : ClientData.company() + ": " + Money.compact(ClientData.companyBalance());
        int w = Math.max(font.width(money) + 12, font.width(rank)) + 6;
        if (company != null) {
            w = Math.max(w, font.width(company) + 6);
        }
        int h = company == null ? 24 : 34;
        int x;
        int y;
        switch (TycoonConfig.CLIENT.hudCorner.get()) {
            case TOP_RIGHT -> {
                x = screenWidth - w - 4;
                y = 4;
            }
            case BOTTOM_LEFT -> {
                x = 4;
                y = screenHeight - h - 4;
            }
            case BOTTOM_RIGHT -> {
                x = screenWidth - w - 4;
                y = screenHeight - h - 4;
            }
            default -> {
                x = 4;
                y = 4;
            }
        }
        graphics.fill(x, y, x + w, y + h, 0x90000000);
        graphics.fill(x, y, x + 2, y + h, 0xFF3FAE4A);
        // coin
        graphics.fill(x + 5, y + 3, x + 12, y + 10, 0xFFE0B23A);
        graphics.fill(x + 6, y + 4, x + 11, y + 9, 0xFFF4D36B);
        boolean rolling = Math.round(shown) != ClientData.balance();
        graphics.drawString(font, money, x + 15, y + 3, rolling ? 0xFFB8FFB0 : 0xFF7CF07C, true);
        graphics.drawString(font, rank, x + 5, y + 12, 0xFFB0B0B0, true);
        // how far the next rank is
        long next = ClientData.nextThreshold();
        float t = next <= 0 ? 1.0F : (float) Math.min(1.0D, ClientData.lifetime() / (double) next);
        graphics.fill(x + 5, y + 21, x + w - 4, y + 22, 0x60000000);
        graphics.fill(x + 5, y + 21, x + 5 + Math.round((w - 9) * t), y + 22, 0xFFC9A052);
        if (company != null) {
            graphics.drawString(font, company, x + 5, y + 24, 0xFF8FC2FF, true);
        }
        // the changes, floating away from the box
        long now = net.minecraft.Util.getMillis();
        boolean below = y < screenHeight / 2;
        int i = 0;
        for (int k = POPS.size() - 1; k >= 0; k--) {
            long[] p = POPS.get(k);
            float age = (now - p[1]) / (float) POP_MS;
            int alpha = (int) (255 * Math.min(1.0F, (1.0F - age) * 2.5F));
            if (alpha < 8) {
                continue;
            }
            float drift = 1.0F - (1.0F - age) * (1.0F - age);
            String text = (p[0] > 0 ? "+" : "-") + Money.compact(Math.abs(p[0]));
            int py = below ? y + h + 3 + i * 10 + Math.round(drift * 8) : y - 11 - i * 10 - Math.round(drift * 8);
            float pop = age < 0.08F ? 1.0F + (0.08F - age) * 4.0F : 1.0F;
            graphics.pose().pushPose();
            graphics.pose().translate(x + 4, py, 0);
            graphics.pose().scale(pop, pop, 1.0F);
            graphics.drawString(font, text, 0, 0, (alpha << 24) | (p[0] > 0 ? 0x7CF07C : 0xF07C7C), true);
            graphics.pose().popPose();
            i++;
        }
    }
}
