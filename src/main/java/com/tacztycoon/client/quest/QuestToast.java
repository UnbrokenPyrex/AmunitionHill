package com.tacztycoon.client.quest;

import com.tacztycoon.quest.QuestDefs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;

/** "Quest complete" in the field-tablet style: slides in at the top right with the quest's icon. */
public class QuestToast implements Toast {
    private final QuestDefs.Quest quest;

    public QuestToast(QuestDefs.Quest quest) {
        this.quest = quest;
    }

    @Override
    public int width() {
        return 180;
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        int w = width();
        g.fill(0, 0, w, 32, 0xF00B1611);
        g.fill(0, 0, w, 1, QuestBookScreen.ACCENT);
        g.fill(0, 31, w, 32, QuestBookScreen.ACCENT_DIM);
        g.fill(0, 0, 2, 32, QuestBookScreen.ACCENT);
        // a sweep of light across it as it arrives
        int sweep = (int) (time / 3L) - 20;
        if (sweep < w) {
            g.fill(Math.max(0, sweep), 1, Math.min(w, sweep + 14), 31, 0x335CFF8A);
        }
        g.renderItem(QuestClient.stack(quest.icon(), 1), 8, 8);
        boolean blink = (time / 400L) % 2 == 0 || time > 2400L;
        g.drawString(toasts.getMinecraft().font, Component.translatable("quest.tacztycoon.toast"), 30, 7,
                blink ? QuestBookScreen.ACCENT : QuestBookScreen.ACCENT_DIM, false);
        String title = quest.title();
        var font = toasts.getMinecraft().font;
        if (font.width(title) > w - 36) {
            title = font.plainSubstrByWidth(title, w - 42) + "...";
        }
        g.drawString(font, title, 30, 18, QuestBookScreen.TEXT, false);
        return time >= 5000L ? Visibility.HIDE : Visibility.SHOW;
    }
}
