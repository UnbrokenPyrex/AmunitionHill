package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.dusklegion.echo.EchoEntity;
import com.dusklegion.network.ActionPacket;
import com.dusklegion.network.BindPacket;
import com.dusklegion.network.DLNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** The keys: hold Bind on an echo, open the Legion screen, call or send back the whole legion. */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID, value = Dist.CLIENT)
public final class BindClient {
    public static final KeyMapping BIND = new KeyMapping("key.dusklegion.bind", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X, "key.categories.dusklegion");
    public static final KeyMapping LEGION = new KeyMapping("key.dusklegion.legion", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.dusklegion");
    public static final KeyMapping TOGGLE = new KeyMapping("key.dusklegion.toggle", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O, "key.categories.dusklegion");

    /** Dash: a burst in the way you move (a step back standing still), a moment nothing can touch you. */
    public static final KeyMapping DASH = new KeyMapping("key.dusklegion.dash", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.dusklegion");

    /** Optional direct keys for the four ability slots (unbound: hold Bind and press 1-4 instead). */
    public static final KeyMapping[] ABILITY = new KeyMapping[4];

    static {
        for (int i = 0; i < ABILITY.length; i++) {
            ABILITY[i] = new KeyMapping("key.dusklegion.ability_" + (i + 1), KeyConflictContext.IN_GAME, InputConstants.UNKNOWN,
                    "key.categories.dusklegion");
        }
    }

    /** The echo the player is looking at (-1: none). */
    public static int looking = -1;
    private static boolean sent;
    private static boolean armedNow;

    /** The bind key is held (outside screens): the number keys use abilities instead of switching the hotbar. */
    public static boolean armed() {
        return armedNow;
    }

    /**
     * Before Minecraft handles its keys this tick: while Bind is held, a hotbar key (1-4) uses that ability slot and does not
     * change the selected hotbar slot. Unbound by default, the four ability keys work on their own too.
     */
    @SubscribeEvent
    public static void onClientTickStart(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START || mc.player == null || mc.level == null) {
            return;
        }
        armedNow = mc.screen == null && (BIND.isDown() || held(mc, BIND));
        for (int i = 0; i < ABILITY.length; i++) {
            boolean cast = false;
            if (armedNow) {
                while (mc.options.keyHotbarSlots[i].consumeClick()) {
                    cast = true;
                }
            }
            while (ABILITY[i].consumeClick()) {
                cast = true;
            }
            if (cast && mc.screen == null) {
                DLNetwork.sendToServer(new ActionPacket(ActionPacket.CAST, i, ActionPacket.NONE));
            }
        }
    }

    private BindClient() {
    }

    /** Hold the bind key and turn the mouse wheel: the legion changes stance (the hotbar does not move). */
    @SubscribeEvent
    public static void onScroll(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !(BIND.isDown() || held(mc, BIND)) || ClientState.profile == null
                || ClientState.profile.capacity() <= 0) {
            return;
        }
        event.setCanceled(true);
        long now = ClientState.now();
        if (now - lastScroll < 3) {
            return;
        }
        lastScroll = now;
        DLNetwork.sendToServer(new ActionPacket(ActionPacket.STANCE, event.getScrollDelta() > 0 ? 101 : 100, ActionPacket.NONE));
    }

    private static long lastScroll;

    /** Touching your own shadow is handled by the server (its gift); keep the client from guessing at the creature's own reaction. */
    @SubscribeEvent
    public static void onInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide || event.getEntity().isShiftKeyDown()) {
            return;
        }
        ClientState.Shadow info = ClientState.shadowInfo(event.getTarget().getId());
        if (info != null && info.mine() && !(event.getTarget() instanceof net.minecraft.world.entity.npc.AbstractVillager)) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null || mc.level == null) {
            return;
        }
        looking = findEcho(mc);
        // Keys another mod also uses only reach one of them through Minecraft's key handling, so each key is also read
        // straight from the keyboard: a press works whatever else shares the key.
        boolean legion = pressed(mc, LEGION, 0);
        boolean toggle = pressed(mc, TOGGLE, 1);
        while (LEGION.consumeClick()) {
            legion = true;
        }
        while (TOGGLE.consumeClick()) {
            toggle = true;
        }
        if (legion && mc.screen == null) {
            mc.setScreen(new LegionScreen());
        }
        boolean dash = pressed(mc, DASH, 2);
        while (DASH.consumeClick()) {
            dash = true;
        }
        if (dash && mc.screen == null) {
            dash(mc);
        }
        if (toggle && mc.screen == null) {
            DLNetwork.sendToServer(new ActionPacket(ActionPacket.TOGGLE_ALL, 0, ActionPacket.NONE));
        }
        boolean held = BIND.isDown() || held(mc, BIND);
        if (held != lastHeld) {
            lastHeld = held;
            if (held && logs < 4) {
                logs++;
                DuskLegion.LOGGER.info("Dusk Legion client: bind key down (echo {}, seated on {}, screen {})", looking,
                        mc.player.getVehicle() == null ? "nothing" : mc.player.getVehicle().getType().getDescriptionId() + " #" + mc.player.getVehicle().getId(),
                        mc.screen == null ? "none" : mc.screen.getClass().getSimpleName());
            }
        }
        // binding works from a vehicle seat too (a kill from a turret leaves an echo like any other)
        boolean down = held && mc.screen == null;
        if (down && !sent && looking >= 0) {
            DLNetwork.sendToServer(new BindPacket(looking, true));
            sent = true;
        } else if (!down && sent) {
            if (ClientState.bindEcho >= 0) {
                DLNetwork.sendToServer(new BindPacket(ClientState.bindEcho, false));
            }
            sent = false;
        }
        while (BIND.consumeClick()) {
            // handled through isDown
        }
    }

    private static final boolean[] WAS = new boolean[3];
    private static long lastDash = -100L;

    /** Moves the player at once (movement is the client's) and tells the server, which charges Umbra and grants the grace. */
    private static void dash(Minecraft mc) {
        net.minecraft.client.player.LocalPlayer pl = mc.player;
        long now = mc.level.getGameTime();
        if (pl.isSpectator() || pl.getAbilities().flying || pl.isPassenger() || now - lastDash < com.dusklegion.ability.Dash.COOLDOWN) {
            return;
        }
        com.dusklegion.network.ProfilePacket p = ClientState.profile;
        if (p != null && p.umbra() < com.dusklegion.ability.Dash.COST && !pl.getAbilities().instabuild) {
            pl.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.dash_umbra"), true);
            return;
        }
        lastDash = now;
        float f = pl.input.forwardImpulse, l = pl.input.leftImpulse;
        if (Math.abs(f) < 0.1F && Math.abs(l) < 0.1F) {
            f = -1.0F; // standing still: a step back
        }
        double yaw = Math.toRadians(pl.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double lx = Math.cos(yaw), lz = Math.sin(yaw);
        double dx = fx * f + lx * l, dz = fz * f + lz * l;
        double len = Math.sqrt(dx * dx + dz * dz);
        dx /= len;
        dz /= len;
        double speed = pl.onGround() ? 1.25D : 0.85D;
        pl.setDeltaMovement(dx * speed, pl.onGround() ? 0.12D : Math.max(pl.getDeltaMovement().y, 0.0D), dz * speed);
        DLNetwork.sendToServer(new ActionPacket(ActionPacket.DASH, 0, ActionPacket.NONE));
    }
    private static boolean lastHeld;
    private static int logs;

    /** Whether the key is physically held (keyboard or mouse), for a plain binding with no modifier. */
    static boolean held(Minecraft mc, KeyMapping key) {
        if (key.isUnbound() || key.getKeyModifier() != net.minecraftforge.client.settings.KeyModifier.NONE) {
            return false;
        }
        InputConstants.Key k = key.getKey();
        long window = mc.getWindow().getWindow();
        if (k.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, k.getValue());
        }
        if (k.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, k.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    /** A fresh press of the key since the last tick (out of any screen and chat). */
    private static boolean pressed(Minecraft mc, KeyMapping key, int slot) {
        boolean now = held(mc, key);
        boolean fresh = now && !WAS[slot] && mc.screen == null;
        WAS[slot] = now;
        return fresh;
    }

    /** The echo under the crosshair (its likeness, a little generous), else the one nearest the centre of view within 6 blocks. */
    private static int findEcho(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(6.5D));
        double best = Math.cos(Math.toRadians(16.0D));
        double nearestHit = Double.MAX_VALUE;
        int id = -1;
        int hitId = -1;
        for (EchoEntity e : mc.level.getEntitiesOfClass(EchoEntity.class, mc.player.getBoundingBox().inflate(7.0D))) {
            java.util.Optional<Vec3> hit = e.getBoundingBox().inflate(0.4D).clip(eye, end);
            if (hit.isPresent()) {
                double d = hit.get().distanceToSqr(eye);
                if (d < nearestHit) {
                    nearestHit = d;
                    hitId = e.getId();
                }
            }
            Vec3 c = e.position().add(0.0D, 0.9D, 0.0D);
            Vec3 to = c.subtract(eye);
            double d = to.length();
            if (d < 0.2D || d > 6.5D) {
                continue;
            }
            double cos = to.dot(look) / d;
            if (cos > best) {
                best = cos;
                id = e.getId();
            }
        }
        return hitId >= 0 ? hitId : id;
    }
}
