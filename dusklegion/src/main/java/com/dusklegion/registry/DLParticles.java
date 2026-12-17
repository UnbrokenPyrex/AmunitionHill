package com.dusklegion.registry;

import com.dusklegion.DuskLegion;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class DLParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DuskLegion.MODID);

    /** A glowing ember point: a shadow's eyes, and the sparks round an echo. */
    public static final RegistryObject<SimpleParticleType> EMBER = PARTICLES.register("ember", () -> new SimpleParticleType(true));
    /** Dark ash smoke that curls off a shadow. */
    public static final RegistryObject<SimpleParticleType> ASH = PARTICLES.register("ash", () -> new SimpleParticleType(false));

    private DLParticles() {
    }
}
