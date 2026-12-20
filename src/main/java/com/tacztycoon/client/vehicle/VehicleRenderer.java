package com.tacztycoon.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleGeometry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws a vehicle from its generated meshes: hull, turret (turns), gun and commander's MG (elevate), wheels that roll and
 * steer, and tank tracks as separate links running round the wheels.
 */
public class VehicleRenderer extends EntityRenderer<VehicleEntity> {
    public VehicleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleEntity v) {
        VehicleModels.Model m = VehicleModels.get(v.type().id);
        return v.isZombie() && m.zombieTexture != null ? m.zombieTexture : m.texture;
    }

    @Override
    public void render(VehicleEntity v, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        VehicleModels.Model model = VehicleModels.get(v.type().id);
        ResourceLocation tex = getTextureLocation(v);
        if (tex == null) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(tex));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(v.hurtFlash > 0));
        float bodyYaw = Mth.rotLerp(pt, v.yRotO, v.getYRot());
        pose.pushPose();
        // ride: steps become ramps, the hull leans with the ground, squats under throttle and shivers when running
        pose.translate(0.0F, v.rideOffset(pt), 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        applyLean(v, pt, pose);
        // hull
        draw(model, "hull", pose, vc, light, overlay);
        net.minecraft.world.phys.Vec3 eye = VehicleViews.localEye(v);
        // turret, gun and commander's MG
        float tYaw = Mth.rotLerp(pt, v.prevTurretYaw, v.turretYaw());
        float gPitch = Mth.lerp(pt, v.prevGunPitch, v.gunPitch());
        VehicleGeometry.Part turret = v.type().part("turret");
        if (turret != null) {
            pose.pushPose();
            pose.translate(turret.x(), turret.y(), turret.z());
            pose.mulPose(Axis.YP.rotationDegrees(-tYaw));
            draw(model, "turret", pose, vc, light, overlay);
            VehicleGeometry.Part gun = v.type().part("gun");
            if (gun != null) {
                pose.pushPose();
                pose.translate(gun.x() - turret.x(), gun.y() - turret.y(), gun.z() - turret.z());
                pose.mulPose(Axis.XP.rotationDegrees(gPitch));
                // the barrel slides back on its cradle when it fires
                float kick = Mth.lerp(pt, v.prevRecoil[0], v.recoil[0]);
                if (kick > 0.001F && !v.weapons().isEmpty()) {
                    float travel = switch (com.tacztycoon.vehicle.VehicleType.Gun.of(v.weapons().get(0).kind())) {
                        case CANNON -> 0.5F;
                        case AUTOCANNON -> 0.14F;
                        default -> 0.05F;
                    };
                    pose.translate(0.0F, 0.0F, -travel * kick * kick);
                }
                if (!VehicleViews.hides(v, "gun", eye)) {
                    draw(model, "gun", pose, vc, light, overlay);
                }
                pose.popPose();
            }
            VehicleGeometry.Part cmg = v.type().part("cmg");
            if (cmg != null) {
                pose.pushPose();
                pose.translate(cmg.x() - turret.x(), cmg.y() - turret.y(), cmg.z() - turret.z());
                pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, v.prevCmgYaw, v.cmgYaw())));
                pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(pt, v.prevCmgPitch, v.cmgPitch())));
                draw(model, "cmg", pose, vc, light, overlay);
                pose.popPose();
            }
            pose.popPose();
        }
        // wheels: roll with each side's travel, front ones steer
        float dl = Mth.lerp(pt, v.prevDistLeft, v.distLeft);
        float dr = Mth.lerp(pt, v.prevDistRight, v.distRight);
        float steer = Mth.lerp(pt, v.prevSteerAngle, v.steerAngle);
        for (VehicleModels.Wheel w : model.wheels) {
            VehicleModels.Mesh mesh = model.mesh(w.mesh());
            if (mesh == null) {
                continue;
            }
            float dist = w.side() > 0 ? dl : dr;
            pose.pushPose();
            pose.translate(w.x(), w.y(), w.z());
            if (w.steer()) {
                float axleFactor = w.z() > 1.8F ? 1.0F : 0.55F;
                pose.mulPose(Axis.YP.rotationDegrees(steer * axleFactor));
            }
            pose.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(dist / w.r())));
            if (w.side() < 0) {
                // mirror by hand: PoseStack.scale mishandles a negative axis in the normal matrix
                pose.last().pose().scale(-1.0F, 1.0F, 1.0F);
                pose.last().normal().scale(-1.0F, 1.0F, 1.0F);
            }
            mesh.draw(pose.last(), vc, light, overlay, 1, 1, 1, w.side() < 0);
            pose.popPose();
        }
        // tracks
        if (model.trackZ != null && model.mesh("link") != null) {
            for (int side = -1; side <= 1; side += 2) {
                drawTrack(model, pose, vc, light, overlay, side, side > 0 ? dl : dr);
            }
        }
        pose.popPose();
        super.render(v, yaw, pt, pose, buffers, light);
    }

    /** Lean with the ground and the throttle, around the middle of the footprint (also used for the crew's eyes). */
    static void applyLean(VehicleEntity v, float pt, PoseStack pose) {
        float pitch = Mth.lerp(pt, v.prevTiltPitch, v.tiltPitch) + Mth.lerp(pt, v.prevSquat, v.squat);
        float roll = Mth.lerp(pt, v.prevTiltRoll, v.tiltRoll);
        // a running engine shivers the hull a little; a moving one more
        if (v.getControllingPassenger() != null || v.isZombie()) {
            float t = (v.tickCount + pt);
            float amp = 0.12F + 0.25F * Math.abs(v.throttleNow);
            pitch += Mth.sin(t * 2.7F) * amp * 0.5F;
            roll += Mth.sin(t * 3.9F + 1.3F) * amp * 0.4F;
        }
        if (pitch != 0.0F || roll != 0.0F) {
            pose.mulPose(Axis.XP.rotationDegrees(-pitch));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
        }
    }

    private static void draw(VehicleModels.Model model, String part, PoseStack pose, VertexConsumer vc, int light, int overlay) {
        VehicleModels.Mesh m = model.mesh(part);
        if (m != null) {
            m.draw(pose.last(), vc, light, overlay, 1, 1, 1);
        }
    }

    static void drawTrack(VehicleModels.Model model, PoseStack pose, VertexConsumer vc, int light, int overlay, int side, float dist) {
        float[] zs = model.trackZ, ys = model.trackY;
        int n = zs.length;
        float total = model.trackLength;
        int links = Math.max(1, Math.round(total / model.trackPitch));
        float step = total / links;
        float cz = 0, cy = 0;
        for (int i = 0; i < n; i++) {
            cz += zs[i];
            cy += ys[i];
        }
        cz /= n;
        cy /= n;
        // the ground run stays put while the hull moves forward: links run backwards along the loop
        float offset = (-dist * model.trackWinding) % total;
        if (offset < 0) {
            offset += total;
        }
        VehicleModels.Mesh link = model.mesh("link");
        int seg = 0;
        float segStart = 0;
        for (int k = 0; k < links; k++) {
            float s = (k * step + offset) % total;
            // find the segment holding s
            seg = 0;
            segStart = 0;
            while (true) {
                int j = (seg + 1) % n;
                float len = (float) Math.hypot(zs[j] - zs[seg], ys[j] - ys[seg]);
                if (s <= segStart + len || seg == n - 1) {
                    float t = len > 1e-5F ? (s - segStart) / len : 0;
                    float pz = zs[seg] + (zs[j] - zs[seg]) * t;
                    float py = ys[seg] + (ys[j] - ys[seg]) * t;
                    float tz = len > 1e-5F ? (zs[j] - zs[seg]) / len : 1;
                    float ty = len > 1e-5F ? (ys[j] - ys[seg]) / len : 0;
                    // inward normal (toward the loop's middle)
                    float nz = -ty, ny = tz;
                    if (nz * (cz - pz) + ny * (cy - py) < 0) {
                        nz = -nz;
                        ny = -ny;
                    }
                    // basis: x = (1,0,0), y = inward normal, z = tangent; keep it right-handed
                    float zx = 0, zy = ty, zz = tz;
                    // cross(y, z) must be +x: y=(0,ny,nz), z=(0,zy,zz) -> x = ny*zz - nz*zy
                    if (ny * zz - nz * zy < 0) {
                        zy = -zy;
                        zz = -zz;
                    }
                    pose.pushPose();
                    pose.translate(side * model.trackX, py, pz);
                    Matrix4f rot = new Matrix4f(1, 0, 0, 0, 0, ny, nz, 0, zx, zy, zz, 0, 0, 0, 0, 1);
                    pose.last().pose().mul(rot);
                    pose.last().normal().mul(new Matrix3f(1, 0, 0, 0, ny, nz, zx, zy, zz));
                    link.draw(pose.last(), vc, light, overlay, 1, 1, 1);
                    pose.popPose();
                    break;
                }
                segStart += len;
                seg++;
            }
        }
    }
}
