package com.dusklegion.client;

import com.dusklegion.echo.EchoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.WeakHashMap;

/**
 * Draws an echo as a small, pale likeness of the dead creature (a third of its size, in cold sea-glass, so a field of them
 * never hides the fight and none is taken for a shadow of the legion). While it is being bound it swells and flares ember-hot;
 * it sinks into the ground as it fades.
 */
public class EchoRenderer extends EntityRenderer<EchoEntity> {
    private static final WeakHashMap<EchoEntity, Entity> LIKENESS = new WeakHashMap<>();
    private static final WeakHashMap<EchoEntity, Integer> BOUND_AT = new WeakHashMap<>();
    /** How big an unbound echo is drawn, against the creature it was. */
    public static final float SMALL = 0.33F;

    public EchoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(EchoEntity echo, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        Entity like = LIKENESS.computeIfAbsent(echo, EchoRenderer::make);
        if (!(like instanceof LivingEntity le)) {
            return;
        }
        float fade = echo.fade(pt);
        float t = echo.tickCount + pt;
        le.setPos(echo.getX(), echo.getY(), echo.getZ());
        le.setYRot(echo.getYRot());
        le.yRotO = echo.getYRot();
        le.yBodyRot = le.yBodyRotO = echo.getYRot();
        le.yHeadRot = le.yHeadRotO = echo.getYRot();
        le.setXRot(12.0F);
        le.xRotO = 12.0F;
        le.tickCount = echo.tickCount;
        boolean binding = echo.channelling();
        ShadowLook.GHOSTS.add(le);
        ShadowLook.UNBOUND.add(le);
        float grow = 0.0F;
        if (binding) {
            int from = BOUND_AT.computeIfAbsent(echo, k -> echo.tickCount);
            grow = Mth.clamp((t - from) / 30.0F, 0.0F, 1.0F);
        } else {
            BOUND_AT.remove(echo);
        }
        float size = SMALL + (0.7F - SMALL) * grow;
        float heat = binding ? 0.35F + 0.35F * (0.5F + 0.5F * Mth.sin(t * 0.6F)) : Math.max(0.0F, 0.5F - t / 20.0F);
        ShadowLook.GHOST_HEAT.put(le, heat);
        pose.pushPose();
        // rises from where it fell, breathes, then sinks back into the ground as it fades
        float rise = Math.min(1.0F, t / 12.0F);
        float sink = fade > 0.8F ? (fade - 0.8F) / 0.2F : 0.0F;
        pose.translate(0.0D, (-0.35D * (1.0F - rise) - sink * le.getBbHeight() * 0.9D) * size + 0.04D * Mth.sin(t * 0.15F), 0.0D);
        float s = size * (0.98F + 0.02F * Mth.sin(t * 0.2F));
        pose.scale(s, s, s);
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(le).render(le, echo.getYRot(), pt, pose, buffers, light);
        } catch (RuntimeException ignored) {
            // a modded creature that cannot be drawn outside the world: the particles still show the echo
        }
        pose.popPose();
    }

    private static Entity make(EchoEntity echo) {
        Minecraft mc = Minecraft.getInstance();
        EntityType<?> type = EntityType.byString(echo.typeId()).orElse(null);
        if (type == null || mc.level == null) {
            return null;
        }
        Entity e = type.create(mc.level);
        if (e != null && !echo.look().isEmpty()) {
            try {
                e.load(echo.look());
            } catch (RuntimeException ignored) {
            }
        }
        return e;
    }

    @Override
    public ResourceLocation getTextureLocation(EchoEntity echo) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
