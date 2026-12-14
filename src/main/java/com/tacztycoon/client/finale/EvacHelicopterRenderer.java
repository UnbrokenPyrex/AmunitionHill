package com.tacztycoon.client.finale;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.client.vehicle.VehicleModels;
import com.tacztycoon.finale.EvacHelicopter;
import com.tacztycoon.vehicle.VehicleGeometry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the evac helicopter from the vehicle model set (tools/vehicle_models.py), its rotors spinning. */
public class EvacHelicopterRenderer extends EntityRenderer<EvacHelicopter> {
    private static final String ID = "evac_helicopter";

    public EvacHelicopterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 2.5F;
    }

    @Override
    public ResourceLocation getTextureLocation(EvacHelicopter heli) {
        return VehicleModels.get(ID).texture;
    }

    @Override
    public void render(EvacHelicopter heli, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        VehicleModels.Model model = VehicleModels.get(ID);
        if (model.texture == null) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(model.texture));
        int overlay = OverlayTexture.NO_OVERLAY;
        float bodyYaw = Mth.rotLerp(pt, heli.yRotO, heli.getYRot());
        float pitch = Mth.lerp(pt, heli.xRotO, heli.getXRot());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        draw(model, "hull", pose, vc, light, overlay);
        float spin = (heli.tickCount + pt) * 47.0F;
        for (VehicleGeometry.Part p : VehicleGeometry.PARTS.getOrDefault(ID, java.util.List.of())) {
            if (p.name().equals("rotor") || p.name().equals("tail_rotor")) {
                pose.pushPose();
                pose.translate(p.x(), p.y(), p.z());
                pose.mulPose(p.name().equals("rotor") ? Axis.YP.rotationDegrees(spin) : Axis.XP.rotationDegrees(spin * 2.3F));
                draw(model, p.name(), pose, vc, light, overlay);
                pose.popPose();
            }
        }
        pose.popPose();
        super.render(heli, yaw, pt, pose, buffers, light);
    }

    private static void draw(VehicleModels.Model model, String part, PoseStack pose, VertexConsumer vc, int light, int overlay) {
        VehicleModels.Mesh m = model.mesh(part);
        if (m != null) {
            m.draw(pose.last(), vc, light, overlay, 1, 1, 1);
        }
    }
}
