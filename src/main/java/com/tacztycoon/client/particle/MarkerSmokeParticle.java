package com.tacztycoon.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * A puff of thick coloured signal smoke from a fire support marker or a supply crate. It rises, swells and drifts with the
 * wind, so a marker stands as a tall coloured column you can see from far away. The colour arrives as the "velocity"
 * (r, g, b in 0..1) of a particle sent with count 0.
 */
public class MarkerSmokeParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float startSize;
    private final float endSize;

    protected MarkerSmokeParticle(ClientLevel level, double x, double y, double z, float r, float g, float b, SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.sprites = sprites;
        float shade = 0.82F + random.nextFloat() * 0.18F;
        this.rCol = r * shade;
        this.gCol = g * shade;
        this.bCol = b * shade;
        this.alpha = 0.92F;
        this.lifetime = 150 + random.nextInt(60);
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.friction = 0.985F;
        // rise, with a slight wind toward +x/+z that grows with height
        this.xd = (random.nextDouble() - 0.5D) * 0.03D;
        this.yd = 0.1D + random.nextDouble() * 0.05D;
        this.zd = (random.nextDouble() - 0.5D) * 0.03D;
        this.startSize = 0.45F + random.nextFloat() * 0.25F;
        this.endSize = 2.6F + random.nextFloat() * 1.2F;
        this.quadSize = startSize;
        this.roll = random.nextFloat() * Mth.TWO_PI;
        this.oRoll = roll;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) {
            return;
        }
        float t = (float) age / lifetime;
        quadSize = Mth.lerp((float) Math.sqrt(t), startSize, endSize);
        xd += 0.0012D;
        zd += 0.0006D;
        oRoll = roll;
        roll += 0.004F;
        alpha = t < 0.65F ? 0.92F : 0.92F * (1.0F - (t - 0.65F) / 0.35F);
        setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double r, double g, double b) {
            return new MarkerSmokeParticle(level, x, y, z, (float) r, (float) g, (float) b, sprites);
        }
    }
}
