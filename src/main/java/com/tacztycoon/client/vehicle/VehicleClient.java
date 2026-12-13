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
        if (v.isZombie() || v.getControllingPassenger() != null || v.speed() != 0) {
            if (!(v.engineSound() instanceof EngineSound s) || s.isStopped()) {
                EngineSound s2 = new EngineSound(v);
                v.setEngineSound(s2);
                Minecraft.getInstance().getSoundManager().play(s2);
            }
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

    /** The looping engine: louder and higher as the vehicle speeds up. */
    static final class EngineSound extends AbstractTickableSoundInstance {
        private final VehicleEntity v;

        EngineSound(VehicleEntity v) {
            super(v.type() == VehicleType.BATTLE_TANK ? ModSounds.ENGINE_TANK.get() : ModSounds.ENGINE_DIESEL.get(),
                    SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.v = v;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.6F;
            this.x = v.getX();
            this.y = v.getY();
            this.z = v.getZ();
        }

        @Override
        public void tick() {
            boolean running = v.isZombie() || v.getControllingPassenger() != null || Math.abs(v.speed()) > 0.01D;
            if (v.isRemoved() || !running) {
                stop();
                return;
            }
            double rel = Mth.clamp(Math.abs(v.speed()) / v.type().maxSpeed, 0.0D, 1.0D);
            // other players' vehicles: speed comes from how far they moved
            if (!v.isControlledByLocalInstance()) {
                rel = Mth.clamp(Math.hypot(v.getX() - v.xo, v.getZ() - v.zo) / v.type().maxSpeed, 0.0D, 1.0D);
            }
            this.x = v.getX();
            this.y = v.getY();
            this.z = v.getZ();
            this.pitch = (float) (0.8D + rel * 0.55D);
            this.volume = (float) (0.55D + rel * 0.6D) * (v.type() == VehicleType.BATTLE_TANK ? 1.4F : 1.0F);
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
