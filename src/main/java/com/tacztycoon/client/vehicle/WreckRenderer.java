package com.tacztycoon.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.vehicle.VehicleGeometry;
import com.tacztycoon.vehicle.VehicleType;
import com.tacztycoon.world.WreckEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** A wreck: the vehicle's own meshes in the rusted (zombie) paint, burnt dark, tilted, wheels and gun left where they fell. */
public class WreckRenderer extends EntityRenderer<WreckEntity> {
    public WreckRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(WreckEntity w) {
        VehicleModels.Model m = VehicleModels.get(w.variant());
        return m.zombieTexture != null ? m.zombieTexture : m.texture;
    }

    @Override
    public void render(WreckEntity w, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        VehicleModels.Model model = VehicleModels.get(w.variant());
        ResourceLocation tex = getTextureLocation(w);
        if (tex == null) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(tex));
        int overlay = OverlayTexture.NO_OVERLAY;
        float k = w.scavenged() ? 0.42F : 0.5F;
        float r = k, g = k * 0.93F, b = k * 0.86F;
        pose.pushPose();
        pose.translate(0.0D, -0.12D, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(-w.getYRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(w.roll()));
        pose.mulPose(Axis.XP.rotationDegrees(w.roll() * 0.3F));
        draw(model, "hull", pose, vc, light, overlay, r, g, b);
        String id = w.variant();
        VehicleType type = null;
        for (VehicleType t : VehicleType.values()) {
            if (t.id.equals(id)) {
                type = t;
            }
        }
        if (type != null) {
            VehicleGeometry.Part turret = type.part("turret");
            if (turret != null) {
                pose.pushPose();
                pose.translate(turret.x(), turret.y(), turret.z());
                pose.mulPose(Axis.YP.rotationDegrees(-w.turretYaw()));
                draw(model, "turret", pose, vc, light, overlay, r, g, b);
                VehicleGeometry.Part gun = type.part("gun");
                if (gun != null) {
                    pose.pushPose();
                    pose.translate(gun.x() - turret.x(), gun.y() - turret.y(), gun.z() - turret.z());
                    pose.mulPose(Axis.XP.rotationDegrees(-9.0F)); // barrel drooping
                    draw(model, "gun", pose, vc, light, overlay, r, g, b);
                    pose.popPose();
                }
                pose.popPose();
            }
            int i = 0;
            for (VehicleModels.Wheel wh : model.wheels) {
                VehicleModels.Mesh mesh = model.mesh(wh.mesh());
                if (mesh == null || (i++ == 1 && !type.tracked)) {
                    continue; // one wheel came off
                }
                pose.pushPose();
                pose.translate(wh.x(), wh.y(), wh.z());
                if (wh.side() < 0) {
                    pose.last().pose().scale(-1.0F, 1.0F, 1.0F);
                    pose.last().normal().scale(-1.0F, 1.0F, 1.0F);
                }
                mesh.draw(pose.last(), vc, light, overlay, r, g, b, wh.side() < 0);
                pose.popPose();
            }
            if (model.trackZ != null && model.mesh("link") != null) {
                for (int side = -1; side <= 1; side += 2) {
                    VehicleRenderer.drawTrack(model, pose, vc, light, overlay, side, 0.0F);
                }
            }
        } else {
            for (VehicleGeometry.Part p : VehicleGeometry.PARTS.getOrDefault(id, java.util.List.of())) {
                if (p.name().equals("rotor") || p.name().equals("tail_rotor")) {
                    pose.pushPose();
                    pose.translate(p.x(), p.y(), p.z());
                    pose.mulPose(p.name().equals("rotor") ? Axis.YP.rotationDegrees(23.0F) : Axis.XP.rotationDegrees(40.0F));
                    if (p.name().equals("rotor")) {
                        pose.mulPose(Axis.XP.rotationDegrees(7.0F)); // bent
                    }
                    draw(model, p.name(), pose, vc, light, overlay, r, g, b);
                    pose.popPose();
                }
            }
        }
        pose.popPose();
        super.render(w, yaw, pt, pose, buffers, light);
    }

    private static void draw(VehicleModels.Model model, String part, PoseStack pose, VertexConsumer vc, int light, int overlay,
                             float r, float g, float b) {
        VehicleModels.Mesh m = model.mesh(part);
        if (m != null) {
            m.draw(pose.last(), vc, light, overlay, r, g, b);
        }
    }
}
