package com.tacztycoon.client.support;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.client.vehicle.VehicleModels;
import com.tacztycoon.support.StrikeJet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The airstrike jet (tools/vehicle_models.py build_strike_jet), banking a little on its run. */
public class StrikeJetRenderer extends EntityRenderer<StrikeJet> {
    private static final String ID = "strike_jet";

    public StrikeJetRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(StrikeJet jet) {
        return VehicleModels.get(ID).texture;
    }

    @Override
    public void render(StrikeJet jet, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        VehicleModels.Model model = VehicleModels.get(ID);
        if (model.texture == null) {
            return;
        }
        VehicleModels.Mesh hull = model.mesh("hull");
        if (hull == null) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(model.texture));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, jet.yRotO, jet.getYRot())));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin((jet.tickCount + pt) * 0.05F) * 6.0F));
        // full sky light: it flies high, out of any shade
        hull.draw(pose.last(), vc, LightTexture.pack(15, 15), OverlayTexture.NO_OVERLAY, 1, 1, 1);
        pose.popPose();
        super.render(jet, yaw, pt, pose, buffers, light);
    }
}
