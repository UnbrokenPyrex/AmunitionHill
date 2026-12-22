package com.dusklegion.client.boss;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.ChoirOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** A glowing orb, always facing the camera, pulsing. */
public class ChoirOrbRenderer extends EntityRenderer<ChoirOrb> {
    private static final ResourceLocation TEX = DuskLegion.id("textures/entity/boss/choir_orb.png");

    public ChoirOrbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(ChoirOrb e, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        ps.pushPose();
        ps.translate(0.0D, 0.25D, 0.0D);
        float s = 0.9F + 0.12F * (float) Math.sin((e.tickCount + partial) * 0.6F);
        ps.scale(s, s, s);
        ps.mulPose(this.entityRenderDispatcher.cameraOrientation());
        ps.mulPose(Axis.YP.rotationDegrees(180.0F));
        ps.mulPose(Axis.ZP.rotationDegrees((e.tickCount + partial) * 12.0F));
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(vc, m, n, -0.5F, -0.5F, 0, 1);
        v(vc, m, n, 0.5F, -0.5F, 1, 1);
        v(vc, m, n, 0.5F, 0.5F, 1, 0);
        v(vc, m, n, -0.5F, 0.5F, 0, 0);
        ps.popPose();
        super.render(e, yaw, partial, ps, buf, light);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float v) {
        vc.vertex(m, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(ChoirOrb e) {
        return TEX;
    }
}
