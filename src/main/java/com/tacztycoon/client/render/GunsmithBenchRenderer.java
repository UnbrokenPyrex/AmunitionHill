package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacztycoon.bench.GunsmithBenchBlock;
import com.tacztycoon.bench.GunsmithBenchBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Shows the gun lying on the bench. */
public class GunsmithBenchRenderer implements BlockEntityRenderer<GunsmithBenchBlockEntity> {
    public GunsmithBenchRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(GunsmithBenchBlockEntity bench, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack gun = bench.gun();
        if (gun.isEmpty()) {
            return;
        }
        Direction facing = bench.getBlockState().getValue(GunsmithBenchBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 12.6 / 16.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.62F, 0.62F, 0.62F);
        Minecraft.getInstance().getItemRenderer().renderStatic(gun, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, bench.getLevel(), (int) bench.getBlockPos().asLong());
        pose.popPose();
    }
}
