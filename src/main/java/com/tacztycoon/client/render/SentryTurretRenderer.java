package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.turret.SentryTurretBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.data.ModelData;

/** Turns the turret's head to its target and draws the TaCZ gun on the mount, pointing where the head points. */
public class SentryTurretRenderer implements BlockEntityRenderer<SentryTurretBlockEntity> {
    public static final ResourceLocation HEAD = TaczTycoon.id("block/sentry_turret_head");
    public static final ResourceLocation CRADLE = TaczTycoon.id("block/sentry_turret_cradle");
    /** Pivot of the head in model pixels. */
    private static final float PIVOT_Y = 11.0F;
    private static final float GUN_Y = 13.5F;
    /** Extra turn so the gun's barrel points out of the head (TaCZ's "fixed" display lays the gun side-on). */
    public static final float GUN_YAW_OFFSET = 90.0F;

    public SentryTurretRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SentryTurretBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float yaw = Mth.rotLerp(partialTick, be.prevRenderYaw, be.renderYaw);
        float pitch = Mth.lerp(partialTick, be.prevRenderPitch, be.renderPitch);
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var models = Minecraft.getInstance().getModelManager();

        // head: turns around Y (the model faces north, like the machines)
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        pose.translate(-0.5, 0, -0.5);
        BakedModel head = models.getModel(HEAD);
        renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), be.getBlockState(), head, 1.0F, 1.0F, 1.0F,
                light, overlay, ModelData.EMPTY, RenderType.cutout());
        // cradle: tilts with the gun
        pose.translate(0.5, GUN_Y / 16.0, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        pose.translate(-0.5, -GUN_Y / 16.0, -0.5);
        BakedModel cradle = models.getModel(CRADLE);
        renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), be.getBlockState(), cradle, 1.0F, 1.0F, 1.0F,
                light, overlay, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();

        ItemStack gun = be.renderGun();
        if (!gun.isEmpty()) {
            pose.pushPose();
            pose.translate(0.5, GUN_Y / 16.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(GUN_YAW_OFFSET));
            pose.scale(0.62F, 0.62F, 0.62F);
            Minecraft.getInstance().getItemRenderer().renderStatic(gun, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(SentryTurretBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
