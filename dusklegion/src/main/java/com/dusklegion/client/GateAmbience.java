package com.dusklegion.client;

import com.dusklegion.gate.GateType;
import com.dusklegion.network.GatesPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;

/**
 * Inside a gate the air is its own: a fog of the gate's colour closing in (closer in the dark gates), and what drifts in
 * it (dust, drips, embers, ash, spores, snow, stars, petals, souls). It eases in as you arrive and out as you leave.
 */
public final class GateAmbience {
    private static float blend;
    @Nullable
    private static GateType last;

    private GateAmbience() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(GateAmbience::fogColor);
        MinecraftForge.EVENT_BUS.addListener(GateAmbience::fog);
        MinecraftForge.EVENT_BUS.addListener(GateAmbience::tick);
    }

    @Nullable
    private static GateType here() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.level.dimension().location().getPath().equals("dungeon")
                || !mc.level.dimension().location().getNamespace().equals("dusklegion")) {
            return null;
        }
        for (GatesPacket.Entry e : ClientState.gates) {
            if (e.here()) {
                return e.type();
            }
        }
        return null;
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        GateType t = here();
        if (t != null) {
            last = t;
            blend = Math.min(1.0F, blend + 0.03F);
        } else {
            blend = Math.max(0.0F, blend - 0.05F);
        }
        if (t == null || !com.dusklegion.config.DLConfig.CLIENT.gateAmbience.get()) {
            return;
        }
        RandomSource r = mc.level.random;
        ParticleOptions p = switch (t.ambient) {
            case DUST, SAND -> ParticleTypes.WHITE_ASH;
            case DRIPS -> ParticleTypes.DRIPPING_WATER;
            case MOTES -> ParticleTypes.END_ROD;
            case POLLEN -> ParticleTypes.FALLING_NECTAR;
            case SPORES -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case SPARKS -> ParticleTypes.ELECTRIC_SPARK;
            case EMBERS -> ParticleTypes.LAVA;
            case ASH -> ParticleTypes.ASH;
            case SNOW -> ParticleTypes.SNOWFLAKE;
            case STARS -> ParticleTypes.REVERSE_PORTAL;
            case PETALS -> ParticleTypes.CHERRY_LEAVES;
            case SOULS -> ParticleTypes.SOUL;
        };
        int n = switch (t.ambient) {
            case DUST, SAND, ASH, SNOW, SPORES -> 6;
            case MOTES, SOULS, SPARKS, EMBERS -> 1;
            default -> 3;
        };
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        for (int i = 0; i < n; i++) {
            if ((t.ambient == GateType.Ambient.MOTES || t.ambient == GateType.Ambient.SOULS || t.ambient == GateType.Ambient.EMBERS) && r.nextInt(3) != 0) {
                continue;
            }
            double x = px + (r.nextDouble() - 0.5D) * 16.0D, y = py + r.nextDouble() * 6.0D - 1.0D, z = pz + (r.nextDouble() - 0.5D) * 16.0D;
            double vy = t.ambient == GateType.Ambient.SNOW || t.ambient == GateType.Ambient.ASH ? -0.03D : 0.0D;
            mc.level.addParticle(p, x, y, z, 0.0D, vy, 0.0D);
        }
    }

    private static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (blend <= 0.0F || last == null || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        int c = last.fog;
        float f = blend * 0.85F;
        float r = (c >> 16 & 255) / 255.0F * 0.55F, g = (c >> 8 & 255) / 255.0F * 0.55F, b = (c & 255) / 255.0F * 0.55F;
        event.setRed(Mth.lerp(f, event.getRed(), r));
        event.setGreen(Mth.lerp(f, event.getGreen(), g));
        event.setBlue(Mth.lerp(f, event.getBlue(), b));
    }

    private static void fog(ViewportEvent.RenderFog event) {
        if (blend <= 0.0F || last == null || event.getType() != FogType.NONE || !com.dusklegion.config.DLConfig.CLIENT.gateAmbience.get()) {
            return;
        }
        boolean dark = last.hazard == GateType.Hazard.DARKNESS;
        float far = dark ? 22.0F : last.ambient == GateType.Ambient.SNOW || last.ambient == GateType.Ambient.SPORES ? 30.0F : 40.0F;
        float near = dark ? 2.0F : 6.0F;
        float f = blend;
        event.setFarPlaneDistance(Mth.lerp(f, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), far)));
        event.setNearPlaneDistance(Mth.lerp(f, event.getNearPlaneDistance(), Math.min(event.getNearPlaneDistance(), near)));
        event.setCanceled(true);
    }
}
