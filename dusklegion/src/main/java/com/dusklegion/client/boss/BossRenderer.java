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
        });
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return this.texture;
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
