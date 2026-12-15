package com.tacztycoon.client.support;

import com.tacztycoon.registry.ModSounds;
import com.tacztycoon.support.StrikeJet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;

/** Client side of fire support: the jet's roar follows the jet. */
public final class SupportClient {

    private SupportClient() {
    }


    public static void jetSound(StrikeJet jet) {
        Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(ModSounds.JET_FLYBY.get(), SoundSource.HOSTILE,
                10.0F, 1.0F, jet, jet.getId()));
    }
}
