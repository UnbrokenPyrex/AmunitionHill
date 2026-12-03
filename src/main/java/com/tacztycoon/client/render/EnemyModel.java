package com.tacztycoon.client.render;

import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;

/**
 * The zombie body, but holding a gun the way TaCZ poses gun holders (TaCZ hooks the end of HumanoidModel#setupAnim;
 * the vanilla zombie model would then raise both arms straight out and point the gun at the sky). Unarmed, it walks
 * with its arms out like any zombie.
 */
public class EnemyModel extends HumanoidModel<Zombie> {
    public EnemyModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(Zombie zombie, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(zombie, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ItemStack hand = zombie.getMainHandItem();
        if (hand.isEmpty() || !hand.hasTag() || !hand.getTag().contains("GunId")) {
            AnimationUtils.animateZombieArms(this.leftArm, this.rightArm, zombie.isAggressive(), this.attackTime, ageInTicks);
        }
    }
}
