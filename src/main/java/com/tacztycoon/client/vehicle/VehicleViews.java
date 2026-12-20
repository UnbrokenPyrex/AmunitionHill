package com.tacztycoon.client.vehicle;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleGeometry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * Where each crew member's eyes are in first person, and what they look through.
 * <p>
 * A seated player's eyes would otherwise be 1.6 blocks above the seat: through the tank's deck beside the barrel,
 * through the turret roof, inside the commander's machine gun, against the technical's cab roof. Each seat gets an eye
 * point instead, outside the armour or under the roof: the driver looks out of a periscope over the glacis, the gunner
 * through a zoomable sight beside the gun (scroll to zoom), the commander from the cupola behind his machine gun, truck
 * crews from inside the cab or standing behind the pintle gun, APC passengers out of the roof hatches.
 * <p>
 * The camera follows the eye with the ride smoothing and the hull's lean, shakes when the guns fire, and the crew's
 * hands and held items are hidden. A barrel sitting right in front of the eye is not drawn for that player.
 */
public final class VehicleViews {
    public enum Kind { OPEN, HATCH, PERISCOPE, SIGHT }

    /** An eye point in the vehicle frame at rest; on "turret" it turns with the turret. */
    public record Eye(String part, double x, double y, double z, Kind kind) {
    }

    private static final Map<String, List<Eye>> EYES = Map.of(
            "battle_tank", List.of(
                    new Eye("hull", -0.52, 1.92, 3.05, Kind.PERISCOPE),
                    new Eye("turret", 0.5, 2.36, 1.5, Kind.SIGHT),
                    new Eye("turret", -0.72, 3.2, -1.18, Kind.HATCH)),
            "apc", List.of(
                    new Eye("hull", 0.62, 2.42, 2.3, Kind.PERISCOPE),
                    new Eye("turret", 0.44, 2.86, 0.95, Kind.SIGHT),
                    new Eye("hull", 0.6, 2.95, -1.0, Kind.HATCH),
                    new Eye("hull", -0.6, 2.95, -1.0, Kind.HATCH),
                    new Eye("hull", 0.6, 2.95, -1.8, Kind.HATCH),
                    new Eye("hull", -0.6, 2.95, -1.8, Kind.HATCH),
                    new Eye("hull", 0.6, 2.95, -2.6, Kind.HATCH),
                    new Eye("hull", -0.6, 2.95, -2.6, Kind.HATCH)),
            "utility_truck", List.of(
                    new Eye("hull", 0.45, 1.55, 0.35, Kind.OPEN),
                    new Eye("turret", 0.0, 3.0, -1.0, Kind.OPEN),
                    new Eye("hull", -0.45, 1.55, 0.35, Kind.OPEN),
                    new Eye("hull", 0.45, 1.55, -0.72, Kind.OPEN),
                    new Eye("hull", -0.45, 1.55, -0.72, Kind.OPEN)),
            "technical", List.of(
                    new Eye("hull", 0.42, 1.42, 0.42, Kind.OPEN),
                    new Eye("turret", 0.0, 2.52, -2.62, Kind.OPEN),
                    new Eye("hull", -0.42, 1.42, 0.42, Kind.OPEN)));

    /** Gunner's sight magnification, cycled with the scroll wheel. */
    private static final float[] ZOOMS = {1.0F, 2.5F, 5.0F};
    private static int zoom;
    /** Last field of view the game used (for the HUD to put markers on the world). */
    private static double lastFov = 70.0D;
    /** Camera shake from guns firing nearby (any vehicle). */
    private static float worldShake;
    /** Smoke and dust thrown up in front of your own vision block when your vehicle's big gun fires, fading. */
    private static float haze, prevHaze;
    /** The seat the local player had last tick, to face the driver forward when they take the wheel. */
    private static int lastSeat = -1;
    private static int lastVehicle = -1;

    private VehicleViews() {
    }

    @Nullable
    public static Eye eye(VehicleEntity v, int seat) {
        List<Eye> list = EYES.get(v.type().id);
        return list != null && seat >= 0 && seat < list.size() ? list.get(seat) : null;
    }

    /** The local player's seat view, when riding in first person. */
    @Nullable
    public static Eye localView() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(p.getVehicle() instanceof VehicleEntity v) || !mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        return eye(v, v.seatOf(p));
    }

    public static Kind localKind() {
        Eye e = localView();
        return e == null ? null : e.kind();
    }

    public static float zoom() {
        return localKind() == Kind.SIGHT ? ZOOMS[zoom] : 1.0F;
    }

    public static double lastFov() {
        return lastFov;
    }

    /** The local player's eye on this vehicle (vehicle frame, before the lean), or null if they are not in it in first person. */
    @Nullable
    public static Vec3 localEye(VehicleEntity v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getVehicle() != v || !mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        int seat = v.seatOf(mc.player);
        Eye e = eye(v, seat);
        if (e == null) {
            return null;
        }
        Vec3 p = new Vec3(e.x(), e.y(), e.z());
        return e.part().equals("turret") ? v.partTransform("turret", p, false) : p;
    }

    /** True if a part should not be drawn because it sits right in front of the local crew member's eye. */
    public static boolean hides(VehicleEntity v, String part, @Nullable Vec3 eye) {
        if (eye == null || !part.equals("gun") || v.weapons().isEmpty()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        int seat = mc.player != null ? v.seatOf(mc.player) : -1;
        if (seat >= 0 && seat < v.seats().size() && v.seats().get(seat).role().equals("commander")) {
            return false;
        }
        VehicleGeometry.Part gun = v.type().part("gun");
        if (gun == null) {
            return false;
        }
        Vec3 a = v.partTransform("gun", new Vec3(gun.x(), gun.y(), gun.z()), false);
        VehicleGeometry.Weapon w = v.weapons().get(0);
        Vec3 b = v.partTransform(w.part(), new Vec3(w.x(), w.y(), w.z()), false);
        return distToSegment(eye, a, b) < 0.8D;
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = ab.lengthSqr() < 1e-6 ? 0.0D : Mth.clamp(p.subtract(a).dot(ab) / ab.lengthSqr(), 0.0D, 1.0D);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    /** World position of an eye at this frame: turret, lean, hull yaw, ride smoothing. */
    public static Vec3 eyeWorld(VehicleEntity v, Eye e, float pt) {
        Vec3 p = new Vec3(e.x(), e.y(), e.z());
        if (e.part().equals("turret")) {
            VehicleGeometry.Part t = v.type().part("turret");
            if (t != null) {
                float ty = Mth.rotLerp(pt, v.prevTurretYaw, v.turretYaw());
                Vec3 piv = new Vec3(t.x(), t.y(), t.z());
                p = rotY(p.subtract(piv), -ty).add(piv);
            }
        }
        float pitch = Mth.lerp(pt, v.prevTiltPitch, v.tiltPitch) + Mth.lerp(pt, v.prevSquat, v.squat);
        float roll = Mth.lerp(pt, v.prevTiltRoll, v.tiltRoll);
        p = rotZ(rotX(p, -pitch), roll);
        float yaw = Mth.rotLerp(pt, v.yRotO, v.getYRot());
        p = rotY(p, -yaw);
        double x = Mth.lerp(pt, v.xo, v.getX());
        double y = Mth.lerp(pt, v.yo, v.getY()) + v.rideOffset(pt);
        double z = Mth.lerp(pt, v.zo, v.getZ());
        return new Vec3(x + p.x, y + p.y, z + p.z);
    }

    static Vec3 rotY(Vec3 v, float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
    }

    static Vec3 rotX(Vec3 v, float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
    }

    static Vec3 rotZ(Vec3 v, float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
    }

    /** A gun fired somewhere: shake the local camera if it is close (everyone near a tank gun feels it). */
    static void nearbyShot(VehicleEntity v, float strength) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double d = mc.player.distanceTo(v);
        float s = mc.player.getVehicle() == v ? strength : strength * (float) Mth.clamp(1.0D - d / 28.0D, 0.0D, 1.0D) * 0.6F;
        worldShake = Math.max(worldShake, s);
        if (mc.player.getVehicle() == v && strength >= 1.0F) {
            haze = 1.0F;
            prevHaze = 1.0F;
        }
    }

    /** How much blast haze to draw over the view now (0 to 1). */
    public static float haze(float pt) {
        return Mth.lerp(pt, prevHaze, haze);
    }

    /** Getting into the driver's seat (or switching to it) points your view down the hull, so W goes where you look. */
    private static void faceForwardOnTakingTheWheel() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !(p.getVehicle() instanceof VehicleEntity v)) {
            lastSeat = -1;
            lastVehicle = -1;
            return;
        }
        int seat = v.seatOf(p);
        if (seat != lastSeat || v.getId() != lastVehicle) {
            lastSeat = seat;
            lastVehicle = v.getId();
            if (seat == 0 && seat < v.seats().size() && v.seats().get(0).role().equals("driver")) {
                p.setYRot(v.getYRot());
                p.yRotO = v.getYRot();
                p.setYHeadRot(v.getYRot());
                p.setXRot(8.0F);
                p.xRotO = 8.0F;
            }
        }
    }

    @Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
    public static final class Events {
        private Events() {
        }

        /** First person in a vehicle: move the camera to the seat's eye; shake and lean with the ride. */
        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
            Minecraft mc = Minecraft.getInstance();
            Camera cam = event.getCamera();
            float pt = (float) event.getPartialTick();
            float shake = worldShake;
            if (shake > 0.01F) {
                float t = (mc.player != null ? mc.player.tickCount : 0) + pt;
                event.setPitch(event.getPitch() + Mth.sin(t * 9.1F) * shake * 1.6F);
                event.setYaw(event.getYaw() + Mth.sin(t * 7.3F + 1.1F) * shake * 1.1F);
            }
            if (cam.isDetached() || mc.player == null || !(mc.player.getVehicle() instanceof VehicleEntity v)) {
                return;
            }
            Eye e = eye(v, v.seatOf(mc.player));
            if (e == null || !VehicleClient.CameraAccess.ok()) {
                return;
            }
            Vec3 want = eyeWorld(v, e, pt);
            Vec3 d = want.subtract(cam.getPosition());
            org.joml.Vector3f f = cam.getLookVector(), u = cam.getUpVector(), l = cam.getLeftVector();
            VehicleClient.CameraAccess.move(cam, d.x * f.x() + d.y * f.y() + d.z * f.z(), d.x * u.x() + d.y * u.y() + d.z * u.z(),
                    d.x * l.x() + d.y * l.y() + d.z * l.z());
            // the gunner's sight is stabilised; everyone else feels the hull roll a little
            if (e.kind() != Kind.SIGHT) {
                event.setRoll(event.getRoll() + Mth.lerp(pt, v.prevTiltRoll, v.tiltRoll) * 0.5F);
            }
        }

        @SubscribeEvent
        public static void onFov(ViewportEvent.ComputeFov event) {
            float z = zoom();
            if (z > 1.0F) {
                event.setFOV(event.getFOV() / z);
            }
            lastFov = event.getFOV();
        }

        /** The gunner's sight zooms with the scroll wheel (the hotbar does nothing in that seat anyway). */
        @SubscribeEvent
        public static void onScroll(InputEvent.MouseScrollingEvent event) {
            if (Minecraft.getInstance().screen == null && localKind() == Kind.SIGHT) {
                zoom = Mth.clamp(zoom + (event.getScrollDelta() > 0 ? 1 : -1), 0, ZOOMS.length - 1);
                event.setCanceled(true);
            }
        }

        /** Crew at a gun or the wheel have their hands on the controls, not on a held item. */
        @SubscribeEvent
        public static void onHand(RenderHandEvent event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p != null && p.getVehicle() instanceof VehicleEntity v) {
                int seat = v.seatOf(p);
                String role = seat < v.seats().size() ? v.seats().get(seat).role() : "passenger";
                if (!role.equals("passenger")) {
                    event.setCanceled(true);
                }
            }
        }

        /** The sight has its own reticle. */
        @SubscribeEvent
        public static void onOverlay(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) {
            if (event.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id())
                    && localKind() == Kind.SIGHT) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
            if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                worldShake *= 0.78F;
                if (worldShake < 0.01F) {
                    worldShake = 0.0F;
                }
                prevHaze = haze;
                haze = haze > 0.02F ? haze * 0.86F : 0.0F;
                faceForwardOnTakingTheWheel();
                if (localKind() != Kind.SIGHT) {
                    zoom = 0;
                }
            }
        }
    }
}
