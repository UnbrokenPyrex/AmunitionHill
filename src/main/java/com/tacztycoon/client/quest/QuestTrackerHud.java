package com.tacztycoon.client.quest;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.quest.QuestDefs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** The quest pinned in the book, with its objectives, at the right side of the screen. */
public class QuestTrackerHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen != null || !TycoonConfig.CLIENT.questTracker.get()) {
            return;
        }
        String id = QuestClient.tracked();
        QuestDefs.Quest q = id.isEmpty() ? null : QuestClient.defs().quest(id);
        if (q == null) {
            return;
        }
        Font font = mc.font;
        int w = 150;
        int x = width - w - 6;
        int y = height / 2 - 40;
        QuestClient.State st = QuestClient.state(q);
        int lines = st == QuestClient.State.CLAIMABLE || st == QuestClient.State.DONE ? 1 : q.tasks().size();
        g.fill(x - 4, y - 4, x + w, y + 14 + lines * 11, 0x900B1611);
        g.fill(x - 4, y - 4, x - 3, y + 14 + lines * 11, QuestBookScreen.ACCENT);
        g.drawString(font, font.plainSubstrByWidth(q.title(), w - 4), x, y, QuestBookScreen.ACCENT, true);
        y += 12;
        if (st == QuestClient.State.CLAIMABLE || st == QuestClient.State.DONE) {
            g.drawString(font, Component.translatable("quest.tacztycoon.tracker_done", QuestClient.OPEN.getTranslatedKeyMessage()), x, y,
                    QuestBookScreen.AMBER, true);
            return;
        }
        int[] p = QuestClient.progress(q.id());
        for (int i = 0; i < q.tasks().size(); i++) {
            QuestDefs.Task t = q.tasks().get(i);
            int need = QuestClient.need(t);
            int have = p != null && i < p.length ? p[i] : 0;
            String label = switch (t.type()) {
                case "item" -> QuestClient.stack(t.target(), 1).getHoverName().getString();
                case "kill" -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .get(net.minecraft.resources.ResourceLocation.tryParse(t.target())).getDescription().getString();
                case "advancement" -> Component.translatable("quest.tacztycoon.tracker_adv").getString();
                case "dimension" -> Component.translatable("quest.tacztycoon.tracker_dim").getString();
                default -> Component.translatable("quest.tacztycoon.tracker_check").getString();
            };
            String count = have >= need ? "✔" : have + "/" + need;
            int cw = font.width(count);
            g.drawString(font, font.plainSubstrByWidth(label, w - cw - 10), x + 2, y, have >= need ? QuestBookScreen.DIM : QuestBookScreen.TEXT, true);
            g.drawString(font, count, x + w - cw - 6, y, have >= need ? QuestBookScreen.ACCENT : QuestBookScreen.DIM, true);
            y += 11;
        }
    }
}
