package com.dusklegion.client.boss;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.GateBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** A gate boss, drawn bigger than its model, with a layer that shines in the dark (eyes, runes, embers, its halo). */
public class BossRenderer<T extends GateBoss, M extends HierarchicalModel<T>> extends MobRenderer<T, M> {
    private final ResourceLocation texture;
    private final float scale;
    private final java.util.Map<String, ResourceLocation> skins = new java.util.HashMap<>();
    private final java.util.Map<String, RenderType> glows = new java.util.HashMap<>();

    public BossRenderer(EntityRendererProvider.Context ctx, M model, String name, float scale, float shadow) {
        super(ctx, model, shadow);
        this.texture = DuskLegion.id("textures/entity/boss/" + name + ".png");
        this.scale = scale;
        RenderType glow = RenderType.eyes(DuskLegion.id("textures/entity/boss/" + name + "_glow.png"));
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return glow;
            }

            @Override
            public void render(PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buffers, int light, T e, float limb, float limbAmt, float pt,
                               float age, float yaw, float pitch) {
                String skin = e.skin();
                if (skin.isEmpty()) {
                    super.render(ps, buffers, light, e, limb, limbAmt, pt, age, yaw, pitch);
                    return;
                }
                RenderType rt = glows.computeIfAbsent(skin, s -> RenderType.eyes(DuskLegion.id("textures/entity/boss/skin/" + s + "_glow.png")));
                this.getParentModel().renderToBuffer(ps, buffers.getBuffer(rt), 15728640, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        1.0F, 1.0F, 1.0F, 1.0F);
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        String skin = entity.skin();
        if (skin.isEmpty()) {
            return this.texture;
        }
        return skins.computeIfAbsent(skin, s -> DuskLegion.id("textures/entity/boss/skin/" + s + ".png"));
    }

    @Override
    protected void scale(T entity, PoseStack ps, float partial) {
        ps.scale(this.scale, this.scale, this.scale);
    }

    /** It sinks to ash where it stands rather than toppling over. */
    @Override
    protected float getFlipDegrees(T entity) {
        return 0.0F;
    }
}
