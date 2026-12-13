package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.entity.enemy.EnemyKind;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

import java.util.List;
import java.util.Map;

/** Draws each armed undead kind's 3D gear (backpacks, pouches, pauldrons, capes, tanks...) over its body and armour. */
public class EnemyGearLayer extends RenderLayer<Zombie, EnemyModel> {
    private final HumanoidModel<Zombie> gear;
    private final Map<String, ModelPart> parts;
    private final List<String> kit;
    private final ResourceLocation texture;

    public EnemyGearLayer(RenderLayerParent<Zombie, EnemyModel> parent, ModelPart root, EnemyKind kind) {
        super(parent);
        this.gear = new HumanoidModel<>(root);
        this.parts = EnemyGear.parts(gear);
        this.kit = EnemyGear.KIT.getOrDefault(kind.id, List.of());
        this.texture = TaczTycoon.id("textures/entity/enemy/gear/" + kind.id + ".png");
        this.parts.forEach((name, part) -> part.visible = kit.contains(name));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Zombie mob, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (kit.isEmpty() || mob.isInvisible()) {
            return;
        }
        getParentModel().copyPropertiesTo(gear);
        gear.head.visible = true;
        gear.body.visible = true;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        gear.renderToBuffer(pose, vc, light, LivingEntityRenderer.getOverlayCoords(mob, 0.0F), 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
