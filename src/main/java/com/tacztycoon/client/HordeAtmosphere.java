package com.tacztycoon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Horde nights look and sound different: from dusk to dawn of a horde night the sky and fog turn blood red, a blood moon
 * rises and the horde-night music replaces the normal music. Everything fades in and out over a few seconds.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class HordeAtmosphere {
    private static final ResourceLocation BLOOD_MOON = TaczTycoon.id("textures/environment/blood_moon.png");
    private static float intensity;
    private static float prevIntensity;
    private static HordeMusic music;
    private static int musicAge;
    private static boolean musicWanted;

    private HordeAtmosphere() {
    }

    /** True from dusk until dawn of a horde night, in the overworld. */
    public static boolean active(ClientLevel level) {
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (ClientData.finalePhase() == 1) {
            return true; // the final siege of Operation Last Stand
        }
        if (ClientData.nextHordeDay() < 0) {
            return false;
        }
        long t = level.getDayTime();
        long tod = t % 24000L;
        return ClientData.nextHordeDay() == t / 24000L && tod >= 12500L && tod < 23400L;
    }

    /** How strongly the horde-night look applies now (0 to 1, eased in and out). */
    public static float intensity(float partialTick) {
        return Mth.lerp(partialTick, prevIntensity, intensity);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean on = mc.level != null && active(mc.level);
        prevIntensity = intensity;
        float target = on ? 1.0F : 0.0F;
        intensity += (target - intensity) * 0.02F;
        if (Math.abs(target - intensity) < 0.002F) {
            intensity = target;
        }
        musicWanted = on && TycoonConfig.CLIENT.hordeMusic.get();
        if (mc.level == null) {
            if (music != null) {
                music.end();
                music = null;
            }
            return;
        }
        if (music != null) {
            musicAge++;
            boolean playing = mc.getSoundManager().isActive(music);
            if (music.isStopped() || (!playing && musicAge > 60)) {
                music = null; // ended, or the sound engine dropped it: start a fresh one if still wanted
            } else {
                mc.getMusicManager().stopPlaying(); // keep the normal music quiet while ours plays
            }
        }
        if (musicWanted && music == null) {
            music = new HordeMusic();
            musicAge = 0;
            mc.getSoundManager().play(music);
        }
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!TycoonConfig.CLIENT.hordeSky.get()) {
            return;
        }
        float k = intensity((float) event.getPartialTick()) * 0.65F;
        if (k <= 0.0F || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        event.setRed(Mth.lerp(k, event.getRed(), 0.30F));
        event.setGreen(Mth.lerp(k, event.getGreen(), 0.025F));
        event.setBlue(Mth.lerp(k, event.getBlue(), 0.025F));
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !TycoonConfig.CLIENT.hordeSky.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float pt = event.getPartialTick();
        float k = intensity(pt);
        if (level == null || k <= 0.0F || level.dimension() != Level.OVERWORLD) {
            return;
        }
        PoseStack ps = event.getPoseStack();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        // a red veil over the whole sky (the stars and the normal moon show through, tinted)
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        Matrix4f m = ps.last().pose();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float s = 80.0F;
        float r = 0.55F;
        float g = 0.03F;
        float b = 0.03F;
        // stronger at the horizon, fading towards the top of the sky
        float aLow = 0.42F * k;
        float aHigh = 0.22F * k;
        float[][] faces = {
                {-s, -s, -s, s, -s, -s, s, s, -s, -s, s, -s}, {-s, -s, s, -s, s, s, s, s, s, s, -s, s},
                {-s, -s, -s, -s, s, -s, -s, s, s, -s, -s, s}, {s, -s, -s, s, -s, s, s, s, s, s, s, -s},
                {-s, s, -s, s, s, -s, s, s, s, -s, s, s}, {-s, -s, -s, -s, -s, s, s, -s, s, s, -s, -s}};
        for (float[] f : faces) {
            for (int i = 0; i < 4; i++) {
                float vy = f[i * 3 + 1];
                buf.vertex(m, f[i * 3], vy, f[i * 3 + 2]).color(r, g, b, vy > 0 ? aHigh : aLow).endVertex();
            }
        }
        Tesselator.getInstance().end();
        // the blood moon, a little bigger than the normal one and drawn over it
        float moon = k * (1.0F - level.getRainLevel(pt));
        if (moon > 0.01F) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(-90.0F));
            ps.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(pt) * 360.0F));
            Matrix4f mm = ps.last().pose();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, BLOOD_MOON);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, moon);
            float z = 27.0F;
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buf.vertex(mm, -z, -100.0F, z).uv(1.0F, 1.0F).endVertex();
            buf.vertex(mm, z, -100.0F, z).uv(0.0F, 1.0F).endVertex();
            buf.vertex(mm, z, -100.0F, -z).uv(0.0F, 0.0F).endVertex();
            buf.vertex(mm, -z, -100.0F, -z).uv(1.0F, 0.0F).endVertex();
            Tesselator.getInstance().end();
            ps.popPose();
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** The horde-night track: loops while it is wanted, fading with the horde night's look. */
    static final class HordeMusic extends AbstractTickableSoundInstance {
        private float level;

        HordeMusic() {
            super(ModSounds.HORDE_MUSIC.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.x = 0.0D;
            this.y = 0.0D;
            this.z = 0.0D;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float target = musicWanted ? 1.0F : 0.0F;
            level += (target - level) * (musicWanted ? 0.01F : 0.03F);
            this.volume = Math.max(0.001F, level);
            if (!musicWanted && level < 0.01F) {
                stop();
            }
        }

        void end() {
            stop();
        }
    }
}
