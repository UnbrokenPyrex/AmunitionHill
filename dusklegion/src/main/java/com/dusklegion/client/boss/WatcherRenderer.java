package com.dusklegion.client.boss;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.GateWatcher;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** A stone knight, a little taller than a man, its eyes lit (only ever seen lit when it is not moving). */
public class WatcherRenderer extends MobRenderer<GateWatcher, WatcherModel> {
    private static final ResourceLocation TEXTURE = DuskLegion.id("textures/entity/boss/gate_watcher.png");
    private static final RenderType GLOW = RenderType.eyes(DuskLegion.id("textures/entity/boss/gate_watcher_glow.png"));

    public WatcherRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WatcherModel(ctx.bakeLayer(com.dusklegion.client.ClientSetup.WATCHER)), 0.7F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(GateWatcher entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(GateWatcher entity, PoseStack ps, float partial) {
        ps.scale(1.15F, 1.15F, 1.15F);
    }
}
