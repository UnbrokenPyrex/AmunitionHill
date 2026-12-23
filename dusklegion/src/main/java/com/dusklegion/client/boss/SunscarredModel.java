package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.Sunscarred;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** Gorrask: a hunched hulk, horns and tusks, a burning stone maul in his right fist. */
public class SunscarredModel extends HierarchicalModel<Sunscarred> {
    static final AnimationDefinition IDLE = Anim.of(4.0F).looping()
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 2.0F, 3, 0, 0, 4.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 2.0F, -4, 4, 0, 4.0F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 2.0F, 0, 0, -4, 4.0F, 0, 0, 0))
            .build();
    static final AnimationDefinition WALK = Anim.of(1.6F).looping()
            .addAnimation("leg_r", Anim.rot(0, 22, 0, 0, 0.8F, -22, 0, 0, 1.6F, 22, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, -22, 0, 0, 0.8F, 22, 0, 0, 1.6F, -22, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, -12, 0, 0, 0.8F, 12, 0, 0, 1.6F, -12, 0, 0))
            .addAnimation("chest", Anim.rot(0, 0, 0, 3, 0.8F, 0, 0, -3, 1.6F, 0, 0, 3))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.4F, 0, 0.8F, 0, 0.8F, 0, 0, 0, 1.2F, 0, 0.8F, 0, 1.6F, 0, 0, 0))
            .build();
    // maul overhead in both hands, down at 1.3 s
    static final AnimationDefinition SMASH = Anim.of(2.7F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.15F, -160, 0, -15, 1.2F, -158, 0, -15, 1.3F, -40, 0, -10, 2.2F, -40, 0, -10, 2.7F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 1.15F, -160, 0, 25, 1.2F, -158, 0, 25, 1.3F, -45, 0, 30, 2.2F, -45, 0, 30, 2.7F, 0, 0, 0))
            .addAnimation("maul", Anim.rot(0, 0, 0, 0, 1.15F, -40, 0, 0, 1.3F, 10, 0, 0, 2.2F, 10, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("chest", Anim.snap(0, 0, 0, 0, 1.15F, -15, 0, 0, 1.2F, -15, 0, 0, 1.3F, 30, 0, 0, 2.2F, 28, 0, 0, 2.7F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 1.15F, 0, 0, 1, 1.3F, 0, -3, -1, 2.2F, 0, -3, -1, 2.7F, 0, 0, 0))
            .build();
    // the free hand shoots out and grabs (0.65 s), then flings over the shoulder
    static final AnimationDefinition SEIZE = Anim.of(1.95F)
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 0.6F, -95, 0, 10, 0.7F, -100, 0, 5, 0.9F, -170, 0, -20, 1.4F, -150, 0, -15, 1.95F, 0, 0, 0))
            .addAnimation("chest", Anim.snap(0, 0, 0, 0, 0.6F, 15, -20, 0, 0.7F, 20, -20, 0, 0.9F, -20, 20, 0, 1.4F, -10, 10, 0, 1.95F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.6F, 10, 0, 0, 0.9F, -15, 0, 0, 1.95F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.65F, -25, 0, 0, 1.4F, -20, 0, 0, 1.95F, 0, 0, 0))
            .build();
    // the maul held up to the sky through the whole fall of rocks
    static final AnimationDefinition METEORS = Anim.of(4.2F)
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.8F, -175, 0, -10, 3.4F, -175, 0, -10, 4.2F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.8F, -175, 0, 15, 3.4F, -175, 0, 15, 4.2F, 0, 0, 0))
            .addAnimation("maul", Anim.rot(0, 0, 0, 0, 0.8F, -20, 0, 0, 3.4F, -20, 0, 0, 4.2F, 0, 0, 0))
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 0.8F, -25, 0, 0, 3.4F, -25, 0, 0, 4.2F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.8F, -35, 0, 0, 3.4F, -35, 0, 0, 4.2F, 0, 0, 0))
            .build();
    // pulled back to his right, then a flat sweep across at 1.1 s
    static final AnimationDefinition SWEEP = Anim.of(2.2F)
            .addAnimation("chest", Anim.snap(0, 0, 0, 0, 1.0F, 0, 50, 0, 1.05F, 0, 48, 0, 1.15F, 0, -60, 0, 1.6F, 0, -55, 0, 2.2F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.0F, -80, 0, 70, 1.15F, -80, 0, -50, 1.6F, -70, 0, -45, 2.2F, 0, 0, 0))
            .addAnimation("maul", Anim.rot(0, 0, 0, 0, 1.0F, -30, 0, 0, 1.15F, 0, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 1.15F, -20, 0, 0, 1.6F, -20, 0, 0, 2.2F, 0, 0, 0))
            .build();
    // stoops for a boulder, heaves it overhead, throws at 1.5 s
    static final AnimationDefinition HURL = Anim.of(2.9F)
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 0.45F, 40, 0, 0, 1.2F, -15, 0, 0, 1.5F, 25, 0, 0, 2.3F, 20, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 0.45F, -10, 0, -10, 1.2F, -170, 0, 10, 1.4F, -175, 0, 10, 1.5F, -40, 0, 0, 2.3F, -30, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.45F, 0, -3, 0, 1.2F, 0, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 1.2F, -20, 0, 0, 1.5F, 10, 0, 0, 2.9F, 0, 0, 0))
            .build();
    // three pounds of the maul: 1.2, 1.7 and 2.2 s
    static final AnimationDefinition QUAKE = Anim.of(4.1F)
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.1F, -160, 0, -15, 1.2F, -35, 0, -10, 1.45F, -110, 0, -10, 1.7F, -35, 0, -10, 1.95F, -110, 0, -10,
                    2.2F, -35, 0, -10, 3.4F, -35, 0, -10, 4.1F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 1.1F, -160, 0, 25, 1.2F, -40, 0, 30, 1.45F, -110, 0, 30, 1.7F, -40, 0, 30, 1.95F, -110, 0, 30,
                    2.2F, -40, 0, 30, 3.4F, -40, 0, 30, 4.1F, 0, 0, 0))
            .addAnimation("maul", Anim.rot(0, 0, 0, 0, 1.1F, -40, 0, 0, 1.2F, 15, 0, 0, 3.4F, 15, 0, 0, 4.1F, 0, 0, 0))
            .addAnimation("chest", Anim.snap(0, 0, 0, 0, 1.1F, -15, 0, 0, 1.2F, 30, 0, 0, 1.45F, 10, 0, 0, 1.7F, 30, 0, 0, 1.95F, 10, 0, 0, 2.2F, 30, 0, 0,
                    3.4F, 28, 0, 0, 4.1F, 0, 0, 0))
            .build();
    // a roar with the maul raised, then down at 1.5 s: the floor splits
    static final AnimationDefinition FISSURES = Anim.of(2.8F)
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.6F, -35, 0, 0, 1.3F, -35, 0, 0, 1.5F, 10, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("arm_r", Anim.snap(0, 0, 0, 0, 1.35F, -170, 0, -10, 1.5F, -35, 0, -10, 2.2F, -35, 0, -10, 2.8F, 0, 0, 0))
            .addAnimation("arm_l", Anim.snap(0, 0, 0, 0, 0.6F, -30, 0, -60, 1.35F, -170, 0, 20, 1.5F, -40, 0, 30, 2.2F, -40, 0, 30, 2.8F, 0, 0, 0))
            .addAnimation("chest", Anim.snap(0, 0, 0, 0, 0.6F, -20, 0, 0, 1.35F, -15, 0, 0, 1.5F, 35, 0, 0, 2.2F, 30, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("maul", Anim.rot(0, 0, 0, 0, 1.35F, -40, 0, 0, 1.5F, 15, 0, 0, 2.8F, 0, 0, 0))
            .build();
    // head down, then a pounding run from 1.0 to 1.8 s
    static final AnimationDefinition CHARGE = Anim.of(2.9F)
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 0.9F, 30, 0, 0, 1.8F, 30, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.9F, 20, 0, 0, 1.8F, 20, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.9F, 30, 0, 20, 1.8F, 30, 0, 20, 2.9F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.9F, 30, 0, -20, 1.8F, 30, 0, -20, 2.9F, 0, 0, 0))
            .addAnimation("leg_r", Anim.snap(0, 0, 0, 0, 1.0F, 35, 0, 0, 1.2F, -35, 0, 0, 1.4F, 35, 0, 0, 1.6F, -35, 0, 0, 1.8F, 35, 0, 0, 2.9F, 0, 0, 0))
            .addAnimation("leg_l", Anim.snap(0, 0, 0, 0, 1.0F, -35, 0, 0, 1.2F, 35, 0, 0, 1.4F, -35, 0, 0, 1.6F, 35, 0, 0, 1.8F, -35, 0, 0, 2.9F, 0, 0, 0))
            .build();
    static final AnimationDefinition STAGGER = Anim.of(3.0F)
            .addAnimation("hips", Anim.pos(0, 0, 0, 0, 0.3F, 0, -6, 0, 2.6F, 0, -6, 0, 3.0F, 0, 0, 0))
            .addAnimation("leg_r", Anim.rot(0, 0, 0, 0, 0.3F, -80, 0, 0, 2.6F, -80, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("leg_l", Anim.rot(0, 0, 0, 0, 0.3F, 70, 0, 0, 2.6F, 70, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 0.3F, 35, 0, 0, 2.6F, 30, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.3F, 15, 0, 15, 2.6F, 15, 0, 15, 3.0F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.3F, 15, 0, -15, 2.6F, 15, 0, -15, 3.0F, 0, 0, 0))
            .build();
    static final AnimationDefinition RAGE = Anim.of(3.0F)
            .addAnimation("chest", Anim.rot(0, 0, 0, 0, 0.6F, -25, 0, 0, 2.4F, -25, 0, 0, 2.5F, 30, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.6F, -40, 0, 0, 2.4F, -40, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_r", Anim.rot(0, 0, 0, 0, 0.6F, -40, 0, 80, 2.4F, -40, 0, 80, 2.5F, -40, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("arm_l", Anim.rot(0, 0, 0, 0, 0.6F, -40, 0, -80, 2.4F, -40, 0, -80, 2.5F, -40, 0, 0, 3.0F, 0, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart rock;

    public SunscarredModel(ModelPart root) {
        this.root = root;
        ModelPart chest = root.getChild("body_root").getChild("hips").getChild("belly").getChild("chest");
        this.head = chest.getChild("head");
        this.rock = chest.getChild("arm_l").getChild("rock");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(Sunscarred e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.4F, 2.0F);
            this.head.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.5F;
        }
        float t = e.moveAge(age - (int) age) / 20.0F;
        // the boulder is in his hand from when he picks it up until he lets it go
        this.rock.visible = m == Sunscarred.HURL && t > 0.45F && t < 1.5F;
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[Sunscarred.SMASH], SMASH, age);
        this.animate(e.anims[Sunscarred.SWEEP], SWEEP, age);
        this.animate(e.anims[Sunscarred.HURL], HURL, age);
        this.animate(e.anims[Sunscarred.QUAKE], QUAKE, age);
        this.animate(e.anims[Sunscarred.FISSURES], FISSURES, age);
        this.animate(e.anims[Sunscarred.CHARGE], CHARGE, age);
        this.animate(e.anims[Sunscarred.SEIZE], SEIZE, age);
        this.animate(e.anims[Sunscarred.METEORS], METEORS, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
