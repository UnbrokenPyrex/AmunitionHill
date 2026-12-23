package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.RedMaw;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** Varkath, the Red Maw: a crimson hound the size of a cart, a back of bone, four burning eyes. Keyframes from tools/boss_anims.py. */
public class RedMawModel extends HierarchicalModel<RedMaw> {
    static final AnimationDefinition IDLE = Anim.of(2.4F).looping()
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 1.2F, 0, 0.4F, 0, 2.4F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, -8, 0, 1.2F, 0, 8, 0, 2.4F, 0, -8, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 1.2F, 6, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 1.2F, 3, 0, 0, 2.4F, 0, 0, 0))
            .build();
    static final AnimationDefinition WALK = Anim.of(0.7F).looping()
            .addAnimation("leg_fr", Anim.rot(0F, 30, 0, 0, 0.35F, -30, 0, 0, 0.7F, 30, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 30, 0, 0, 0.35F, -30, 0, 0, 0.7F, 30, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, -30, 0, 0, 0.35F, 30, 0, 0, 0.7F, -30, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, -30, 0, 0, 0.35F, 30, 0, 0, 0.7F, -30, 0, 0))
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 0.175F, 0, 0.6F, 0, 0.35F, 0, 0, 0, 0.525F, 0, 0.6F, 0, 0.7F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 10, -12, 0, 0.35F, 10, 12, 0, 0.7F, 10, -12, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 0.35F, 4, 0, 0, 0.7F, 0, 0, 0))
            .build();
    // rears its head, then snaps (0.7 s)
    static final AnimationDefinition BITE = Anim.of(1.55F)
            .addAnimation("neck", Anim.snap(0F, 0, 0, 0, 0.55F, -25, 0, 0, 0.7F, -28, 0, 0, 0.78F, 22, 0, 0, 1F, 18, 0, 0, 1.55F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.55F, -15, 0, 0, 0.78F, 10, 0, 0, 1.55F, 0, 0, 0))
            .addAnimation("jaw", Anim.snap(0F, 0, 0, 0, 0.55F, 45, 0, 0, 0.7F, 50, 0, 0, 0.78F, 0, 0, 0, 1.55F, 0, 0, 0))
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 0.55F, 0, 0, 2, 0.78F, 0, 0, -3, 1.55F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.78F, -20, 0, 0, 1.55F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.78F, -20, 0, 0, 1.55F, 0, 0, 0))
            .build();
    // a crouch, then across the room onto the circle (lands at 1.5 s)
    static final AnimationDefinition POUNCE = Anim.of(2.4F)
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 0.85F, 0, -3, 1, 0.95F, 0, 1, -1, 1.45F, 0, 1, -1, 1.5F, 0, -2, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("chest", Anim.rot(0F, 0, 0, 0, 0.85F, 8, 0, 0, 0.95F, -15, 0, 0, 1.45F, 5, 0, 0, 1.5F, 10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.85F, 20, 0, 0, 0.95F, -65, 0, 0, 1.45F, -50, 0, 0, 1.5F, 10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.85F, 20, 0, 0, 0.95F, -65, 0, 0, 1.45F, -50, 0, 0, 1.5F, 10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, 0, 0, 0, 0.85F, -25, 0, 0, 0.95F, 55, 0, 0, 1.45F, 40, 0, 0, 1.5F, -10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 0, 0, 0, 0.85F, -25, 0, 0, 0.95F, 55, 0, 0, 1.45F, 40, 0, 0, 1.5F, -10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.95F, 35, 0, 0, 1.45F, 40, 0, 0, 1.55F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.95F, 30, 0, 0, 1.5F, 10, 0, 0, 1.8F, 0, 0, 0, 2.4F, 0, 0, 0))
            .build();
    // winds round, then spins once, the tail whipping out (0.8 s to 1.1 s)
    static final AnimationDefinition TAIL = Anim.of(1.9F)
            .addAnimation("body_root", Anim.snap(0F, 0, 0, 0, 0.75F, 0, -35, 0, 0.8F, 0, -35, 0, 1.1F, 0, 325, 0, 1.9F, 0, 360, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.75F, 20, -30, 0, 1.1F, 25, 40, 0, 1.9F, 0, 0, 0))
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 0.75F, 0, -1, 0, 1.9F, 0, 0, 0))
            .build();
    // crouched to pounce (0.8 s), then up and back, the tail whipping round (1.4 s)
    static final AnimationDefinition FEINT = Anim.of(2.4F)
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 0.75F, 0, -2, 1, 0.85F, 0, 1, -2, 1.4F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.75F, 30, 0, 0, 0.85F, -40, 0, 0, 1.4F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.75F, 30, 0, 0, 0.85F, -40, 0, 0, 1.4F, 0, 0, 0, 2.4F, 0, 0, 0))
            .addAnimation("body_root", Anim.snap(0F, 0, 0, 0, 1.2F, 0, 0, 0, 1.25F, 0, -30, 0, 1.6F, 0, 330, 0, 2.4F, 0, 360, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 1.2F, 20, -30, 0, 1.6F, 25, 45, 0, 2.4F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.75F, 25, 0, 0, 1.2F, 0, 0, 0, 2.4F, 0, 0, 0))
            .build();
    // three short bursts of speed, low to the ground
    static final AnimationDefinition ZIGZAG = Anim.of(3.7F)
            .addAnimation("chest", Anim.pos(0F, 0, 0, 0, 0.4F, 0, -2, 0, 0.6F, 0, -1, 0, 1.1F, 0, -2, 0, 1.3F, 0, -1, 0, 1.8F, 0, -2, 0, 2.0F, 0, -1, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.6F, -50, 0, 0, 0.7F, 40, 0, 0, 1.3F, -50, 0, 0, 1.4F, 40, 0, 0, 2.0F, -50, 0, 0, 2.1F, 40, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.6F, -40, 0, 0, 0.7F, 50, 0, 0, 1.3F, -40, 0, 0, 1.4F, 50, 0, 0, 2.0F, -40, 0, 0, 2.1F, 50, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 0, 0, 0, 0.6F, 40, 0, 0, 0.7F, -40, 0, 0, 1.3F, 40, 0, 0, 1.4F, -40, 0, 0, 2.0F, 40, 0, 0, 2.1F, -40, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, 0, 0, 0, 0.6F, 50, 0, 0, 0.7F, -30, 0, 0, 1.3F, 50, 0, 0, 1.4F, -30, 0, 0, 2.0F, 50, 0, 0, 2.1F, -30, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.6F, 30, 0, 0, 2.2F, 30, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.6F, -20, 0, 0, 2.2F, -20, 0, 0, 3.7F, 0, 0, 0))
            .build();
    // head down, a paw scraping, then a gallop down the line (1.1 s to 2.0 s)
    static final AnimationDefinition CHARGE = Anim.of(3.1F)
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.3F, 0, 0, 0, 0.5F, -30, 0, 0, 0.7F, 20, 0, 0, 0.9F, -30, 0, 0, 1.1F, 0, 0, 0, 1.25F, -45, 0, 0, 1.4F, 40, 0, 0, 1.55F, -45, 0, 0, 1.7F, 40, 0, 0, 1.85F, -45, 0, 0, 2F, 40, 0, 0, 2.05F, 0, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 1.1F, 0, 0, 0, 1.25F, -40, 0, 0, 1.4F, 45, 0, 0, 1.55F, -40, 0, 0, 1.7F, 45, 0, 0, 1.85F, -40, 0, 0, 2F, 45, 0, 0, 2.05F, 0, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, 0, 0, 0, 1.1F, 0, 0, 0, 1.25F, 40, 0, 0, 1.4F, -40, 0, 0, 1.55F, 40, 0, 0, 1.7F, -40, 0, 0, 1.85F, 40, 0, 0, 2F, -40, 0, 0, 2.05F, 0, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 0, 0, 0, 1.1F, 0, 0, 0, 1.25F, 45, 0, 0, 1.4F, -45, 0, 0, 1.55F, 45, 0, 0, 1.7F, -45, 0, 0, 1.85F, 45, 0, 0, 2F, -45, 0, 0, 2.05F, 0, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 0.3F, 30, 0, 0, 2F, 30, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.3F, 10, 0, 0, 2F, 10, 0, 0, 3.1F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 0.3F, 0, -1.5F, 0, 2F, 0, -1.5F, 0, 3.1F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 1.1F, 25, 0, 0, 2F, 25, 0, 0, 3.1F, 0, 0, 0))
            .build();
    // rears up and howls (the geysers come at 2.2 s)
    static final AnimationDefinition HOWL = Anim.of(3.7F)
            .addAnimation("chest", Anim.rot(0F, 0, 0, 0, 0.9F, -28, 0, 0, 2.6F, -28, 0, 0, 2.75F, 8, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("haunch", Anim.rot(0F, 0, 0, 0, 0.9F, 28, 0, 0, 2.6F, 28, 0, 0, 2.75F, -8, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.9F, -40, 0, 0, 1.75F, -20, 0, 0, 2.6F, -40, 0, 0, 2.75F, 5, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.9F, -20, 0, 0, 1.75F, -40, 0, 0, 2.6F, -20, 0, 0, 2.75F, 5, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 0.9F, -35, 0, 0, 2.6F, -35, 0, 0, 2.75F, 10, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.9F, -10, 0, 0, 2.6F, -10, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.9F, 50, 0, 0, 2.6F, 50, 0, 0, 2.75F, 0, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.9F, 35, 0, 0, 2.6F, 35, 0, 0, 3.7F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 2.75F, 0, -2, 0, 3.7F, 0, 0, 0))
            .build();
    // three pounces, a second and a half each
    static final AnimationDefinition FRENZY = Anim.of(5.5F)
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 0.55F, 0, -3, 1, 0.65F, 0, 1, -1, 1.15F, 0, 1, -1, 1.2F, 0, -2, 0, 1.5F, 0, 0, 0, 2.05F, 0, -3, 1, 2.15F, 0, 1, -1, 2.65F, 0, 1, -1, 2.7F, 0, -2, 0, 3F, 0, 0, 0, 3.55F, 0, -3, 1, 3.65F, 0, 1, -1, 4.15F, 0, 1, -1, 4.2F, 0, -2, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("chest", Anim.rot(0F, 0, 0, 0, 0.55F, 8, 0, 0, 0.65F, -15, 0, 0, 1.15F, 5, 0, 0, 1.2F, 10, 0, 0, 1.5F, 0, 0, 0, 2.05F, 8, 0, 0, 2.15F, -15, 0, 0, 2.65F, 5, 0, 0, 2.7F, 10, 0, 0, 3F, 0, 0, 0, 3.55F, 8, 0, 0, 3.65F, -15, 0, 0, 4.15F, 5, 0, 0, 4.2F, 10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.55F, 20, 0, 0, 0.65F, -65, 0, 0, 1.15F, -50, 0, 0, 1.2F, 10, 0, 0, 1.5F, 0, 0, 0, 2.05F, 20, 0, 0, 2.15F, -65, 0, 0, 2.65F, -50, 0, 0, 2.7F, 10, 0, 0, 3F, 0, 0, 0, 3.55F, 20, 0, 0, 3.65F, -65, 0, 0, 4.15F, -50, 0, 0, 4.2F, 10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.55F, 20, 0, 0, 0.65F, -65, 0, 0, 1.15F, -50, 0, 0, 1.2F, 10, 0, 0, 1.5F, 0, 0, 0, 2.05F, 20, 0, 0, 2.15F, -65, 0, 0, 2.65F, -50, 0, 0, 2.7F, 10, 0, 0, 3F, 0, 0, 0, 3.55F, 20, 0, 0, 3.65F, -65, 0, 0, 4.15F, -50, 0, 0, 4.2F, 10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, 0, 0, 0, 0.55F, -25, 0, 0, 0.65F, 55, 0, 0, 1.15F, 40, 0, 0, 1.2F, -10, 0, 0, 1.5F, 0, 0, 0, 2.05F, -25, 0, 0, 2.15F, 55, 0, 0, 2.65F, 40, 0, 0, 2.7F, -10, 0, 0, 3F, 0, 0, 0, 3.55F, -25, 0, 0, 3.65F, 55, 0, 0, 4.15F, 40, 0, 0, 4.2F, -10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 0, 0, 0, 0.55F, -25, 0, 0, 0.65F, 55, 0, 0, 1.15F, 40, 0, 0, 1.2F, -10, 0, 0, 1.5F, 0, 0, 0, 2.05F, -25, 0, 0, 2.15F, 55, 0, 0, 2.65F, 40, 0, 0, 2.7F, -10, 0, 0, 3F, 0, 0, 0, 3.55F, -25, 0, 0, 3.65F, 55, 0, 0, 4.15F, 40, 0, 0, 4.2F, -10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.65F, 35, 0, 0, 1.15F, 40, 0, 0, 1.25F, 0, 0, 0, 1.5F, 0, 0, 0, 2.15F, 35, 0, 0, 2.65F, 40, 0, 0, 2.75F, 0, 0, 0, 3F, 0, 0, 0, 3.65F, 35, 0, 0, 4.15F, 40, 0, 0, 4.25F, 0, 0, 0, 5.5F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.65F, 30, 0, 0, 1.2F, 10, 0, 0, 1.5F, 0, 0, 0, 2.15F, 30, 0, 0, 2.7F, 10, 0, 0, 3F, 0, 0, 0, 3.65F, 30, 0, 0, 4.2F, 10, 0, 0, 4.5F, 0, 0, 0, 5.5F, 0, 0, 0))
            .build();
    // its legs go out from under it
    static final AnimationDefinition STAGGER = Anim.of(3F)
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 0.25F, 0, -5, 0, 2.6F, 0, -5, 0, 3F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.25F, -30, 0, 30, 2.6F, -30, 0, 30, 3F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.25F, -30, 0, -30, 2.6F, -30, 0, -30, 3F, 0, 0, 0))
            .addAnimation("leg_rr", Anim.rot(0F, 0, 0, 0, 0.25F, 20, 0, 20, 2.6F, 20, 0, 20, 3F, 0, 0, 0))
            .addAnimation("leg_rl", Anim.rot(0F, 0, 0, 0, 0.25F, 20, 0, -20, 2.6F, 20, 0, -20, 3F, 0, 0, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 0.25F, 35, 0, 0, 2.6F, 35, 0, 0, 3F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.4F, 25, 0, 0, 1F, 15, 0, 0, 1.6F, 25, 0, 0, 2.6F, 20, 0, 0, 3F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.25F, -30, 0, 0, 2.6F, -30, 0, 0, 3F, 0, 0, 0))
            .build();
    // rears and howls, then crashes down (2.5 s)
    static final AnimationDefinition RAGE = Anim.of(3F)
            .addAnimation("chest", Anim.rot(0F, 0, 0, 0, 0.5F, -28, 0, 0, 2.3F, -28, 0, 0, 2.5F, 8, 0, 0, 3F, 0, 0, 0))
            .addAnimation("haunch", Anim.rot(0F, 0, 0, 0, 0.5F, 28, 0, 0, 2.3F, 28, 0, 0, 2.5F, -8, 0, 0, 3F, 0, 0, 0))
            .addAnimation("leg_fr", Anim.rot(0F, 0, 0, 0, 0.5F, -40, 0, 0, 1.4F, -20, 0, 0, 2.3F, -40, 0, 0, 2.5F, 5, 0, 0, 3F, 0, 0, 0))
            .addAnimation("leg_fl", Anim.rot(0F, 0, 0, 0, 0.5F, -20, 0, 0, 1.4F, -40, 0, 0, 2.3F, -20, 0, 0, 2.5F, 5, 0, 0, 3F, 0, 0, 0))
            .addAnimation("neck", Anim.rot(0F, 0, 0, 0, 0.5F, -35, 0, 0, 2.3F, -35, 0, 0, 2.5F, 10, 0, 0, 3F, 0, 0, 0))
            .addAnimation("head", Anim.rot(0F, 0, 0, 0, 0.5F, -10, 0, 0, 2.3F, -10, 0, 0, 3F, 0, 0, 0))
            .addAnimation("jaw", Anim.rot(0F, 0, 0, 0, 0.5F, 55, 0, 0, 2.3F, 55, 0, 0, 2.5F, 0, 0, 0, 3F, 0, 0, 0))
            .addAnimation("tail", Anim.rot(0F, 0, 0, 0, 0.5F, 35, 0, 0, 2.3F, 35, 0, 0, 3F, 0, 0, 0))
            .addAnimation("body_root", Anim.pos(0F, 0, 0, 0, 2.5F, 0, -2, 0, 3F, 0, 0, 0))
            .build();

    private final ModelPart root;
    private final ModelPart neck;

    public RedMawModel(ModelPart root) {
        this.root = root;
        this.neck = root.getChild("body_root").getChild("chest").getChild("neck");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(RedMaw e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.8F, 2.0F);
            this.neck.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.5F;
            this.neck.xRot += headPitch * ((float) Math.PI / 180.0F) * 0.4F;
        }
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[RedMaw.BITE], BITE, age);
        this.animate(e.anims[RedMaw.POUNCE], POUNCE, age);
        this.animate(e.anims[RedMaw.TAIL], TAIL, age);
        this.animate(e.anims[RedMaw.CHARGE], CHARGE, age);
        this.animate(e.anims[RedMaw.HOWL], HOWL, age);
        this.animate(e.anims[RedMaw.FRENZY], FRENZY, age);
        this.animate(e.anims[RedMaw.FEINT], FEINT, age);
        this.animate(e.anims[RedMaw.ZIGZAG], ZIGZAG, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
