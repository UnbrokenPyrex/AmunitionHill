package com.dusklegion.client.beast;

import com.dusklegion.DuskLegion;
import com.dusklegion.beast.BeastKind;
import com.dusklegion.beast.GateBeast;
import com.dusklegion.client.ShadowLook;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;

/** A gate beast: its voxel model (from a free model), its own motion, its own colours; a wraith drawn half-seen. */
public class BeastRenderer extends GeoEntityRenderer<GateBeast> {
    private final BeastKind kind;

    public BeastRenderer(EntityRendererProvider.Context ctx, BeastKind kind) {
        super(ctx, new DefaultedEntityGeoModel<GateBeast>(DuskLegion.id("beast/" + kind.id), kind.turnsHead()));
        this.kind = kind;
        this.shadowRadius = Math.max(0.25F, kind.width * 0.55F);
    }

    /** It has a death of its own: no toppling over on top of it. */
    @Override
    protected float getDeathMaxRotation(GateBeast animatable) {
        return 0.0F;
    }

    @Override
    public RenderType getRenderType(GateBeast animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource, float partialTick) {
        return kind.ghost ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public Color getRenderColor(GateBeast animatable, float partialTick, int packedLight) {
        return kind.ghost ? Color.ofRGBA(1.0F, 1.0F, 1.0F, 0.62F) : Color.WHITE;
    }

    @Override
    public void render(GateBeast entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, ShadowLook.wrap(entity, bufferSource, partialTick), packedLight);
    }
}
