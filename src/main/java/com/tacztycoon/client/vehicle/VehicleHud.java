package com.tacztycoon.client.vehicle;

import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleGeometry;
import com.tacztycoon.vehicle.VehicleType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;

/** Armour, fuel, speed, seat and each weapon's ammo while riding a vehicle; the cannon's reload bar. */
public class VehicleHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !(mc.player.getVehicle() instanceof VehicleEntity v)) {
            return;
        }
        Font font = mc.font;
        // what the seat looks through: the gunner's sight or the driver's periscope, under everything else
        VehicleViews.Kind view = VehicleViews.localKind();
        float haze = VehicleViews.haze(partialTick);
        if (haze > 0.0F && (view == VehicleViews.Kind.SIGHT || view == VehicleViews.Kind.PERISCOPE)) {
            // the blast's own smoke and dust in front of the glass: a quick white-out that clears
            float a = haze * (view == VehicleViews.Kind.SIGHT ? 0.85F : 0.5F);
            int c = (Math.round(a * 255) << 24) | 0xC8C2B4;
            g.fill(0, 0, sw, sh, c);
        }
        if (view == VehicleViews.Kind.SIGHT) {
            sight(g, font, sw, sh);
        } else if (view == VehicleViews.Kind.PERISCOPE) {
            periscope(g, sw, sh);
        }
        aimMarker(g, font, v, sw, sh, partialTick);
        compass(g, v, sw - 6 - 44, 6 + 52 + v.weapons().size() * 10 + 16, partialTick);
        int w = 150;
        List<VehicleGeometry.Weapon> weapons = v.weapons();
        int h = 52 + weapons.size() * 10;
        // top right, clear of the hotbar, hearts and food
        int x = sw - w - 6;
        int y = 6;
        g.fill(x, y, x + w, y + h, 0xA0101410);
        g.fill(x, y, x + 2, y + h, v.isZombie() ? 0xFFB03030 : 0xFF6B8F3A);
        g.drawString(font, Component.translatable("entity.tacztycoon." + v.type().id), x + 6, y + 4, 0xFFE8E0C8, false);
        int seat = v.seatOf(mc.player);
        String role = seat < v.seats().size() ? v.seats().get(seat).role() : "passenger";
        Component seatName = Component.translatable("vehicle.tacztycoon.seat." + role).withStyle(ChatFormatting.GRAY);
        g.drawString(font, seatName, x + w - 4 - font.width(seatName), y + 4, 0xFFAAAAAA, false);
        // armour and fuel bars
        float hp = v.getHealth() / v.type().maxHealth;
        bar(g, x + 6, y + 15, w - 12, hp, hp > 0.5F ? 0xFF5FB04A : hp > 0.25F ? 0xFFE0B23A : 0xFFD04030);
        g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_armour", Math.round(v.getHealth()), Math.round(v.type().maxHealth)),
                x + 8, y + 16, 0xFFFFFFFF, false);
        if (v.needsFuel()) {
            float fuel = v.getFuel() / (float) v.type().fuelCapacity;
            bar(g, x + 6, y + 26, w - 12, fuel, fuel > 0.15F ? 0xFF4A7FB0 : 0xFFD04030);
            g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_fuel", v.getFuel(), v.type().fuelCapacity),
                    x + 8, y + 27, 0xFFFFFFFF, false);
        } else {
            g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_fuel_off"), x + 8, y + 27, 0xFF888888, false);
        }
        double kmh = Math.hypot(v.getX() - v.xo, v.getZ() - v.zo) * 20.0D * 3.6D;
        g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_speed", Math.round(kmh)), x + 6, y + 39, 0xFFE8E0C8, false);
        int ly = y + 51;
        for (int i = 0; i < weapons.size(); i++) {
            VehicleGeometry.Weapon wp = weapons.get(i);
            VehicleType.Gun gun = VehicleType.Gun.of(wp.kind());
            Component name = Component.translatable(VehicleClient.weaponKey(wp));
            int ammo = v.ammo(i);
            boolean free = mc.player.getAbilities().instabuild || v.isZombie();
            int color = ammo > 0 || free ? 0xFFE8E0C8 : 0xFFD04030;
            g.drawString(font, name, x + 6, ly, color, false);
            String a = free ? "\u221e" : ammo + " / " + VehicleEntity.ammoCap(gun);
            g.drawString(font, a, x + w - 6 - font.width(a), ly, color, false);
            if (i == 0 && gun == VehicleType.Gun.CANNON && v.reload() > 0) {
                float r = 1.0F - v.reload() / (float) gun.cooldown;
                g.fill(x + 6, ly + 9, x + 6 + Math.round((w - 12) * r), ly + 10, 0xFFE0B23A);
            }
            ly += 10;
        }
        if (VehicleClient.crewsWeapon(mc.player, v) || v.getControllingPassenger() == mc.player) {
            Component hint = Component.translatable("hud.tacztycoon.vehicle_keys", VehicleClient.SWITCH_SEAT.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GRAY);
            g.drawString(font, hint, sw - 6 - font.width(hint), y + h + 3, 0xFFAAAAAA, true);
        }
    }

    private static final net.minecraft.resources.ResourceLocation SIGHT =
            new net.minecraft.resources.ResourceLocation("tacztycoon", "textures/gui/vehicle_sight.png");

    /** The gunner's sight: a round field of view with a ranging reticle; the rest of the screen is dark. */
    private static void sight(GuiGraphics g, Font font, int sw, int sh) {
        int size = sh;
        int x0 = (sw - size) / 2;
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(SIGHT, x0, 0, 0, 0, size, size, size, size);
        g.fill(0, 0, x0, sh, 0xFF050505);
        g.fill(x0 + size, 0, sw, sh, 0xFF050505);
        String z = String.format("%.1fx", VehicleViews.zoom());
        int zx = x0 + size / 2 + size / 4, zy = sh / 2 + size / 4;
        g.drawString(font, z, zx, zy, 0xFFE8B13A, false);
        Component hint = Component.translatable("hud.tacztycoon.vehicle_zoom");
        int hx = Math.min(zx + font.width(z) / 2 - font.width(hint) / 2, x0 + size - 8 - font.width(hint));
        g.drawString(font, hint, Math.max(hx, x0 + size / 2 + 8), zy + 11, 0xFF8A8070, false);
    }

    /** The driver's periscope: a wide vision slit in a dark armoured frame. */
    private static void periscope(GuiGraphics g, int sw, int sh) {
        int top = Math.round(sh * 0.2F);
        int bottom = Math.round(sh * 0.74F);
        g.fill(0, 0, sw, top, 0xF0080A08);
        g.fill(0, bottom, sw, sh, 0xF0080A08);
        g.fillGradient(0, top, sw, top + 10, 0xC0080A08, 0x00080A08);
        g.fillGradient(0, bottom - 10, sw, bottom, 0x00080A08, 0xC0080A08);
        g.fill(0, top, sw, top + 1, 0xFF3A4130);
        g.fill(0, bottom - 1, sw, bottom, 0xFF3A4130);
        // the slit's frame posts
        int post = Math.max(6, sw / 60);
        g.fill(0, top, post, bottom, 0xF0101410);
        g.fill(sw - post, top, sw, bottom, 0xF0101410);
    }

    /** Where the barrel really points (the turret lags behind your view while it traverses), and the reload. */
    private static void aimMarker(GuiGraphics g, Font font, VehicleEntity v, int sw, int sh, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (!VehicleClient.crewsWeapon(mc.player, v)) {
            return;
        }
        int seat = v.seatOf(mc.player);
        String role = seat < v.seats().size() ? v.seats().get(seat).role() : "driver";
        int wi = 0;
        if (role.equals("commander")) {
            for (int i = 0; i < v.weapons().size(); i++) {
                if (v.weapons().get(i).part().equals("cmg")) {
                    wi = i;
                }
            }
        }
        if (wi >= v.weapons().size()) {
            return;
        }
        VehicleGeometry.Weapon wp = v.weapons().get(wi);
        net.minecraft.world.phys.Vec3 m = v.muzzle(wp);
        net.minecraft.world.phys.Vec3 d = v.aimDir(wp);
        net.minecraft.world.phys.Vec3 end = m.add(d.scale(220.0D));
        net.minecraft.world.phys.BlockHitResult hit = v.level().clip(new net.minecraft.world.level.ClipContext(m, end,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, v));
        net.minecraft.world.phys.Vec3 at = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? end : hit.getLocation();
        float[] sp = project(at, sw, sh);
        if (sp == null) {
            return;
        }
        int x = Math.round(sp[0]), y = Math.round(sp[1]);
        boolean onTarget = Math.abs(x - sw / 2) <= 3 && Math.abs(y - sh / 2) <= 3;
        int col = onTarget ? 0xFF7CE07C : 0xFFE8B13A;
        boolean inSight = VehicleViews.localKind() == VehicleViews.Kind.SIGHT;
        if (inSight) {
            // the reticle is the cross; this just marks where the round really lands
            g.fill(x - 1, y - 1, x + 2, y + 2, 0xC0101010);
            g.fill(x, y, x + 1, y + 1, col);
        } else {
            // a broken ring
            int r = 6;
            g.fill(x - r, y - 1, x - 2, y, col);
            g.fill(x + 3, y - 1, x + r + 1, y, col);
            g.fill(x, y - r, x + 1, y - 2, col);
            g.fill(x, y + 3, x + 1, y + r + 1, col);
        }
        if (inSight) {
            // the gun's state sits in the sight's lower left, opposite the magnification
            x = (sw - sh) / 2 + sh / 4 + 12;
            y = sh / 2 + sh / 4 - 9;
        }
        // reload: a bar under the marker that fills; READY when it is
        VehicleType.Gun gun = VehicleType.Gun.of(wp.kind());
        if (wi == 0 && gun == VehicleType.Gun.CANNON) {
            int rl = v.reload();
            if (rl > 0) {
                float f = 1.0F - rl / (float) gun.cooldown;
                g.fill(x - 12, y + 10, x + 12, y + 12, 0xA0101010);
                g.fill(x - 12, y + 10, x - 12 + Math.round(24 * f), y + 12, 0xFFE8B13A);
            } else {
                Component ready = Component.translatable("hud.tacztycoon.vehicle_ready");
                g.drawString(font, ready, x - font.width(ready) / 2, y + 9, 0xFF7CE07C, false);
            }
        }
    }

    /** World point to screen (GUI pixels), or null when behind the camera. */
    @javax.annotation.Nullable
    static float[] project(net.minecraft.world.phys.Vec3 world, int sw, int sh) {
        net.minecraft.client.Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        net.minecraft.world.phys.Vec3 rel = world.subtract(cam.getPosition());
        org.joml.Vector3f f = cam.getLookVector(), u = cam.getUpVector(), l = cam.getLeftVector();
        double z = rel.x * f.x() + rel.y * f.y() + rel.z * f.z();
        if (z < 0.2D) {
            return null;
        }
        double x = rel.x * l.x() + rel.y * l.y() + rel.z * l.z();
        double y = rel.x * u.x() + rel.y * u.y() + rel.z * u.z();
        double focal = (sh / 2.0D) / Math.tan(Math.toRadians(VehicleViews.lastFov() / 2.0D));
        return new float[]{(float) (sw / 2.0D - x / z * focal), (float) (sh / 2.0D - y / z * focal)};
    }

    /** Which way the hull and the turret point, seen from above with your view straight up. */
    private static void compass(GuiGraphics g, VehicleEntity v, int x, int y, float pt) {
        int s = 44;
        g.fill(x, y, x + s, y + s, 0xB0101410);
        g.fill(x, y, x + s, y + 1, 0xFF3A4130);
        g.fill(x, y + s - 1, x + s, y + s, 0xFF3A4130);
        float camYaw = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
        float hull = net.minecraft.util.Mth.rotLerp(pt, v.yRotO, v.getYRot());
        float turret = net.minecraft.util.Mth.rotLerp(pt, v.prevTurretYaw, v.turretYaw());
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + s / 2.0F, y + s / 2.0F + 1.0F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(hull - camYaw));
        // hull outline, running gear down the sides, the bow marked
        g.fill(-9, -14, 9, 14, 0xFF1B2214);
        g.fill(-8, -13, 8, 13, 0xFF6B8F3A);
        g.fill(-9, -13, -6, 13, 0xFF2E3A22);
        g.fill(6, -13, 9, 13, 0xFF2E3A22);
        g.fill(-3, -13, 3, -10, 0xFFE8E0C8);
        if (v.type().part("turret") != null) {
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(turret));
            g.fill(-5, -4, 5, 6, 0xFF1B2214);
            g.fill(-4, -3, 4, 5, 0xFFB8C890);
            g.fill(-1, -19, 1, -3, 0xFFE8E0C8);
        }
        pose.popPose();
        // you: which way the camera looks
        g.fill(x + s / 2 - 2, y + 2, x + s / 2 + 3, y + 3, 0xFFE8B13A);
        g.fill(x + s / 2, y + 3, x + s / 2 + 1, y + 6, 0xFFE8B13A);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float f, int color) {
        g.fill(x, y, x + w, y + 9, 0xFF202420);
        g.fill(x, y, x + Math.round(w * Math.max(0, Math.min(1, f))), y + 9, color);
    }
}
