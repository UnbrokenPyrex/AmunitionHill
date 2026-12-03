package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.enemy.EnemyKind;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/** Zombie model with this mod's own skins (uniforms, armour plating, charred or frosted), scaled up for the big ones. */
public class EnemyRenderer extends ZombieRenderer {
    private final ResourceLocation texture;
    private final float scale;

    public EnemyRenderer(EntityRendererProvider.Context ctx, EnemyKind kind) {
        super(ctx);
        this.texture = TaczTycoon.id("textures/entity/enemy/" + kind.id + ".png");
        this.scale = kind.scale;
        this.shadowRadius = 0.5F * kind.scale;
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
