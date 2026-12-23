package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.PaleKnight;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** The Pale Knight: a greatsword in his right hand, a cape, a plumed helm. */
public class PaleKnightModel extends HierarchicalModel<PaleKnight> {
    static final AnimationDefinition IDLE = Anim.of(3.0F).looping()
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 1.5F, 2, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("cape", Anim.rot(0, 0, 0, 0, 1.5F, 5, 0, 2, 3.0F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 1.5F, -3, 0, 0, 3.0F, 0, 0, 0))
            .build();
    static final AnimationDefinition WALK = Anim.of(1.2F).looping()
            .addAnimation("leg_r", Anim.rot(0, 28, 0, 0, 0.6F, -28, 0, 0, 1.2F, 28, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, -28, 0, 0, 0.6F, 28, 0, 0, 1.2F, -28, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, -15, 0, 0, 0.6F, 15, 0, 0, 1.2F, -15, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.3F, 0, 0.6F, 0, 0.6F, 0, 0, 0, 0.9F, 0, 0.6F, 0, 1.2F, 0, 0, 0))
            .addAnimation("cape", Anim.rot(0, 8, 0, 0, 0.6F, 14, 0, 0, 1.2F, 8, 0, 0))
            .build();
    // a wide cleave from the right shoulder across (strike at 0.8 s)
    static final AnimationDefinition CLEAVE = Anim.of(1.7F)
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.7F, 0, 35, 0, 0.8F, 0, 30, 0, 0.9F, 0, -40, 0, 1.7F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 0.7F, -110, 0, 50, 0.8F, -105, 0, 45, 0.9F, -80, 0, -70, 1.3F, -60, 0, -50, 1.7F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.7F, -30, 0, 0, 0.9F, 10, 0, 0, 1.7F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.8F, -20, 0, 0, 0.9F, -30, 0, 0, 1.7F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.9F, 0, -1, -2, 1.7F, 0, 0, 0))
            .build();
    // both hands overhead, then down where the circle was (strike at 1.2 s), the blade stuck a moment
    static final AnimationDefinition SLAM = Anim.of(2.5F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.05F, -175, 0, 10, 1.15F, -170, 0, 5, 1.25F, -45, 0, 5, 2.0F, -45, 0, 5, 2.5F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 1.05F, -175, 0, -10, 1.15F, -170, 0, -5, 1.25F, -50, 0, -10, 2.0F, -50, 0, -10, 2.5F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 1.05F, -20, 0, 0, 1.25F, 30, 0, 0, 2.0F, 30, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("torso", Anim.snap(0, 0, 0, 0, 1.05F, -15, 0, 0, 1.15F, -12, 0, 0, 1.25F, 35, 0, 0, 2.0F, 30, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 1.05F, 0, 0, 1, 1.25F, 0, -3, -1, 2.0F, 0, -3, -1, 2.5F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 1.25F, -20, 0, 0, 2.0F, -20, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 1.25F, 20, 0, 0, 2.0F, 20, 0, 0, 2.5F, 0, 0, 0))
            .build();
    // crouch back, then a long thrust down the line (0.9 s to 1.4 s)
    static final AnimationDefinition LUNGE = Anim.of(2.2F)
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.85F, -10, 20, 0, 0.95F, 30, -10, 0, 1.4F, 30, -10, 0, 2.2F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 0.85F, -40, 0, 20, 0.95F, -95, 0, 0, 1.4F, -95, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.85F, -60, 0, 0, 0.95F, -35, 0, 0, 1.4F, -35, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.85F, 0, -2, 2, 0.95F, 0, -1, -2, 1.4F, 0, -1, -2, 2.2F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.85F, 25, 0, 0, 0.95F, -45, 0, 0, 1.4F, -45, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 0.85F, -20, 0, 0, 0.95F, 30, 0, 0, 1.4F, 30, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("cape", Anim.rot(0, 0, 0, 0, 0.95F, 40, 0, 0, 1.4F, 35, 0, 0, 2.2F, 0, 0, 0))
            .build();
    // a deep crouch, airborne with the sword raised, crashing down at 1.7 s
    static final AnimationDefinition LEAP = Anim.of(2.7F)
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.95F, 0, -4, 0, 1.05F, 0, 0, 0, 1.65F, 0, 0, 0, 1.75F, 0, -4, 0, 2.3F, 0, -3, 0, 2.7F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 0.95F, -40, 0, 0, 1.3F, -50, 0, 0, 1.75F, -30, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.95F, 20, 0, 0, 1.3F, -30, 0, 0, 1.75F, 30, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 0.95F, 20, 0, 20, 1.3F, -170, 0, 10, 1.65F, -170, 0, 10, 1.75F, -50, 0, 5, 2.3F, -50, 0, 5, 2.7F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 0.95F, 20, 0, -20, 1.3F, -170, 0, -10, 1.65F, -170, 0, -10, 1.75F, -50, 0, -10, 2.3F, -50, 0, -10, 2.7F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.95F, 30, 0, 0, 1.3F, -10, 0, 0, 1.75F, 40, 0, 0, 2.3F, 35, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("cape", Anim.rot(0, 0, 0, 0, 1.3F, 60, 0, 0, 1.75F, 10, 0, 0, 2.7F, 0, 0, 0))
            .build();
    // the sword raised two-handed and driven into the floor at 1.0 s: the rings go out from there
    static final AnimationDefinition SOUL_RING = Anim.of(3.2F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 0.9F, -170, 0, 20, 1.0F, -60, 0, 25, 2.6F, -60, 0, 25, 3.2F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 0.9F, -170, 0, -25, 1.0F, -60, 0, -20, 2.6F, -60, 0, -20, 3.2F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.9F, -10, 0, 0, 1.0F, 60, 0, 0, 2.6F, 60, 0, 0, 3.2F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.9F, -10, 0, 0, 1.0F, 40, 0, 0, 2.6F, 40, 0, 0, 3.2F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 1.0F, 0, -4, 0, 2.6F, 0, -4, 0, 3.2F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 1.0F, -60, 0, 0, 2.6F, -60, 0, 0, 3.2F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 1.0F, 10, 0, 0, 2.6F, 10, 0, 0, 3.2F, 0, 0, 0))
            .build();
    // cleave (0.6 s), backhand (1.2 s), overhead (2.0 s)
    static final AnimationDefinition COMBO = Anim.of(3.1F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 0.5F, -110, 0, 50, 0.6F, -80, 0, -70, 1.05F, -110, 0, -60, 1.2F, -80, 0, 60, 1.75F, -175, 0, 5,
                    1.85F, -170, 0, 5, 2.0F, -45, 0, 5, 2.6F, -45, 0, 5, 3.1F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 1.75F, -175, 0, -5, 1.85F, -170, 0, -5, 2.0F, -50, 0, -10, 2.6F, -50, 0, -10, 3.1F, 0, 0, 0))
            .addAnimation("torso", Anim.snap(0, 0, 0, 0, 0.5F, 0, 35, 0, 0.6F, 0, -40, 0, 1.05F, 0, -40, 0, 1.2F, 0, 35, 0, 1.75F, -15, 0, 0, 2.0F, 35, 0, 0,
                    2.6F, 30, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.5F, -30, 0, 0, 0.6F, 10, 0, 0, 1.2F, 10, 0, 0, 2.0F, 30, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.6F, 0, -1, -2, 1.2F, 0, -1, -3, 2.0F, 0, -3, -3, 2.6F, 0, -3, -3, 3.1F, 0, 0, 0))
            .build();
    // the blade held upright before him, two-handed, crouched behind it: the guard (struck in it, he answers)
    static final AnimationDefinition RIPOSTE = Anim.of(2.7F)
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.35F, -75, -20, -25, 2.1F, -75, -20, -25, 2.7F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.35F, -70, 25, 30, 2.1F, -70, 25, 30, 2.7F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.35F, -75, 0, 0, 2.1F, -75, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.35F, 10, -15, 0, 2.1F, 10, -15, 0, 2.7F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.35F, 0, -2, 0, 2.1F, 0, -2, 0, 2.7F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.35F, -25, 0, 0, 2.1F, -25, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 0.35F, 20, 0, 0, 2.1F, 20, 0, 0, 2.7F, 0, 0, 0))
            .build();
    // the sword raised and driven down at 1.1 s; held there while the cross burns
    static final AnimationDefinition CROSS = Anim.of(2.9F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.0F, -175, 0, 10, 1.1F, -55, 0, 20, 2.4F, -55, 0, 20, 2.9F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 1.0F, -175, 0, -10, 1.1F, -55, 0, -20, 2.4F, -55, 0, -20, 2.9F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 1.0F, -15, 0, 0, 1.1F, 65, 0, 0, 2.4F, 65, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 1.0F, -15, 0, 0, 1.1F, 40, 0, 0, 2.4F, 40, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 1.1F, 0, -4, 0, 2.4F, 0, -4, 0, 2.9F, 0, 0, 0))
            .addAnimation("cape", Anim.rot(0, 0, 0, 0, 1.1F, 35, 0, 0, 2.9F, 0, 0, 0))
            .build();
    // down on one knee, head bowed: open
    static final AnimationDefinition STAGGER = Anim.of(3.0F)
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.3F, 0, -5, 0, 2.6F, 0, -5, 0, 3.0F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 0.3F, -85, 0, 0, 2.6F, -85, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.3F, 80, 0, 0, 2.6F, 80, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.3F, 30, 0, 0, 2.6F, 25, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.3F, 25, 0, 0, 2.6F, 25, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.3F, -10, 0, 25, 2.6F, -10, 0, 25, 3.0F, 0, 0, 0))
            .addAnimation("sword", Anim.rot(0, 0, 0, 0, 0.3F, 50, 0, 0, 2.6F, 50, 0, 0, 3.0F, 0, 0, 0))
            .build();
    // he rears back, arms wide, and the blade catches fire
    static final AnimationDefinition RAGE = Anim.of(3.0F)
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.6F, -25, 0, 0, 2.4F, -25, 0, 0, 2.5F, 20, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.6F, -30, 0, 0, 2.4F, -30, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.6F, -30, 0, 70, 2.4F, -30, 0, 70, 2.5F, -60, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.6F, -30, 0, -70, 2.4F, -30, 0, -70, 2.5F, -60, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 2.4F, 0, 0, 0, 2.5F, 0, -3, 0, 3.0F, 0, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart head;

    public PaleKnightModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("body_root").getChild("hips").getChild("torso").getChild("head");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(PaleKnight e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.6F, 2.0F);
            this.head.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.6F;
            this.head.xRot += headPitch * ((float) Math.PI / 180.0F) * 0.5F;
        }
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[PaleKnight.CLEAVE], CLEAVE, age);
        this.animate(e.anims[PaleKnight.SLAM], SLAM, age);
        this.animate(e.anims[PaleKnight.LUNGE], LUNGE, age);
        this.animate(e.anims[PaleKnight.LEAP], LEAP, age);
        this.animate(e.anims[PaleKnight.SOUL_RING], SOUL_RING, age);
        this.animate(e.anims[PaleKnight.COMBO], COMBO, age);
        this.animate(e.anims[PaleKnight.RIPOSTE], RIPOSTE, age);
        this.animate(e.anims[PaleKnight.CROSS], CROSS, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
