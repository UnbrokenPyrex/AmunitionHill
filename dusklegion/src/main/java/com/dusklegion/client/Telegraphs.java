package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.Telegraph;
import com.dusklegion.network.TelegraphPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Draws boss attack warnings on the ground: a faint shape for the whole area, a brighter fill creeping out over the
 * wind-up, a bright edge, and a white flash as the blow lands. Shockwave rings race outward instead of filling.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID, value = Dist.CLIENT)
public final class Telegraphs {
    private static final ResourceLocation WHITE = DuskLegion.id("textures/misc/telegraph.png");
    private static final List<Live> LIVE = new ArrayList<>();

    private record Live(TelegraphPacket p, long start) {
    }

    private Telegraphs() {
    }

    public static void add(TelegraphPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            LIVE.add(new Live(p, mc.level.getGameTime()));
            if (LIVE.size() > 96) {
                LIVE.remove(0);
            }
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || LIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LIVE.clear();
            return;
        }
        float now = mc.level.getGameTime() + event.getPartialTick();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource src = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(WHITE);
        VertexConsumer vc = src.getBuffer(type);
        int layer = 0;
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            TelegraphPacket p = l.p;
            float t = (now - l.start) / Math.max(1, p.duration());
            if (t > 1.2F) {
                it.remove();
                continue;
            }
            ps.pushPose();
            // each warning a hair above the last, so overlapping ones do not flicker
            ps.translate(p.x() - cam.x, p.y() - cam.y + 0.03D + (layer++ % 16) * 0.002D, p.z() - cam.z);
            draw(ps, vc, p, Math.min(1.0F, t), t >= 1.0F ? (t - 1.0F) / 0.2F : -1.0F);
            ps.popPose();
        }
        src.endBatch(type);
    }

    /** {@code t}: wind-up done (0..1); {@code flash}: 0..1 after the blow, -1 before it. */
    private static void draw(PoseStack ps, VertexConsumer vc, TelegraphPacket p, float t, float flash) {
        int c = p.color();
        float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float pulse = 0.85F + 0.15F * (float) Math.sin(t * 40.0F);
        float base = 0.16F, fill = 0.34F * pulse, edge = 0.85F;
        if (flash >= 0.0F) {
            // the blow: a white-hot flash, fading
            float f = 1.0F - flash;
            r = r + (1.0F - r) * 0.7F;
            g = g + (1.0F - g) * 0.7F;
            b = b + (1.0F - b) * 0.7F;
            base = 0.0F;
            fill = 0.55F * f;
            edge = 0.9F * f;
            t = 1.0F;
        }
        float yaw = (float) Math.toRadians(p.yaw());
        switch (p.shape()) {
            case Telegraph.CIRCLE -> {
                sector(vc, m, n, 0.0F, p.a(), 0.0F, (float) (Math.PI * 2.0D), r, g, b, base);
                sector(vc, m, n, 0.0F, p.a() * t, 0.0F, (float) (Math.PI * 2.0D), r, g, b, fill);
                sector(vc, m, n, p.a() - 0.14F, p.a(), 0.0F, (float) (Math.PI * 2.0D), r, g, b, edge);
            }
            case Telegraph.CONE -> {
                // Minecraft's yaw: 0 faces +Z, 90 faces -X
                float mid = (float) (Math.PI / 2.0D) + yaw;
                float half = (float) Math.toRadians(p.b());
                sector(vc, m, n, 0.0F, p.a(), mid - half, mid + half, r, g, b, base);
                sector(vc, m, n, 0.0F, p.a() * t, mid - half, mid + half, r, g, b, fill);
                sector(vc, m, n, p.a() - 0.14F, p.a(), mid - half, mid + half, r, g, b, edge);
                spoke(vc, m, n, p.a(), mid - half, r, g, b, edge);
                spoke(vc, m, n, p.a(), mid + half, r, g, b, edge);
            }
            case Telegraph.LINE -> {
                float fx = -(float) Math.sin(yaw), fz = (float) Math.cos(yaw);
                float w = p.b() / 2.0F;
                rect(vc, m, n, fx, fz, 0.0F, p.a(), -w, w, r, g, b, base);
                rect(vc, m, n, fx, fz, 0.0F, p.a() * t, -w, w, r, g, b, fill);
                rect(vc, m, n, fx, fz, 0.0F, p.a(), -w, -w + 0.12F, r, g, b, edge);
                rect(vc, m, n, fx, fz, 0.0F, p.a(), w - 0.12F, w, r, g, b, edge);
                rect(vc, m, n, fx, fz, p.a() - 0.12F, p.a(), -w, w, r, g, b, edge);
            }
            case Telegraph.RING -> {
                // a band racing outward: the wave itself, and a faint trail
                float at = p.a() + (p.b() - p.a()) * t;
                float inner = Math.max(0.0F, at - 1.1F);
                if (flash < 0.0F || flash < 0.5F) {
                    sector(vc, m, n, inner, at, 0.0F, (float) (Math.PI * 2.0D), r, g, b, 0.6F);
                    sector(vc, m, n, at - 0.15F, at, 0.0F, (float) (Math.PI * 2.0D), r, g, b, 0.95F);
                    sector(vc, m, n, Math.max(0.0F, inner - 1.2F), inner, 0.0F, (float) (Math.PI * 2.0D), r, g, b, 0.12F);
                }
            }
            case Telegraph.DONUT -> {
                sector(vc, m, n, p.a(), p.b(), 0.0F, (float) (Math.PI * 2.0D), r, g, b, base);
                float grow = p.b() - (p.b() - p.a()) * t;
                sector(vc, m, n, grow, p.b(), 0.0F, (float) (Math.PI * 2.0D), r, g, b, fill);
                sector(vc, m, n, p.a(), p.a() + 0.14F, 0.0F, (float) (Math.PI * 2.0D), r, g, b, edge);
                sector(vc, m, n, p.b() - 0.14F, p.b(), 0.0F, (float) (Math.PI * 2.0D), r, g, b, edge);
                // the safe middle, marked in white
                sector(vc, m, n, p.a() - 0.1F, p.a(), 0.0F, (float) (Math.PI * 2.0D), 1.0F, 1.0F, 1.0F, 0.5F * edge);
            }
            default -> {
            }
        }
    }

    /** A ring sector between radii {@code r0} and {@code r1}, angles {@code a0} to {@code a1} (radians, from +X toward +Z). */
    private static void sector(VertexConsumer vc, Matrix4f m, Matrix3f n, float r0, float r1, float a0, float a1, float r, float g, float b,
                               float a) {
        if (a <= 0.001F || r1 <= r0) {
            return;
        }
        int seg = Math.max(6, (int) (Math.abs(a1 - a0) * Math.max(4.0F, r1 * 3.0F)));
        seg = Math.min(seg, 96);
        for (int i = 0; i < seg; i++) {
            float t0 = a0 + (a1 - a0) * i / seg, t1 = a0 + (a1 - a0) * (i + 1) / seg;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            v(vc, m, n, c0 * r0, s0 * r0, r, g, b, a);
            v(vc, m, n, c0 * r1, s0 * r1, r, g, b, a);
            v(vc, m, n, c1 * r1, s1 * r1, r, g, b, a);
            v(vc, m, n, c1 * r0, s1 * r0, r, g, b, a);
        }
    }

    /** A thin line from the middle out at angle {@code ang} (a cone's sides). */
    private static void spoke(VertexConsumer vc, Matrix4f m, Matrix3f n, float len, float ang, float r, float g, float b, float a) {
        float c = (float) Math.cos(ang), s = (float) Math.sin(ang);
        float px = -s * 0.07F, pz = c * 0.07F;
        v(vc, m, n, px, pz, r, g, b, a);
        v(vc, m, n, c * len + px, s * len + pz, r, g, b, a);
        v(vc, m, n, c * len - px, s * len - pz, r, g, b, a);
        v(vc, m, n, -px, -pz, r, g, b, a);
    }

    /** A rectangle along direction (fx, fz) from {@code d0} to {@code d1}, sideways from {@code s0} to {@code s1}. */
    private static void rect(VertexConsumer vc, Matrix4f m, Matrix3f n, float fx, float fz, float d0, float d1, float s0, float s1, float r,
                             float g, float b, float a) {
        if (a <= 0.001F || d1 <= d0) {
            return;
        }
        float sx = -fz, sz = fx;
        v(vc, m, n, fx * d0 + sx * s0, fz * d0 + sz * s0, r, g, b, a);
        v(vc, m, n, fx * d1 + sx * s0, fz * d1 + sz * s0, r, g, b, a);
        v(vc, m, n, fx * d1 + sx * s1, fz * d1 + sz * s1, r, g, b, a);
        v(vc, m, n, fx * d0 + sx * s1, fz * d0 + sz * s1, r, g, b, a);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float z, float r, float g, float b, float a) {
        vc.vertex(m, x, 0.0F, z).color(r, g, b, a).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }
}
