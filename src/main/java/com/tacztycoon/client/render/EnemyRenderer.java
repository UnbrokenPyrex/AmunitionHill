package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.enemy.EnemyKind;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/** Zombie body with this mod's own skins (uniforms, armour plating, charred or frosted), scaled up for the big ones. */
public class EnemyRenderer extends HumanoidMobRenderer<Zombie, EnemyModel> {
    private final ResourceLocation texture;
    private final float scale;

    public EnemyRenderer(EntityRendererProvider.Context ctx, EnemyKind kind) {
        super(ctx, new EnemyModel(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5F * kind.scale);
        this.addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
        this.addLayer(new EnemyGearLayer(this, ctx.bakeLayer(EnemyGear.LAYER), kind));
        this.texture = TaczTycoon.id("textures/entity/enemy/" + kind.id + ".png");
        this.scale = kind.scale;
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie zombie) {
        return texture;
    }

    @Override
    protected void scale(Zombie zombie, PoseStack pose, float partialTick) {
        if (scale != 1.0F) {
            pose.scale(scale, scale, scale);
        }
    }
}
