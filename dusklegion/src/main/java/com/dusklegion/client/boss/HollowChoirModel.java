package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.HollowChoir;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Ilsyne: a robed singer with a porcelain mask, a turning halo, four bells circling her. */
public class HollowChoirModel extends HierarchicalModel<HollowChoir> {
    static final AnimationDefinition IDLE = Anim.of(4.0F).looping()
            .addAnimation("torso", Anim.rot(0, 0, 0, 2, 2.0F, 3, 0, -2, 4.0F, 0, 0, 2))
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 2.0F, -8, 0, 6, 4.0F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 2.0F, -8, 0, -6, 4.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 2.0F, 4, 0, 0, 4.0F, 0, 0, 0))
            .build();
    // a hand flung forward five times (0.8 to 1.3 s)
    static final AnimationDefinition BOLTS = Anim.of(2.0F)
            .addAnimation("sleeve_r", Anim.snap(0, 0, 0, 0, 0.7F, -120, 0, 30, 0.8F, -90, 0, -10, 0.9F, -110, 0, 20, 1.0F, -90, 0, -10, 1.1F, -110, 0, 20,
                    1.2F, -90, 0, -10, 1.3F, -100, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.7F, 0, 20, 0, 1.0F, 5, -10, 0, 2.0F, 0, 0, 0))
            .build();
    // both arms out to the sides, the head thrown back: beams at 1.5 s
    static final AnimationDefinition BEAMS = Anim.of(2.6F)
            .addAnimation("sleeve_r", Anim.snap(0, 0, 0, 0, 1.4F, -60, 0, 100, 1.5F, -80, 0, 60, 2.0F, -80, 0, 60, 2.6F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.snap(0, 0, 0, 0, 1.4F, -60, 0, -100, 1.5F, -80, 0, -60, 2.0F, -80, 0, -60, 2.6F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 1.4F, -30, 0, 0, 1.6F, 10, 0, 0, 2.6F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 1.4F, -15, 0, 0, 1.6F, 15, 0, 0, 2.6F, 0, 0, 0))
            .build();
    // arms flung wide, turning slowly with the beams
    static final AnimationDefinition CANON = Anim.of(4.8F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 0.9F, -20, 0, 95, 4.0F, -20, 0, 95, 4.8F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 0.9F, -20, 0, -95, 4.0F, -20, 0, -95, 4.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.9F, -25, 0, 0, 4.0F, -25, 0, 0, 4.8F, 0, 0, 0))
            .addAnimation("body_root", Anim.rot(0, 0, 0, 0, 1.0F, 0, 0, 0, 4.0F, 0, 180, 0, 4.8F, 0, 180, 0))
            .build();
    // hands to her face, singing over you; the circles burst at 3.5 s
    static final AnimationDefinition DIRGE = Anim.of(4.3F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 0.8F, -130, 0, -30, 3.4F, -130, 0, -30, 3.5F, -60, 0, 80, 4.3F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 0.8F, -130, 0, 30, 3.4F, -130, 0, 30, 3.5F, -60, 0, -80, 4.3F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.8F, 20, 0, 0, 3.4F, 20, 0, 0, 3.5F, -35, 0, 0, 4.3F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.8F, 15, 0, 0, 3.4F, 15, 0, 0, 3.5F, -20, 0, 0, 4.3F, 0, 0, 0))
            .build();
    // arms crossed, and she is gone at 0.7 s
    static final AnimationDefinition BLINK = Anim.of(1.3F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 0.6F, -70, 0, -60, 0.8F, -70, 0, -60, 1.3F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 0.6F, -70, 0, 60, 0.8F, -70, 0, 60, 1.3F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0, 0, 0, 0, 0.65F, 0, 4, 0, 0.75F, 0, -2, 0, 1.3F, 0, 0, 0))
            .build();
    // both arms high, singing: the circles fall at 1.7 s
    static final AnimationDefinition HYMN = Anim.of(2.8F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 1.0F, -170, 0, 20, 1.6F, -175, 0, 25, 1.8F, -120, 0, 40, 2.8F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 1.0F, -170, 0, -20, 1.6F, -175, 0, -25, 1.8F, -120, 0, -40, 2.8F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 1.0F, -25, 0, 0, 1.6F, -30, 0, 0, 2.8F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0, 0, 0, 0, 1.6F, 0, 3, 0, 1.8F, 0, 1, 0, 2.8F, 0, 0, 0))
            .build();
    // she opens wide, as if to swallow the room: the Silence at 2.0 s
    static final AnimationDefinition SILENCE = Anim.of(3.4F)
            .addAnimation("sleeve_r", Anim.snap(0, 0, 0, 0, 1.9F, -20, 0, 115, 2.0F, -10, 0, 120, 2.8F, -10, 0, 110, 3.4F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.snap(0, 0, 0, 0, 1.9F, -20, 0, -115, 2.0F, -10, 0, -120, 2.8F, -10, 0, -110, 3.4F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 1.9F, -25, 0, 0, 2.1F, 10, 0, 0, 3.4F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 1.9F, -40, 0, 0, 2.1F, 0, 0, 0, 3.4F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0, 0, 0, 0, 1.9F, 0, 5, 0, 2.1F, 0, 0, 0, 3.4F, 0, 0, 0))
            .build();
    static final AnimationDefinition WRAITHS = Anim.of(1.9F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 1.1F, -140, 0, 40, 1.3F, -140, 0, 40, 1.9F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 1.1F, -140, 0, -40, 1.3F, -140, 0, -40, 1.9F, 0, 0, 0))
            .build();
    static final AnimationDefinition STAGGER = Anim.of(3.0F)
            .addAnimation("body_root", Anim.pos(0, 0, 0, 0, 0.3F, 0, -7, 0, 2.6F, 0, -7, 0, 3.0F, 0, 0, 0))
            .addAnimation("torso", Anim.rot(0, 0, 0, 0, 0.3F, 40, 0, 0, 2.6F, 35, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.3F, 30, 0, 0, 2.6F, 30, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 0.3F, 20, 0, 5, 2.6F, 20, 0, 5, 3.0F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 0.3F, 20, 0, -5, 2.6F, 20, 0, -5, 3.0F, 0, 0, 0))
            .build();
    static final AnimationDefinition RAGE = Anim.of(3.0F)
            .addAnimation("sleeve_r", Anim.rot(0, 0, 0, 0, 0.6F, -30, 0, 110, 2.4F, -30, 0, 110, 3.0F, 0, 0, 0))
            .addAnimation("sleeve_l", Anim.rot(0, 0, 0, 0, 0.6F, -30, 0, -110, 2.4F, -30, 0, -110, 3.0F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0, 0, 0, 0, 0.6F, -45, 0, 0, 2.4F, -45, 0, 0, 3.0F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0, 0, 0, 0, 0.6F, 0, 6, 0, 2.4F, 0, 6, 0, 3.0F, 0, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart torso;
    private final ModelPart halo;
    private final ModelPart[] bells = new ModelPart[4];

    public HollowChoirModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("body_root");
        this.torso = body.getChild("skirt").getChild("torso");
        this.halo = this.torso.getChild("head").getChild("halo");
        for (int i = 0; i < 4; i++) {
            this.bells[i] = body.getChild("bell_" + (i + 1));
        }
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(HollowChoir e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        // the halo turns, the bells circle her and bob, faster when she rages
        float speed = e.phase() >= 1 ? 1.8F : 1.0F;
        this.halo.yRot = age * 0.05F * speed;
        for (int i = 0; i < 4; i++) {
            float a = age * 0.06F * speed + i * Mth.HALF_PI;
            this.bells[i].x = Mth.cos(a) * 11.0F;
            this.bells[i].z = Mth.sin(a) * 11.0F;
            this.bells[i].y = -22.0F + Mth.sin(age * 0.12F + i) * 2.0F;
            this.bells[i].yRot = -a;
        }
        this.torso.xRot += Math.min(0.4F, limbSwingAmount * 0.5F);
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[HollowChoir.BOLTS], BOLTS, age);
        this.animate(e.anims[HollowChoir.BEAMS], BEAMS, age);
        this.animate(e.anims[HollowChoir.BLINK], BLINK, age);
        this.animate(e.anims[HollowChoir.HYMN], HYMN, age);
        this.animate(e.anims[HollowChoir.SILENCE], SILENCE, age);
        this.animate(e.anims[HollowChoir.WRAITHS], WRAITHS, age);
        this.animate(e.anims[HollowChoir.CANON], CANON, age);
        this.animate(e.anims[HollowChoir.DIRGE], DIRGE, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
