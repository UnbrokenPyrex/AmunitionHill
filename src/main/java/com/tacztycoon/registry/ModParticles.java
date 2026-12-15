package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Warning particles. They glow (full brightness, so they show at night) and always render, whatever the particle
 * setting: the armed undead's aim laser (dim while tracking, bright once locked) and the danger rings on the ground.
 */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, TaczTycoon.MODID);

    public static final RegistryObject<SimpleParticleType> AIM_LASER = PARTICLES.register("aim_laser", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> AIM_LOCK = PARTICLES.register("aim_lock", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> DANGER_RING = PARTICLES.register("danger_ring", () -> new SimpleParticleType(true));
    /** Machine-gun tracers from vehicle guns. */
    public static final RegistryObject<SimpleParticleType> TRACER = PARTICLES.register("tracer", () -> new SimpleParticleType(true));
    /** Thick coloured signal smoke (the colour is sent as the particle's velocity, count 0). */
    public static final RegistryObject<SimpleParticleType> MARKER_SMOKE = PARTICLES.register("marker_smoke", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
