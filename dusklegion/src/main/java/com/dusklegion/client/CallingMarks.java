package com.dusklegion.client;

import com.dusklegion.config.DLConfig;
import com.dusklegion.shadow.Calling;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.joml.Matrix4f;

/** Over each of your own shadows, a small letter in its calling's colour, so the battle line can be read at a glance. */
public final class CallingMarks {
    private CallingMarks() {
    }

    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, RenderLivingEvent.Post.class,
                CallingMarks::onRender);
    }

    @SuppressWarnings("rawtypes")
    public static void onRender(RenderLivingEvent.Post event) {
        LivingEntity e = event.getEntity();
        ClientState.Shadow info = ClientState.shadowInfo(e.getId());
        Minecraft mc = Minecraft.getInstance();
        if (info == null || !info.mine() || info.calling() < 0 || mc.player == null || !DLConfig.CLIENT.callingMarks.get()
                || mc.options.hideGui || e.distanceToSqr(mc.player) > 28.0D * 28.0D || mc.player.getVehicle() == e || e.isInvisible()) {
            return;
        }
        Calling c = Calling.byIndex(info.calling());
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(0.0D, e.getBbHeight() + 0.42D, 0.0D);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.022F, -0.022F, 0.022F);
        Matrix4f m = ps.last().pose();
        Font font = mc.font;
        String s = String.valueOf(c.letter);
        // the game's own buffers, not the event's: a shadow is drawn through a tinting wrapper that only takes the
        // entity vertex format, and text needs another
        font.drawInBatch(s, -font.width(s) / 2.0F, 0.0F, c.color, false, m, mc.renderBuffers().bufferSource(),
                Font.DisplayMode.NORMAL, 0x70000000, 0xF000F0);
        ps.popPose();
    }
}
