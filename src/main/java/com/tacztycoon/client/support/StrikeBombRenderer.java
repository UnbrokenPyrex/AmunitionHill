package com.tacztycoon.client.support;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.client.vehicle.VehicleModels;
import com.tacztycoon.support.StrikeBomb;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A bomb (or, smaller, an artillery shell) pointing along its flight path. */
public class StrikeBombRenderer extends EntityRenderer<StrikeBomb> {
    public StrikeBombRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(StrikeBomb bomb) {
        return VehicleModels.get("strike_jet").texture;
    }

    @Override
    public void render(StrikeBomb bomb, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        VehicleModels.Model model = VehicleModels.get("strike_jet");
        VehicleModels.Mesh mesh = model.texture == null ? null : model.mesh("bomb");
        if (mesh == null) {
            return;
        }
        Vec3 v = bomb.getDeltaMovement();
        float heading = (float) Math.toDegrees(Math.atan2(v.x, v.z));
        float dip = (float) Math.toDegrees(Math.atan2(-v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(model.texture));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(heading));
        pose.mulPose(Axis.XP.rotationDegrees(dip));
        if (bomb.isShell()) {
            pose.scale(0.55F, 0.55F, 0.55F);
        }
        mesh.draw(pose.last(), vc, light, OverlayTexture.NO_OVERLAY, 1, 1, 1);
        pose.popPose();
        super.render(bomb, yaw, pt, pose, buffers, light);
    }
}
