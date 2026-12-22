package com.dusklegion.client.boss;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Short-hand for keyframe animations: {@code rot("arm_r", 0, 0,0,0,  0.8f, -110,0,50, ...)} is a rotation channel with
 * keys at 0 and 0.8 seconds (degrees). Positions are in pixels, up positive (Blockbench's way).
 */
final class Anim {
    private Anim() {
    }

    static AnimationDefinition.Builder of(float seconds) {
        return AnimationDefinition.Builder.withLength(seconds);
    }

    static AnimationChannel rot(float... k) {
        return channel(AnimationChannel.Targets.ROTATION, false, k);
    }

    /** Rotation with straight (snappy) steps between keys: for the blow itself. */
    static AnimationChannel snap(float... k) {
        return channel(AnimationChannel.Targets.ROTATION, true, k);
    }

    static AnimationChannel pos(float... k) {
        return channel(AnimationChannel.Targets.POSITION, false, k);
    }

    private static AnimationChannel channel(AnimationChannel.Target target, boolean linear, float... k) {
        Keyframe[] frames = new Keyframe[k.length / 4];
        for (int i = 0; i < frames.length; i++) {
            float t = k[i * 4], x = k[i * 4 + 1], y = k[i * 4 + 2], z = k[i * 4 + 3];
            frames[i] = new Keyframe(t, target == AnimationChannel.Targets.POSITION ? KeyframeAnimations.posVec(x, y, z)
                    : KeyframeAnimations.degreeVec(x, y, z), linear ? AnimationChannel.Interpolations.LINEAR : AnimationChannel.Interpolations.CATMULLROM);
        }
        return new AnimationChannel(target, frames);
    }
}
