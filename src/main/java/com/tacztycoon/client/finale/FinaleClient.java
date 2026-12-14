package com.tacztycoon.client.finale;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.finale.EvacHelicopter;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** The evac helicopter's rotor sound, following it around. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class FinaleClient {
    private static final Map<EvacHelicopter, RotorSound> SOUNDS = new WeakHashMap<>();

    private FinaleClient() {
    }

    @SubscribeEvent
    public static void onGuiPre(net.minecraftforge.client.event.RenderGuiEvent.Pre event) {
        com.tacztycoon.client.HordeHud.resetBossBottom();
    }

    @SubscribeEvent
    public static void onBossBar(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress event) {
        com.tacztycoon.client.HordeHud.bossBar(event.getY() + 6);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null) {
            return;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EvacHelicopter h) {
                RotorSound s = SOUNDS.get(h);
                if (s == null || s.isStopped()) {
                    s = new RotorSound(h);
                    SOUNDS.put(h, s);
                    mc.getSoundManager().play(s);
                }
            }
        }
    }

    static final class RotorSound extends AbstractTickableSoundInstance {
        private final EvacHelicopter heli;

        RotorSound(EvacHelicopter heli) {
            super(ModSounds.HELI_ROTOR.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.heli = heli;
            this.looping = true;
            this.delay = 0;
            this.volume = 4.0F;
            this.x = heli.getX();
            this.y = heli.getY();
            this.z = heli.getZ();
        }

        @Override
        public void tick() {
            if (heli.isRemoved()) {
                stop();
                return;
            }
            this.x = heli.getX();
            this.y = heli.getY() + 2.0D;
            this.z = heli.getZ();
            this.pitch = heli.phase() == EvacHelicopter.WAITING ? 0.92F : 1.0F;
        }
    }
}
