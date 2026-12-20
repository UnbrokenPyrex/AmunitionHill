package com.tacztycoon.client.vehicle;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.network.VehicleControlPacket;
import com.tacztycoon.registry.ModSounds;
import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleGeometry;
import com.tacztycoon.vehicle.VehicleType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Driving controls, crew fire buttons, seat switching and the engine sound. */
public final class VehicleClient {
    public static final KeyMapping SWITCH_SEAT = new KeyMapping("key.tacztycoon.switch_seat", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.tacztycoon");
    private static int lastButtons;

    private VehicleClient() {
    }

    public static void init() {
        VehicleEntity.ClientHooks.install(VehicleClient::readInput, VehicleClient::engine);
        VehicleEntity.ClientHooks.installFired(VehicleClient::fired);
    }

    /**
     * A weapon fired (every client near the vehicle): the muzzle blast. The tank gun gets a white flash, a cone of
     * smoke down the line of fire, side jets from the muzzle brake and a ring of dust thrown off the ground around the
     * hull; the autocannon a short flash and smoke; machine guns a flicker.
     */
    static void fired(VehicleEntity v, int i) {
        if (i >= v.weapons().size()) {
            return;
        }
        VehicleGeometry.Weapon w = v.weapons().get(i);
        VehicleType.Gun g = VehicleType.Gun.of(w.kind());
        net.minecraft.world.level.Level lvl = v.level();
        net.minecraft.util.RandomSource r = lvl.random;
        net.minecraft.world.phys.Vec3 m = v.muzzle(w);
        net.minecraft.world.phys.Vec3 d = v.aimDir(w);
        net.minecraft.world.phys.Vec3 side = new net.minecraft.world.phys.Vec3(d.z, 0, -d.x).normalize();
        switch (g) {
            case CANNON -> {
                // seen from inside (any crew seat, first person) the cloud starts further out and is lighter, so it
                // clears the sight instead of filling it with smoke sprites; the HUD's haze does the rest
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                VehicleViews.Kind seen = mc.player != null && mc.player.getVehicle() == v && mc.options.getCameraType().isFirstPerson()
                        ? VehicleViews.localKind() : null;
                boolean inside = seen == VehicleViews.Kind.SIGHT || seen == VehicleViews.Kind.PERISCOPE;
                lvl.addParticle(net.minecraft.core.particles.ParticleTypes.FLASH, m.x, m.y, m.z, 0, 0, 0);
                if (!inside) {
                    lvl.addParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, m.x + d.x * 0.8, m.y + d.y * 0.8, m.z + d.z * 0.8, 0, 0, 0);
                }
                for (int k = 0; k < (inside ? 0 : 10); k++) {
                    double sp = 0.2D + r.nextDouble() * 0.5D;
                    lvl.addParticle(net.minecraft.core.particles.ParticleTypes.FLAME, m.x, m.y, m.z,
                            d.x * sp + r.nextGaussian() * 0.04, d.y * sp + r.nextGaussian() * 0.04, d.z * sp + r.nextGaussian() * 0.04);
                }
                // through the glass the blast is the haze the HUD draws; the cloud is for everyone looking on
                int puffs = inside ? 0 : 34;
                double out = 0.0D;
                for (int k = 0; k < puffs; k++) {
                    double sp = (inside ? 0.35D : 0.12D) + r.nextDouble() * 0.6D;
                    double j = 0.28D;
                    boolean light = inside || k % 3 == 0;
                    lvl.addParticle(light ? net.minecraft.core.particles.ParticleTypes.CLOUD : net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                            m.x + d.x * out, m.y + d.y * out, m.z + d.z * out,
                            (d.x + r.nextGaussian() * j) * sp, (d.y + r.nextGaussian() * j) * sp + 0.02, (d.z + r.nextGaussian() * j) * sp);
                }
                // muzzle brake: two jets out sideways
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    for (int k = 0; k < (inside ? 0 : 8); k++) {
                        double sp = 0.25D + r.nextDouble() * 0.35D;
                        lvl.addParticle(net.minecraft.core.particles.ParticleTypes.POOF, m.x, m.y, m.z,
                                side.x * sgn * sp + d.x * 0.1, r.nextGaussian() * 0.03, side.z * sgn * sp + d.z * 0.1);
                    }
                }
                // the blast lifts dust off the ground all round the hull
                net.minecraft.core.BlockPos below = net.minecraft.core.BlockPos.containing(v.getX(), v.getY() - 0.2D, v.getZ());
                net.minecraft.world.level.block.state.BlockState st = lvl.getBlockState(below);
                net.minecraft.core.particles.ParticleOptions dust = st.isAir() || st.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE
                        ? net.minecraft.core.particles.ParticleTypes.POOF
                        : new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st);
                double rad = v.type().width * 0.9D;
                for (int k = 0; k < 48; k++) {
                    double a = r.nextDouble() * Math.PI * 2.0D;
                    double cx = Math.cos(a), cz = Math.sin(a);
                    lvl.addParticle(dust, v.getX() + cx * rad, v.getY() + 0.15D, v.getZ() + cz * rad, cx * 0.35D, 0.06D, cz * 0.35D);
                }
                VehicleViews.nearbyShot(v, 1.0F);
            }
            case AUTOCANNON -> {
                for (int k = 0; k < 4; k++) {
                    double sp = 0.15D + r.nextDouble() * 0.3D;
                    lvl.addParticle(net.minecraft.core.particles.ParticleTypes.FLAME, m.x, m.y, m.z, d.x * sp, d.y * sp, d.z * sp);
                }
                for (int k = 0; k < 6; k++) {
                    double sp = 0.08D + r.nextDouble() * 0.25D;
                    lvl.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, m.x, m.y, m.z,
                            (d.x + r.nextGaussian() * 0.2) * sp, (d.y + r.nextGaussian() * 0.2) * sp + 0.01, (d.z + r.nextGaussian() * 0.2) * sp);
                }
                VehicleViews.nearbyShot(v, 0.3F);
            }
            default -> {
                lvl.addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, m.x, m.y, m.z, d.x * 0.12, d.y * 0.12, d.z * 0.12);
                if (r.nextInt(3) == 0) {
                    lvl.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, m.x, m.y, m.z, d.x * 0.05, 0.01, d.z * 0.05);
                }
                VehicleViews.nearbyShot(v, g == VehicleType.Gun.HMG ? 0.1F : 0.05F);
            }
        }
    }

    static void readInput(VehicleEntity v) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || v.getControllingPassenger() != p) {
            v.setInput(0, 0, true);
            return;
        }
        float throttle = (p.input.up ? 1.0F : 0.0F) - (p.input.down ? 1.0F : 0.0F);
        float steer = (p.input.left ? 1.0F : 0.0F) - (p.input.right ? 1.0F : 0.0F);
        v.setInput(throttle, steer, p.input.jumping);
    }

    /** True when the player's seat works a weapon, so their mouse buttons fire it instead of hitting and using items. */
    public static boolean crewsWeapon(LocalPlayer p, VehicleEntity v) {
        int seat = v.seatOf(p);
        if (seat >= v.seats().size()) {
            return false;
        }
        String role = v.seats().get(seat).role();
        if (role.equals("commander")) {
            return v.type().part("cmg") != null;
        }
        if (role.equals("gunner")) {
            return !v.weapons().isEmpty();
        }
        if (role.equals("driver")) {
            int g = v.seatIndex("gunner");
            return !v.weapons().isEmpty() && (g < 0 || v.inSeat(g) == null);
        }
        return false;
    }

    static void engine(VehicleEntity v) {
        boolean running = v.isZombie() || v.getControllingPassenger() != null || Math.abs(v.speed()) > 0.01D;
        if (!running) {
            return;
        }
        if (!(v.engineSound() instanceof EngineAudio a) || a.stopped()) {
            v.setEngineSound(new EngineAudio(v));
        }
        ((EngineAudio) v.engineSound()).tick();
        exhaust(v);
    }

    /** Where each vehicle's exhaust comes out (vehicle frame: +x left, +z forward) and which way it blows. */
    private static final java.util.Map<String, double[][]> EXHAUSTS = java.util.Map.of(
            // x, y, z, dx, dy, dz
            "battle_tank", new double[][]{{1.15, 1.72, -3.55, 0.0, 0.05, -0.12}, {-1.15, 1.72, -3.55, 0.0, 0.05, -0.12}},
            "apc", new double[][]{{-1.62, 1.55, -2.6, -0.1, 0.06, -0.04}},
            "utility_truck", new double[][]{{0.85, 0.48, -2.66, 0.0, 0.0, -0.1}},
            "technical", new double[][]{{0.7, 0.42, -2.58, 0.0, 0.0, -0.1}});

    /** Diesel smoke (a thick puff when it pulls away) and dust and clods thrown up behind the tracks or wheels. */
    static void exhaust(VehicleEntity v) {
        net.minecraft.world.level.Level lvl = v.level();
        net.minecraft.util.RandomSource r = lvl.random;
        double sp = Math.abs(v.seenSpeed());
        float thr = v.getControllingPassenger() == Minecraft.getInstance().player ? Math.abs(v.throttleNow) : (v.pulling() > 0.25F ? 1.0F : 0.0F);
        boolean heavy = v.type().tracked || v.type() == com.tacztycoon.vehicle.VehicleType.APC;
        double[][] pts = EXHAUSTS.get(v.type().id);
        if (pts != null && !v.isInWater()) {
            // working hard (throttle on, still slow) = black smoke; cruising = a thin grey wisp now and then
            boolean pulling = (thr > 0.1F && sp < v.type().maxSpeed * 0.55D) || v.pulling() > 0.6F;
            int every = pulling ? 1 : thr > 0.1F ? 3 : 7;
            if (v.tickCount % every == 0) {
                for (double[] e : pts) {
                    net.minecraft.world.phys.Vec3 at = v.partTransformWorld(e[0], e[1], e[2]);
                    net.minecraft.world.phys.Vec3 dir = v.dirWorld(e[3], e[4], e[5]);
                    net.minecraft.core.particles.ParticleOptions kind = pulling && heavy
                            ? net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE : net.minecraft.core.particles.ParticleTypes.SMOKE;
                    lvl.addParticle(kind, at.x, at.y, at.z, dir.x + r.nextGaussian() * 0.01, dir.y + 0.02, dir.z + r.nextGaussian() * 0.01);
                }
            }
        }
        // ground thrown up behind the running gear
        if (sp > 0.08D && v.onGround()) {
            net.minecraft.core.BlockPos below = net.minecraft.core.BlockPos.containing(v.getX(), v.getY() - 0.2D, v.getZ());
            net.minecraft.world.level.block.state.BlockState st = lvl.getBlockState(below);
            if (!st.isAir() && st.getRenderShape() != net.minecraft.world.level.block.RenderShape.INVISIBLE) {
                net.minecraft.core.particles.BlockParticleOption dust =
                        new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st);
                double half = v.type().width * 0.42D;
                int n = (int) Math.min(4, Math.round(sp * (heavy ? 9.0D : 5.0D)));
                double back = v.seenSpeed() > 0 ? -1.0D : 1.0D;
                for (int k = 0; k < n; k++) {
                    double side = (k % 2 == 0 ? 1 : -1) * half;
                    net.minecraft.world.phys.Vec3 at = v.partTransformWorld(side, 0.15D, back * (v.type().width * 0.95D));
                    net.minecraft.world.phys.Vec3 kick = v.dirWorld(r.nextGaussian() * 0.05D, 0.12D + r.nextDouble() * 0.12D, back * (0.08D + sp * 0.3D));
                    lvl.addParticle(dust, at.x, at.y, at.z, kick.x, kick.y, kick.z);
                }
            }
        }
    }

    /**
     * A vehicle's running sound: an idle loop and a working loop crossfaded by a smoothed "rpm" (throttle and speed),
     * track clatter on tanks with speed, and the turret motor while it traverses. Each layer fades with distance on its
     * own curve (heavy vehicles carry further), so a tank is heard coming from 70 blocks.
     */
    static final class EngineAudio {
        private final VehicleEntity v;
        private final Loop idle;
        private final Loop work;
        private final Loop tracks;
        private final Loop servo;
        private float rpm;
        private float servoLevel;

        EngineAudio(VehicleEntity v) {
            this.v = v;
            boolean tank = v.type() == VehicleType.BATTLE_TANK;
            boolean apc = v.type() == VehicleType.APC;
            net.minecraft.sounds.SoundEvent idleEv = tank ? ModSounds.ENGINE_TANK.get() : apc ? ModSounds.ENGINE_DIESEL.get() : ModSounds.ENGINE_TRUCK.get();
            net.minecraft.sounds.SoundEvent workEv = tank ? ModSounds.ENGINE_TANK_DRIVE.get() : apc ? ModSounds.ENGINE_DIESEL_DRIVE.get() : ModSounds.ENGINE_TRUCK.get();
            idle = Loop.start(v, idleEv);
            work = Loop.start(v, workEv);
            tracks = v.type().tracked ? Loop.start(v, ModSounds.TRACKS.get()) : null;
            servo = v.type().part("turret") != null && (tank || apc) ? Loop.start(v, ModSounds.TURRET_SERVO.get()) : null;
        }

        boolean stopped() {
            return idle.isStopped();
        }

        void tick() {
            double max = v.type().maxSpeed;
            double moving = Math.hypot(v.getX() - v.xo, v.getZ() - v.zo);
            float speedFrac = (float) Mth.clamp((v.isControlledByLocalInstance() ? Math.abs(v.speed()) : moving) / max, 0.0D, 1.0D);
            float load = Math.max(speedFrac, Math.abs(v.throttleNow) * 0.8F);
            rpm += (load - rpm) * (load > rpm ? 0.12F : 0.06F);
            float range = switch (v.type()) {
                case BATTLE_TANK -> 72.0F;
                case APC -> 56.0F;
                default -> 40.0F;
            };
            // a notch under full scale: the engine runs all the time, so it should sit under the guns, not over them
            float near = distanceGain(range) * 0.75F;
            // trucks have one engine recording: it just revs up; armour crossfades idle into a working engine
            boolean single = v.type() == VehicleType.UTILITY_TRUCK || v.type() == VehicleType.TECHNICAL;
            idle.set(near * (single ? 0.85F : 0.9F - rpm * 0.55F), 0.92F + rpm * (single ? 0.55F : 0.2F));
            work.set(single ? 0.0F : near * (0.1F + rpm * 0.9F), 0.85F + rpm * 0.35F);
            if (tracks != null) {
                tracks.set(near * Mth.clamp(speedFrac * 1.4F, 0.0F, 1.0F), 0.75F + speedFrac * 0.45F);
            }
            if (servo != null) {
                float turn = Math.abs(Mth.wrapDegrees(v.turretYaw() - v.prevTurretYaw)) + Math.abs(v.gunPitch() - v.prevGunPitch) * 0.6F;
                float want = Mth.clamp(turn / Math.max(0.5F, v.type().turretSpeed), 0.0F, 1.0F);
                servoLevel += (want - servoLevel) * 0.35F;
                servo.set(distanceGain(20.0F) * servoLevel * 0.55F, 0.85F + servoLevel * 0.3F);
            }
        }

        private float distanceGain(float range) {
            net.minecraft.client.Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            double d = cam.getPosition().distanceTo(v.position());
            float f = (float) Mth.clamp(1.0D - d / range, 0.0D, 1.0D);
            return f * f * (3.0F - 2.0F * f);
        }
    }

    /** One looping layer at the vehicle; the owner sets its level and pitch every tick. Distance is handled by the owner. */
    static final class Loop extends AbstractTickableSoundInstance {
        private final VehicleEntity v;
        private float wantVol;
        private float wantPitch = 1.0F;

        private Loop(VehicleEntity v, net.minecraft.sounds.SoundEvent ev) {
            super(ev, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.v = v;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.x = v.getX();
            this.y = v.getY();
            this.z = v.getZ();
        }

        static Loop start(VehicleEntity v, net.minecraft.sounds.SoundEvent ev) {
            Loop l = new Loop(v, ev);
            Minecraft.getInstance().getSoundManager().play(l);
            return l;
        }

        void set(float vol, float pitch) {
            wantVol = vol;
            wantPitch = pitch;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            boolean running = v.isZombie() || v.getControllingPassenger() != null || Math.abs(v.speed()) > 0.01D
                    || Math.hypot(v.getX() - v.xo, v.getZ() - v.zo) > 0.01D;
            if (v.isRemoved() || !running) {
                stop();
                return;
            }
            this.x = v.getX();
            this.y = v.getY() + 1.0D;
            this.z = v.getZ();
            this.volume += (Math.max(0.0005F, wantVol) - this.volume) * 0.3F;
            this.pitch += (wantPitch - this.pitch) * 0.3F;
        }
    }

    @Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        private ModBus() {
        }

        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(SWITCH_SEAT);
        }
    }

    @Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
    public static final class ForgeBus {
        private ForgeBus() {
        }

        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || !(p.getVehicle() instanceof VehicleEntity v)) {
                lastButtons = 0;
                while (SWITCH_SEAT.consumeClick()) {
                    // nothing to switch outside a vehicle
                }
                return;
            }
            int bits = 0;
            if (mc.screen == null && crewsWeapon(p, v)) {
                if (mc.options.keyAttack.isDown()) {
                    bits |= 1;
                }
                if (mc.options.keyUse.isDown()) {
                    bits |= 2;
                }
            }
            boolean sw = false;
            while (SWITCH_SEAT.consumeClick()) {
                sw = true;
            }
            if (sw) {
                TycoonNetwork.sendToServer(new VehicleControlPacket(bits | 4));
                lastButtons = bits;
            } else if (bits != lastButtons) {
                TycoonNetwork.sendToServer(new VehicleControlPacket(bits));
                lastButtons = bits;
            }
        }

        /**
         * Third person in a vehicle: pull the camera further back and up than the vanilla 4 blocks, so it sits behind
         * the vehicle instead of inside its hull. Camera#move and #getMaxZoom are protected: reached by reflection.
         */
        @SubscribeEvent
        public static void onCamera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
            net.minecraft.client.Camera cam = event.getCamera();
            Minecraft mc = Minecraft.getInstance();
            if (!cam.isDetached() || mc.player == null || !(mc.player.getVehicle() instanceof VehicleEntity v) || !CameraAccess.ok()) {
                return;
            }
            double want = switch (v.type()) {
                case BATTLE_TANK -> 10.0D;
                case APC -> 9.0D;
                case UTILITY_TRUCK -> 7.0D;
                default -> 6.5D;
            };
            double up = v.type() == VehicleType.BATTLE_TANK || v.type() == VehicleType.APC ? 1.6D : 1.1D;
            CameraAccess.move(cam, 0.0D, up, 0.0D);
            CameraAccess.move(cam, -CameraAccess.maxZoom(cam, want - 4.0D), 0.0D, 0.0D);
        }

        /** Crew at a gun fire it with the mouse; they don't swing at blocks or use items. */
        @SubscribeEvent
        public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null && p.getVehicle() instanceof VehicleEntity v && crewsWeapon(p, v) && (event.isAttack() || event.isUseItem())) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
        }
    }

    /** Reflection into Camera's protected move / getMaxZoom (SRG names; remapped in a dev environment). */
    static final class CameraAccess {
        private static java.lang.reflect.Method move;
        private static java.lang.reflect.Method zoom;
        private static boolean failed;

        static boolean ok() {
            if (move == null && !failed) {
                try {
                    move = net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(net.minecraft.client.Camera.class, "m_90568_",
                            double.class, double.class, double.class);
                    zoom = net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(net.minecraft.client.Camera.class, "m_90566_",
                            double.class);
                } catch (RuntimeException e) {
                    failed = true;
                    TaczTycoon.LOGGER.info("TaCZ Tycoon: vehicle camera distance not available ({})", e.toString());
                }
            }
            return !failed && move != null && zoom != null;
        }

        static void move(net.minecraft.client.Camera cam, double z, double y, double x) {
            try {
                move.invoke(cam, z, y, x);
            } catch (ReflectiveOperationException e) {
                failed = true;
            }
        }

        static double maxZoom(net.minecraft.client.Camera cam, double d) {
            try {
                return (double) zoom.invoke(cam, d);
            } catch (ReflectiveOperationException e) {
                failed = true;
                return 0.0D;
            }
        }
    }

    /** Text for the HUD: the weapon's name key. */
    static String weaponKey(VehicleGeometry.Weapon w) {
        return "vehicle.tacztycoon.weapon." + w.name();
    }
}
