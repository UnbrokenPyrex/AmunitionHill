package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.defence.SpotlightBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/** Turns the spotlight's yoke and tilts its lamp, and draws the light beam (additive, fading out along its length). */
public class SpotlightRenderer implements BlockEntityRenderer<SpotlightBlockEntity> {
    public static final ResourceLocation HEAD = TaczTycoon.id("block/spotlight_head");
    public static final ResourceLocation LAMP = TaczTycoon.id("block/spotlight_lamp");
    public static final ResourceLocation LAMP_ON = TaczTycoon.id("block/spotlight_lamp_on");
    private static final float PIVOT = 11.0F / 16.0F;
    private static final int SEG = 14;

    public SpotlightRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SpotlightBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float yaw = Mth.rotLerp(pt, be.prevRenderYaw, be.renderYaw);
        float pitch = Mth.lerp(pt, be.prevRenderPitch, be.renderPitch);
        float glow = Mth.lerp(pt, be.prevGlow, be.glow);
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var models = Minecraft.getInstance().getModelManager();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        pose.translate(-0.5, 0, -0.5);
        BakedModel head = models.getModel(HEAD);
        renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), be.getBlockState(), head, 1, 1, 1, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        pose.translate(0.5, PIVOT, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        pose.translate(-0.5, -PIVOT, -0.5);
        BakedModel lamp = models.getModel(glow > 0.5F ? LAMP_ON : LAMP);
        renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), be.getBlockState(), lamp, 1, 1, 1,
                glow > 0.5F ? 0xF000F0 : light, overlay, ModelData.EMPTY, RenderType.cutout());
        if (glow > 0.02F) {
            // the beam leaves the lens (model north face, z = 2.5 px) along -Z
            pose.translate(0.5, PIVOT, 0.5);
            beam(pose, buffers, glow, be.renderReach, be.locked());
        }
        pose.popPose();
    }

    private static void beam(PoseStack pose, MultiBufferSource buffers, float glow, float reach, boolean locked) {
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        float z0 = -0.36F;
        float len = Math.max(6.0F, reach);
        float r0 = 0.13F;
        float r1 = r0 + len * (locked ? 0.07F : 0.1F);
        int ar = 255, ag = 240, ab = 205;
        for (int layer = 0; layer < 2; layer++) {
            float rs = layer == 0 ? 1.0F : 0.45F;
            float a0 = (layer == 0 ? 0.16F : 0.28F) * glow;
            for (int s = 0; s < SEG; s++) {
                float t0 = s * Mth.TWO_PI / SEG, t1 = (s + 1) * Mth.TWO_PI / SEG;
                float c0 = Mth.cos(t0), s0 = Mth.sin(t0), c1 = Mth.cos(t1), s1 = Mth.sin(t1);
                // near ring -> far ring, both windings so it shows from inside and out
                v(vc, m, c0 * r0 * rs, s0 * r0 * rs, z0, ar, ag, ab, a0);
                v(vc, m, c1 * r0 * rs, s1 * r0 * rs, z0, ar, ag, ab, a0);
                v(vc, m, c1 * r1 * rs, s1 * r1 * rs, -len, ar, ag, ab, 0.0F);
                v(vc, m, c0 * r1 * rs, s0 * r1 * rs, -len, ar, ag, ab, 0.0F);
                v(vc, m, c0 * r1 * rs, s0 * r1 * rs, -len, ar, ag, ab, 0.0F);
                v(vc, m, c1 * r1 * rs, s1 * r1 * rs, -len, ar, ag, ab, 0.0F);
                v(vc, m, c1 * r0 * rs, s1 * r0 * rs, z0, ar, ag, ab, a0);
                v(vc, m, c0 * r0 * rs, s0 * r0 * rs, z0, ar, ag, ab, a0);
            }
        }
    }

    private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, int r, int g, int b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, (int) (Mth.clamp(a, 0, 1) * 255)).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(SpotlightBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
