package com.tacztycoon.client.worldevent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.registry.ModBlocks;
import com.tacztycoon.worldevent.ParachuteCrate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** The crate (its block model) under a striped parachute canopy on four cords, swaying a little. */
public class ParachuteCrateRenderer extends EntityRenderer<ParachuteCrate> {
    private static final ResourceLocation TEX = TaczTycoon.id("textures/entity/parachute.png");
    private static final int SEG = 16;
    private static final float[][] RINGS = {{0.0F, 5.3F}, {1.1F, 5.15F}, {2.0F, 4.7F}, {2.6F, 4.0F}, {2.75F, 3.55F}};

    public ParachuteCrateRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(ParachuteCrate e) {
        return TEX;
    }

    @Override
    public void render(ParachuteCrate e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = e.tickCount + pt;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.05F) * 4.0F));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.cos(time * 0.043F) * 4.0F));
        // the crate
        pose.pushPose();
        pose.translate(-0.5D, 0.0D, -0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.SUPPLY_CRATE.get().defaultBlockState(), pose, buffers, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
        // canopy and cords
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float breathe = 1.0F + Mth.sin(time * 0.12F) * 0.03F;
        for (int ring = 0; ring < RINGS.length - 1; ring++) {
            float r0 = RINGS[ring][0] * breathe, y0 = RINGS[ring][1], r1 = RINGS[ring + 1][0] * breathe, y1 = RINGS[ring + 1][1];
            float v0 = ring / (float) (RINGS.length - 1) * 0.74F, v1 = (ring + 1) / (float) (RINGS.length - 1) * 0.74F;
            for (int s = 0; s < SEG; s++) {
                float a0 = s * Mth.TWO_PI / SEG, a1 = (s + 1) * Mth.TWO_PI / SEG;
                float u0 = (s % 2) * 0.5F, u1 = u0 + 0.5F;
                quad(vc, m, n, light,
                        r0 * Mth.cos(a0), y0, r0 * Mth.sin(a0), u0, v0,
                        r0 * Mth.cos(a1), y0, r0 * Mth.sin(a1), u1, v0,
                        r1 * Mth.cos(a1), y1, r1 * Mth.sin(a1), u1, v1,
                        r1 * Mth.cos(a0), y1, r1 * Mth.sin(a0), u0, v1);
            }
        }
        float rim = RINGS[RINGS.length - 1][0] * breathe, rimY = RINGS[RINGS.length - 1][1];
        for (int c = 0; c < 4; c++) {
            float a = Mth.PI / 4 + c * Mth.HALF_PI;
            float bx = (c == 0 || c == 3 ? 0.45F : -0.45F), bz = (c < 2 ? 0.45F : -0.45F);
            float tx = rim * Mth.cos(a), tz = rim * Mth.sin(a);
            cord(vc, m, n, light, bx, 0.98F, bz, tx * 0.97F, rimY, tz * 0.97F);
        }
        pose.popPose();
        super.render(e, yaw, pt, pose, buffers, light);
    }

    private static void cord(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        float w = 0.025F;
        quad(vc, m, n, light, x0 - w, y0, z0, 0.0F, 0.8F, x0 + w, y0, z0, 1.0F, 0.8F, x1 + w, y1, z1, 1.0F, 1.0F, x1 - w, y1, z1, 0.0F, 1.0F);
        quad(vc, m, n, light, x0, y0, z0 - w, 0.0F, 0.8F, x0, y0, z0 + w, 1.0F, 0.8F, x1, y1, z1 + w, 1.0F, 1.0F, x1, y1, z1 - w, 0.0F, 1.0F);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, int light,
                             float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2, float x3, float y3, float z3, float u3, float v3) {
        v(vc, m, n, light, x0, y0, z0, u0, v0);
        v(vc, m, n, light, x1, y1, z1, u1, v1);
        v(vc, m, n, light, x2, y2, z2, u2, v2);
        v(vc, m, n, light, x3, y3, z3, u3, v3);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, float x, float y, float z, float u, float v) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }
}
