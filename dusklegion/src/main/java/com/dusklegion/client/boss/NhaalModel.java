package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.Nhaal;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** Nhaal, Who Waits Below: a crowned, faceless sovereign in black plate with a blade as long as a man. Keyframes from tools/boss_anims.py. */
public class NhaalModel extends HierarchicalModel<Nhaal> {
    static final AnimationDefinition IDLE = Anim.of(3F).looping()
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 1.5F, 2, 0, 0, 3F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 1.5F, 6, 0, 2, 3F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 1.5F, -3, 0, 0, 3F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 1.5F, 0, 4, 0, 3F, 0, 0, 0))
            .build();
    static final AnimationDefinition WALK = Anim.of(1.4F).looping()
            .addAnimation("leg_r", Anim.rot(0F, 25, 0, 0, 0.7F, -25, 0, 0, 1.4F, 25, 0, 0))
            .addAnimation("leg_l", Anim.rot(0F, -25, 0, 0, 0.7F, 25, 0, 0, 1.4F, -25, 0, 0))
            .addAnimation("arm_l", Anim.rot(0F, -12, 0, 0, 0.7F, 12, 0, 0, 1.4F, -12, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 8, 0, 0, 0.7F, 14, 0, 0, 1.4F, 8, 0, 0))
            .addAnimation("tasset_f", Anim.rot(0F, -8, 0, 0, 0.7F, 6, 0, 0, 1.4F, -8, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 0.35F, 0, 0.6F, 0, 0.7F, 0, 0, 0, 1.05F, 0, 0.6F, 0, 1.4F, 0, 0, 0))
            .build();
    // a wide sweep from the right (0.9 s)
    static final AnimationDefinition SWEEP = Anim.of(1.9F)
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 0.85F, 0, 40, 0, 0.9F, 0, 35, 0, 1F, 0, -50, 0, 1.9F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.85F, -100, 0, 60, 0.9F, -95, 0, 55, 1F, -80, 0, -75, 1.4F, -60, 0, -55, 1.9F, 0, 0, 0))
            .addAnimation("blade", Anim.rot(0F, 0, 0, 0, 0.85F, -30, 0, 0, 1F, 10, 0, 0, 1.9F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0F, 0, 0, 0, 0.9F, -25, 0, 0, 1.9F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 1F, 0, -1, -2, 1.9F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 1F, 25, 0, 10, 1.9F, 0, 0, 0))
            .build();
    // the blade driven into the floor (1.0 s): the spikes run out from it
    static final AnimationDefinition IMPALE = Anim.of(2.7F)
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.9F, -175, 0, 10, 0.95F, -170, 0, 5, 1.05F, -40, 0, 5, 2F, -40, 0, 5, 2.7F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0F, 0, 0, 0, 0.9F, -175, 0, -10, 0.95F, -170, 0, -5, 1.05F, -45, 0, -10, 2F, -45, 0, -10, 2.7F, 0, 0, 0))
            .addAnimation("blade", Anim.rot(0F, 0, 0, 0, 0.9F, -20, 0, 0, 1.05F, 55, 0, 0, 2F, 55, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("torso", Anim.snap(0F, 0, 0, 0, 0.9F, -15, 0, 0, 1.05F, 40, 0, 0, 2F, 38, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 0.9F, 0, 0, 1, 1.05F, 0, -4, -1, 2F, 0, -4, -1, 2.7F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0F, 0, 0, 0, 1.05F, -35, 0, 0, 2F, -35, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0F, 0, 0, 0, 1.05F, 25, 0, 0, 2F, 25, 0, 0, 2.7F, 0, 0, 0))
            .build();
    // a hand reaches out over the circle, and closes (1.3 s)
    static final AnimationDefinition GRASP = Anim.of(2.4F)
            .addAnimation("arm_l", Anim.rot(0F, 0, 0, 0, 0.4F, -60, 0, -20, 1.2F, -95, 0, -10, 1.3F, -100, 0, -5, 1.4F, -40, 0, -20, 2.4F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 1.2F, 10, -15, 0, 1.4F, -5, 20, 0, 2.4F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 1.2F, 10, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 1.2F, 20, 0, 15, 2.4F, 0, 0, 0))
            .build();
    // both hands out, drawing everything in, then flung wide as the dark bursts (1.5 s)
    static final AnimationDefinition DECREE = Anim.of(2.8F)
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.4F, -90, 0, 20, 1.45F, -85, 0, 5, 1.55F, -120, 0, 95, 2.2F, -110, 0, 90, 2.8F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0F, 0, 0, 0, 0.4F, -90, 0, -20, 1.45F, -85, 0, -5, 1.55F, -120, 0, -95, 2.2F, -110, 0, -90, 2.8F, 0, 0, 0))
            .addAnimation("torso", Anim.snap(0F, 0, 0, 0, 0.4F, 10, 0, 0, 1.45F, 15, 0, 0, 1.55F, -20, 0, 0, 2.2F, -15, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 1.45F, 10, 0, 0, 1.55F, 50, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 1.45F, 15, 0, 0, 1.55F, -25, 0, 0, 2.8F, 0, 0, 0))
            .build();
    // the blade driven into the floor and held while the thorns come up
    static final AnimationDefinition THORNS = Anim.of(3.6F)
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.7F, -170, 0, 10, 0.8F, -60, 0, 15, 2.9F, -60, 0, 15, 3.6F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0F, 0, 0, 0, 0.7F, -170, 0, -10, 0.8F, -60, 0, -15, 2.9F, -60, 0, -15, 3.6F, 0, 0, 0))
            .addAnimation("blade", Anim.rot(0F, 0, 0, 0, 0.7F, -10, 0, 0, 0.8F, 70, 0, 0, 2.9F, 70, 0, 0, 3.6F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 0.7F, -15, 0, 0, 0.8F, 35, 0, 0, 2.9F, 35, 0, 0, 3.6F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 0.8F, 0, -4, 0, 2.9F, 0, -4, 0, 3.6F, 0, 0, 0))
            .build();
    // gone into his cloak (0.5 s), out behind you, a cut (1.1 s)
    static final AnimationDefinition BLINK = Anim.of(1.9F)
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 0.45F, 0, -3, 0, 0.5F, 0, -3, 0, 0.6F, 0, 0, 0, 1.9F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 0.45F, 50, 0, 0, 0.6F, 10, 0, 0, 1.9F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.6F, -110, 0, 60, 1.05F, -115, 0, 65, 1.15F, -70, 0, -70, 1.5F, -55, 0, -50, 1.9F, 0, 0, 0))
            .addAnimation("torso", Anim.snap(0F, 0, 0, 0, 0.6F, 0, 35, 0, 1.05F, 0, 40, 0, 1.15F, 0, -45, 0, 1.9F, 0, 0, 0))
            .build();
    // a hand to the dark above, brought down (1.5 s): his knights rise
    static final AnimationDefinition LEGION = Anim.of(2.8F)
            .addAnimation("arm_l", Anim.rot(0F, 0, 0, 0, 0.5F, -170, 0, -15, 1.4F, -175, 0, -15, 1.55F, -20, 0, -30, 2.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.5F, -25, 0, 0, 1.4F, -25, 0, 0, 1.55F, 15, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 1.4F, -10, 0, 0, 1.55F, 20, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 1.55F, 0, -2, 0, 2.8F, 0, 0, 0))
            .build();
    // the blade held up to the dark while the stars come down
    static final AnimationDefinition STARFALL = Anim.of(3.8F)
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 0.8F, -180, 0, 5, 3F, -180, 0, 5, 3.8F, 0, 0, 0))
            .addAnimation("blade", Anim.rot(0F, 0, 0, 0, 0.8F, -35, 0, 0, 3F, -35, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0F, 0, 0, 0, 0.8F, -150, 0, -30, 3F, -150, 0, -30, 3.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.8F, -30, 0, 0, 3F, -30, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 0.8F, -10, 0, 0, 3F, -10, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 0.8F, 20, 0, 0, 3F, 20, 0, 0, 3.8F, 0, 0, 0))
            .build();
    // arms wide, rising, as the light goes (the dark falls at 2.5 s)
    static final AnimationDefinition ECLIPSE = Anim.of(3.8F)
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 1F, -90, 0, 80, 2.4F, -100, 0, 85, 2.5F, -30, 0, 20, 3.2F, -30, 0, 20, 3.8F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0F, 0, 0, 0, 1F, -90, 0, -80, 2.4F, -100, 0, -85, 2.5F, -30, 0, -20, 3.2F, -30, 0, -20, 3.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 1F, -35, 0, 0, 2.4F, -35, 0, 0, 2.5F, 10, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 1F, 0, 2, 0, 2.4F, 0, 3, 0, 2.5F, 0, -3, 0, 3.2F, 0, -3, 0, 3.8F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 1F, 35, 0, 0, 2.4F, 45, 0, 0, 2.5F, 5, 0, 0, 3.8F, 0, 0, 0))
            .build();
    // the blade driven down (1.0 s): rings of night go out from it
    static final AnimationDefinition NOVA = Anim.of(3.8F)
            .addAnimation("arm_r", Anim.snap(0F, 0, 0, 0, 0.9F, -170, 0, 20, 1F, -60, 0, 25, 3F, -60, 0, 25, 3.8F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0F, 0, 0, 0, 0.9F, -170, 0, -25, 1F, -60, 0, -20, 3F, -60, 0, -20, 3.8F, 0, 0, 0))
            .addAnimation("blade", Anim.rot(0F, 0, 0, 0, 0.9F, -10, 0, 0, 1F, 60, 0, 0, 3F, 60, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 0.9F, -10, 0, 0, 1F, 40, 0, 0, 3F, 40, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 1F, 0, -4, 0, 3F, 0, -4, 0, 3.8F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0F, 0, 0, 0, 1F, -60, 0, 0, 3F, -60, 0, 0, 3.8F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0F, 0, 0, 0, 1F, 10, 0, 0, 3F, 10, 0, 0, 3.8F, 0, 0, 0))
            .build();
    // down on one knee, leaning on the blade
    static final AnimationDefinition STAGGER = Anim.of(3F)
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 0.3F, 0, -6, 0, 2.5F, 0, -6, 0, 3F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0F, 0, 0, 0, 0.3F, -70, 0, 0, 2.5F, -70, 0, 0, 3F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0F, 0, 0, 0, 0.3F, 60, 0, 0, 2.5F, 60, 0, 0, 3F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0F, 0, 0, 0, 0.3F, 25, 0, 0, 2.5F, 25, 0, 0, 3F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 0.3F, -20, 0, 25, 2.5F, -20, 0, 25, 3F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.3F, 30, 0, 0, 2.5F, 30, 0, 0, 3F, 0, 0, 0))
            .build();
    // arms out, the dark pouring off him
    static final AnimationDefinition RAGE = Anim.of(3F)
            .addAnimation("arm_r", Anim.rot(0F, 0, 0, 0, 0.6F, -30, 0, 75, 2.4F, -30, 0, 75, 2.5F, -60, 0, 0, 3F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0F, 0, 0, 0, 0.6F, -30, 0, -75, 2.4F, -30, 0, -75, 2.5F, -60, 0, 0, 3F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.6F, -30, 0, 0, 2.4F, -30, 0, 0, 3F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0F, 0, 0, 0, 2.4F, 0, 0, 0, 2.5F, 0, -3, 0, 3F, 0, 0, 0))
            .addAnimation("cloak", Anim.rot(0F, 0, 0, 0, 0.6F, 40, 0, 0, 2.4F, 40, 0, 0, 3F, 0, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart head;

    public NhaalModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("body_root").getChild("hips").getChild("torso").getChild("head");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(Nhaal e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.5F, 2.0F);
            this.head.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.6F;
            this.head.xRot += headPitch * ((float) Math.PI / 180.0F) * 0.5F;
        }
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[Nhaal.SWEEP], SWEEP, age);
        this.animate(e.anims[Nhaal.IMPALE], IMPALE, age);
        this.animate(e.anims[Nhaal.GRASP], GRASP, age);
        this.animate(e.anims[Nhaal.BLINK], BLINK, age);
        this.animate(e.anims[Nhaal.LEGION], LEGION, age);
        this.animate(e.anims[Nhaal.STARFALL], STARFALL, age);
        this.animate(e.anims[Nhaal.ECLIPSE], ECLIPSE, age);
        this.animate(e.anims[Nhaal.NOVA], NOVA, age);
        this.animate(e.anims[Nhaal.DECREE], DECREE, age);
        this.animate(e.anims[Nhaal.THORNS], THORNS, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
