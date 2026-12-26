package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.registry.DLParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Shadows are drawn in ash, whatever they are: the renderer is re-run with a tinting buffer. A freshly risen shadow
 * glows like a coal for a second and cools. Its eyes are two ember points, and ash curls off it.
 */
public final class ShadowLook {
    /** Entities drawn as shadows that are not in the world (the Legion screen's previews, an echo's likeness). */
    public static final Set<Entity> GHOSTS = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Heat (0..1) for a ghost: an echo flaring as it is bound. */
    public static final java.util.Map<Entity, Float> GHOST_HEAT = new IdentityHashMap<>();
    /** Ghosts that are the likeness of an echo nobody has bound: pale, not ash. */
    public static final Set<Entity> UNBOUND = Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean drawing;

    private ShadowLook() {
    }

    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, RenderLivingEvent.Pre.class,
                ShadowLook::onRender);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ShadowLook::onClientTick);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ShadowLook::onLeave);
        DuskLegion.LOGGER.info("Dusk Legion client: shadow look registered");
    }

    private static int seenLog;

    /** Registered by hand in ClientSetup (as well as by annotation scanning, which this does not rely on). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onRender(RenderLivingEvent.Pre event) {
        if (drawing) {
            return;
        }
        LivingEntity e = event.getEntity();
        float heat;
        ClientState.Shadow info = ClientState.shadowInfo(e.getId());
        if (GHOSTS.contains(e)) {
            heat = GHOST_HEAT.getOrDefault(e, 0.0F);
        } else if (info != null && e.level() == Minecraft.getInstance().level) {
            // forming: glows like a coal and cools over a second
            float age = e.tickCount + event.getPartialTick();
            heat = age < 26.0F ? Mth.clamp(1.0F - age / 26.0F, 0.0F, 1.0F) : 0.0F;
        } else {
            return;
        }
        if (seenLog < 3) {
            seenLog++;
            DuskLegion.LOGGER.info("Dusk Legion client: drawing {} as a shadow", e.getType().getDescriptionId());
        }
        event.setCanceled(true);
        float pulse = 0.5F + 0.5F * Mth.sin((e.tickCount + event.getPartialTick()) * 0.12F + e.getId());
        drawing = true;
        try {
            event.getRenderer().render(e, Mth.lerp(event.getPartialTick(), e.yRotO, e.getYRot()), event.getPartialTick(),
                    event.getPoseStack(), new TintedBuffers(event.getMultiBufferSource(), heat, pulse, UNBOUND.contains(e)), event.getPackedLight());
        } finally {
            drawing = false;
        }
    }

    /**
     * For a renderer that fires no living-render event (a GeckoLib beast): its buffers, darkened if it is a shadow (or the
     * ghost of an echo), as they would be.
     */
    public static net.minecraft.client.renderer.MultiBufferSource wrap(LivingEntity e, net.minecraft.client.renderer.MultiBufferSource src, float pt) {
        if (drawing) {
            return src;
        }
        float heat;
        ClientState.Shadow info = ClientState.shadowInfo(e.getId());
        if (GHOSTS.contains(e)) {
            heat = GHOST_HEAT.getOrDefault(e, 0.0F);
        } else if (info != null && e.level() == Minecraft.getInstance().level) {
            float age = e.tickCount + pt;
            heat = age < 26.0F ? Mth.clamp(1.0F - age / 26.0F, 0.0F, 1.0F) : 0.0F;
        } else {
            return src;
        }
        float pulse = 0.5F + 0.5F * Mth.sin((e.tickCount + pt) * 0.12F + e.getId());
        return new TintedBuffers(src, heat, pulse, UNBOUND.contains(e));
    }

    /** Ember eyes and curling ash for each shadow in view. */
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused() || ClientState.SHADOWS.isEmpty()) {
            return;
        }
        boolean eyes = DLConfig.CLIENT.shadowEyes.get();
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        for (java.util.Map.Entry<Integer, ClientState.Shadow> en : ClientState.SHADOWS.entrySet()) {
            Entity e = mc.level.getEntity(en.getKey());
            if (!(e instanceof LivingEntity le) || !e.isAlive() || e.distanceToSqr(cam) > 48.0D * 48.0D || e.isInvisible()) {
                continue;
            }
            if (eyes) {
                Vec3 look = Vec3.directionFromRotation(0.0F, le.yHeadRot);
                Vec3 side = new Vec3(-look.z, 0.0D, look.x);
                double w = Math.max(0.07D, Math.min(0.2D, e.getBbWidth() * 0.16D));
                Vec3 eye = e.getEyePosition().add(look.scale(e.getBbWidth() * 0.5D + 0.02D)).add(0.0D, 0.02D, 0.0D);
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 p = eye.add(side.scale(w * s));
                    mc.level.addParticle(DLParticles.EMBER.get(), p.x, p.y, p.z, -1.0D, 0.0D, 0.0D);
                }
            }
            if (mc.level.random.nextInt(10) == 0) {
                mc.level.addParticle(DLParticles.ASH.get(), e.getX() + (mc.level.random.nextDouble() - 0.5D) * e.getBbWidth(),
                        e.getY() + mc.level.random.nextDouble() * e.getBbHeight() * 0.6D,
                        e.getZ() + (mc.level.random.nextDouble() - 0.5D) * e.getBbWidth(), 0.0D, 0.015D, 0.0D);
            }
            if (!DLConfig.CLIENT.shadowAuras.get()) {
                continue;
            }
            net.minecraft.util.RandomSource rnd = mc.level.random;
            // a moving shadow trails smoke from its feet
            double speed = e.getDeltaMovement().horizontalDistanceSqr();
            if (speed > 0.012D && e.tickCount % 2 == 0) {
                Vec3 back = e.getDeltaMovement().normalize().scale(-e.getBbWidth() * 0.5D);
                mc.level.addParticle(DLParticles.ASH.get(), e.getX() + back.x + (rnd.nextDouble() - 0.5D) * 0.3D, e.getY() + 0.1D,
                        e.getZ() + back.z + (rnd.nextDouble() - 0.5D) * 0.3D, 0.0D, 0.02D, 0.0D);
            }
            int rank = en.getValue().rank();
            // a Revenant smoulders at its feet; a Dread burns with a slow ring of pale fire
            if (rank >= 3 && rnd.nextInt(rank >= 4 ? 2 : 5) == 0) {
                double a = rnd.nextDouble() * Math.PI * 2.0D;
                double r = e.getBbWidth() * 0.7D + 0.2D;
                mc.level.addParticle(DLParticles.EMBER.get(), e.getX() + Math.cos(a) * r, e.getY() + 0.05D, e.getZ() + Math.sin(a) * r,
                        0.0D, 0.02D + rnd.nextDouble() * 0.02D, 0.0D);
            }
            if (rank >= 4 && e.tickCount % 3 == 0) {
                double a = (e.tickCount * 0.15D) % (Math.PI * 2.0D);
                double r = e.getBbWidth() * 0.8D + 0.25D;
                for (int k = 0; k < 2; k++) {
                    double ak = a + k * Math.PI;
                    mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, e.getX() + Math.cos(ak) * r, e.getY() + 0.1D,
                            e.getZ() + Math.sin(ak) * r, 0.0D, 0.01D, 0.0D);
                }
            }
        }
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            ClientState.SHADOWS.remove(event.getEntity().getId());
        }
    }
}
