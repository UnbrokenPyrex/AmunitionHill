package com.tacztycoon.client.combat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.PingPacket;
import com.tacztycoon.network.PingShowPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The combat HUD: red marks around the crosshair toward whatever just hit you, a heartbeat and a red pulse at low
 * health, and co-op pings (press the Ping key, mouse button 4 by default, to mark a spot or an enemy for your team).
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class CombatHud {
    public static final KeyMapping PING_KEY = new KeyMapping("key.tacztycoon.ping", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_4, "key.categories.tacztycoon");
    private static final ResourceLocation LOW_TEX = TaczTycoon.id("textures/gui/low_health.png");
    private static final int HIT_TICKS = 32;
    private static final int PING_TICKS = 200;
    private static final int[] PING_COLORS = {0xFFFFD84A, 0xFFFF4A3D, 0xFF5AD8FF};

    private record Hit(double x, double z, long time) {
    }

    private static final class Ping {
        final String name;
        final int entity;
        final int kind;
        final long time;
        Vec3 pos;

        Ping(PingShowPacket p, long time) {
            this.name = p.name();
            this.entity = p.entity();
            this.kind = p.kind();
            this.time = time;
            this.pos = new Vec3(p.x(), p.y(), p.z());
        }
    }

    private static final List<Hit> HITS = new ArrayList<>();
    private static final List<Ping> PINGS = new ArrayList<>();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJ = new Matrix4f();
    private static Vec3 cam = Vec3.ZERO;
    private static boolean haveMatrices;
    private static long ticks;
    private static long lastBeat = -1000L;

    private CombatHud() {
    }

    public static void hit(double x, double z) {
        if (!TycoonConfig.CLIENT.hitDirection.get()) {
            return;
        }
        HITS.add(new Hit(x, z, ticks));
        if (HITS.size() > 8) {
            HITS.remove(0);
        }
    }

    public static void ping(PingShowPacket p) {
        if (!TycoonConfig.CLIENT.pings.get()) {
            return;
        }
        // a player's new ping replaces their old one
        PINGS.removeIf(q -> q.name.equals(p.name()));
        PINGS.add(new Ping(p, ticks));
        if (PINGS.size() > 12) {
            PINGS.remove(0);
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PING.get(), p.kind() == 1 ? 1.12F : 1.0F, 0.7F));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (mc.player == null || mc.level == null) {
            HITS.clear();
            PINGS.clear();
            return;
        }
        while (PING_KEY.consumeClick()) {
            sendPing(mc);
        }
        HITS.removeIf(h -> ticks - h.time > HIT_TICKS);
        for (Iterator<Ping> it = PINGS.iterator(); it.hasNext(); ) {
            Ping p = it.next();
            if (ticks - p.time > PING_TICKS) {
                it.remove();
            } else if (p.entity >= 0) {
                Entity e = mc.level.getEntity(p.entity);
                if (e != null && e.isAlive()) {
                    p.pos = e.position().add(0.0D, e.getBbHeight() + 0.35D, 0.0D);
                }
            }
        }
        // the heartbeat
        float hp = mc.player.getHealth();
        if (TycoonConfig.CLIENT.lowHealthEffect.get() && mc.player.isAlive() && hp <= 6.0F && !mc.player.isCreative()
                && !mc.player.isSpectator() && ticks - lastBeat >= 14 + Math.round(hp * 2.0F)) {
            lastBeat = ticks;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1.0F, 0.75F));
        }
    }

    private static void sendPing(Minecraft mc) {
        Entity viewer = mc.getCameraEntity();
        if (viewer == null || mc.player.isSpectator()) {
            return;
        }
        double reach = 160.0D;
        Vec3 eye = viewer.getEyePosition(1.0F);
        Vec3 look = viewer.getViewVector(1.0F);
        BlockHitResult block = mc.level.clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, viewer));
        double blockDist = block.getType() == HitResult.Type.MISS ? reach : block.getLocation().distanceTo(eye);
        // the entity closest to the aim line (within about 3 degrees, more for big ones close up), in front of the block hit
        Entity best = null;
        double bestScore = -1.0D;
        AABB box = viewer.getBoundingBox().expandTowards(look.scale(blockDist)).inflate(2.0D);
        for (Entity e : mc.level.getEntities(viewer, box, e -> e.isAlive() && !e.isSpectator() && e != mc.player && e.isPickable())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 0.5D || d > blockDist + 1.5D) {
                continue;
            }
            double ang = Math.acos(Mth.clamp(to.dot(look) / d, -1.0D, 1.0D));
            double tol = Math.max(Math.toRadians(3.0D), Math.atan2(Math.max(e.getBbWidth(), e.getBbHeight()) * 0.6D, d));
            if (ang > tol) {
                continue;
            }
            double score = (tol - ang) / tol + (e instanceof Enemy ? 0.5D : 0.0D);
            if (score > bestScore) {
                best = e;
                bestScore = score;
            }
        }
        if (best != null) {
            TycoonNetwork.sendToServer(new PingPacket(best.getX(), best.getY(), best.getZ(), best.getId()));
        } else if (block.getType() != HitResult.Type.MISS) {
            Vec3 at = block.getLocation();
            TycoonNetwork.sendToServer(new PingPacket(at.x, at.y, at.z, -1));
        }
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            VIEW.set(event.getPoseStack().last().pose());
            PROJ.set(event.getProjectionMatrix());
            cam = event.getCamera().getPosition();
            haveMatrices = true;
        }
    }

    /** Screen position (GUI pixels) of a world point, or null when it is behind the camera. */
    private static float[] project(Vec3 p, int w, int h) {
        Vector4f v = new Vector4f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), 1.0F);
        v.mul(VIEW);
        v.mul(PROJ);
        if (v.w <= 0.05F) {
            return null;
        }
        return new float[]{(v.x / v.w * 0.5F + 0.5F) * w, (1.0F - (v.y / v.w * 0.5F + 0.5F)) * h};
    }

    /** Which way (screen x right, y down; unit length) a world point lies from the centre of the view, even behind you. */
    private static float[] viewDir(Vec3 p) {
        Vector4f v = new Vector4f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), 1.0F);
        v.mul(VIEW);
        float x = v.x, y = -v.y;
        if (v.z > 0.0F && Math.abs(x) < 0.2F * v.z) {
            // straight behind: show it at the bottom edge, on the side it is on
            y = Math.abs(y) + v.z;
        }
        float len = Mth.sqrt(x * x + y * y);
        return len < 1.0E-4F ? new float[]{0.0F, 1.0F} : new float[]{x / len, y / len};
    }

    /** The low-health pulse, under the rest of the HUD. */
    public static final IGuiOverlay LOW_HEALTH = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !TycoonConfig.CLIENT.lowHealthEffect.get() || mc.player.isCreative()
                || mc.player.isSpectator() || !mc.player.isAlive()) {
            return;
        }
        float hp = mc.player.getHealth();
        if (hp > 6.0F) {
            return;
        }
        float depth = Mth.clamp((8.0F - hp) / 6.0F, 0.35F, 1.0F);
        float since = (ticks - lastBeat + pt) / 20.0F;
        float beat = (float) Math.exp(-since / 0.22F);
        float a = Mth.clamp(depth * (0.55F + 0.45F * beat), 0.0F, 0.95F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        g.setColor(1.0F, 1.0F, 1.0F, a);
        g.blit(LOW_TEX, 0, 0, w, h, 0.0F, 0.0F, 256, 256, 256, 256);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    };

    /** Hit directions and pings, over the rest of the HUD. */
    public static final IGuiOverlay OVERLAY = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || (HITS.isEmpty() && PINGS.isEmpty())) {
            return;
        }
        float now = ticks + pt;
        float yaw = Mth.lerp(pt, mc.player.yRotO, mc.player.getYRot());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        for (Hit hit : HITS) {
            float age = (now - hit.time) / HIT_TICKS;
            float a = age < 0.25F ? 1.0F : Mth.clamp(1.0F - (age - 0.25F) / 0.75F, 0.0F, 1.0F);
            double dx = hit.x - mc.player.getX(), dz = hit.z - mc.player.getZ();
            float bearing = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float rel = Mth.wrapDegrees(bearing - yaw);
            arc(g, w / 2.0F, h / 2.0F, 38.0F, 42.5F, rel, 42.0F, 0xFF2A1E, a * 0.85F);
        }
        if (haveMatrices && mc.screen == null) {
            Font font = mc.font;
            for (Ping p : PINGS) {
                float age = now - p.time;
                float a = Mth.clamp((PING_TICKS - age) / 20.0F, 0.0F, 1.0F);
                int color = PING_COLORS[Mth.clamp(p.kind, 0, 2)];
                float[] s = project(p.pos, w, h);
                boolean edge = s == null || s[0] < 10 || s[0] > w - 10 || s[1] < 10 || s[1] > h - 22;
                float sx, sy;
                if (edge) {
                    // off screen: pin it to the screen edge, in the direction it lies from the middle of the view
                    float[] d = viewDir(p.pos);
                    float ex = d[0], ey = d[1];
                    float k = Math.min((w / 2.0F - 14) / Math.max(1e-3F, Math.abs(ex)), (h / 2.0F - 22) / Math.max(1e-3F, Math.abs(ey)));
                    sx = w / 2.0F + ex * k;
                    sy = h / 2.0F + ey * k;
                } else {
                    sx = s[0];
                    sy = s[1];
                }
                float pop = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
                float size = 5.0F * (1.6F - 0.6F * pop);
                if (age < 16.0F) {
                    float ring = age / 16.0F;
                    diamond(g, sx, sy, 5.0F + ring * 14.0F, color, (1.0F - ring) * 0.6F * a, true);
                }
                diamond(g, sx, sy, size + 1.5F, 0x101010, 0.75F * a, false);
                diamond(g, sx, sy, size, color, a, false);
                int dist = (int) Math.round(mc.player.position().distanceTo(p.pos));
                Component label = p.kind == 1 ? Component.translatable("ping.tacztycoon.enemy", dist)
                        : Component.translatable("ping.tacztycoon.spot", p.name, dist);
                int tw = font.width(label);
                int alpha = Mth.clamp((int) (a * 255.0F), 8, 255) << 24;
                int tx = Mth.clamp(Math.round(sx - tw / 2.0F), 2, w - tw - 2);
                g.drawString(font, label, tx, Math.round(sy + size + 3), (color & 0xFFFFFF) | alpha, true);
            }
        }
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    };

    /** A curved bar around (cx, cy) centred on `angle` degrees clockwise from the top, fading at both ends. */
    private static void arc(GuiGraphics g, float cx, float cy, float r0, float r1, float angle, float span, int rgb, float alpha) {
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int n = 16;
        int r = rgb >> 16 & 255, gr = rgb >> 8 & 255, b = rgb & 255;
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            float ang = (angle - span / 2.0F + span * t) * Mth.DEG_TO_RAD;
            float sin = Mth.sin(ang), cos = Mth.cos(ang);
            int a = (int) (255.0F * alpha * Mth.sin(t * Mth.PI));
            float outer = r1 + 1.5F * Mth.sin(t * Mth.PI);
            bb.vertex(m, cx + sin * r0, cy - cos * r0, 0.0F).color(r, gr, b, a).endVertex();
            bb.vertex(m, cx + sin * outer, cy - cos * outer, 0.0F).color(r, gr, b, a).endVertex();
        }
        BufferUploader.drawWithShader(bb.end());
    }

    /** A filled (or outlined) diamond. */
    private static void diamond(GuiGraphics g, float cx, float cy, float r, int rgb, float alpha, boolean outline) {
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255, a = (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F));
        float[][] pts = {{0, -r}, {r, 0}, {0, r}, {-r, 0}};
        if (outline) {
            float t = 1.2F;
            bb.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= 4; i++) {
                float[] p = pts[i % 4];
                float len = r <= 0 ? 1 : (r - t) / r;
                bb.vertex(m, cx + p[0], cy + p[1], 0.0F).color(cr, cg, cb, a).endVertex();
                bb.vertex(m, cx + p[0] * len, cy + p[1] * len, 0.0F).color(cr, cg, cb, a).endVertex();
            }
        } else {
            bb.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            bb.vertex(m, cx, cy, 0.0F).color(cr, cg, cb, a).endVertex();
            for (int i = 0; i <= 4; i++) {
                float[] p = pts[i % 4];
                bb.vertex(m, cx + p[0], cy + p[1], 0.0F).color(cr, cg, cb, a).endVertex();
            }
        }
        BufferUploader.drawWithShader(bb.end());
    }
}
