package com.dusklegion.client.boss;

import com.dusklegion.boss.GateWatcher;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * A Watcher: the Pale Knight's shape in weathered stone, its sword raised. It holds its pose while it is watched; unwatched
 * it walks (and the walk stops dead, mid-stride, the moment a look finds it).
 */
public class WatcherModel extends HierarchicalModel<GateWatcher> {
    static final AnimationDefinition WALK = Anim.of(0.9F).looping()
            .addAnimation("leg_r", Anim.rot(0, 32, 0, 0, 0.45F, -32, 0, 0, 0.9F, 32, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, -32, 0, 0, 0.45F, 32, 0, 0, 0.9F, -32, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, -20, 0, 0, 0.45F, 20, 0, 0, 0.9F, -20, 0, 0))
            .addAnimation("torso", Anim.rot(0, 8, 0, 0, 0.45F, 8, 0, 0, 0.9F, 8, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart armR;
    private final ModelPart head;

    public WatcherModel(ModelPart root) {
        this.root = root;
        ModelPart torso = root.getChild("body_root").getChild("hips").getChild("torso");
        this.armR = torso.getChild("arm_r");
        this.head = torso.getChild("head");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(GateWatcher e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        // the pose every statue keeps: sword up and back, head bowed toward you
        this.armR.xRot = (float) Math.toRadians(-125.0D);
        this.armR.zRot = (float) Math.toRadians(25.0D);
        this.head.xRot = (float) Math.toRadians(12.0D);
        if (!e.seen()) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 2.0F, 2.5F);
        }
    }
}
