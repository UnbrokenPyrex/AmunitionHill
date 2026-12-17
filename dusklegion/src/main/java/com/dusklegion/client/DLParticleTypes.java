package com.dusklegion.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** The ember (bright, full-bright, drifting up and dying out) and the ash (dark, slow, curling) particles. */
public final class DLParticleTypes {
    private DLParticleTypes() {
    }

    public static class Ember extends TextureSheetParticle {
        private final boolean fixed;

        Ember(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, 0.0D, 0.0D, 0.0D);
            // vx == -1: an eye, held in place for a moment
            fixed = vx == -1.0D;
            pickSprite(sprites);
            if (fixed) {
                xd = yd = zd = 0.0D;
                lifetime = 2;
                quadSize = 0.055F;
                rCol = 1.0F;
                gCol = 0.42F + random.nextFloat() * 0.1F;
                bCol = 0.1F;
            } else {
                xd = vx + (random.nextDouble() - 0.5D) * 0.02D;
                yd = vy + 0.01D + random.nextDouble() * 0.02D;
                zd = vz + (random.nextDouble() - 0.5D) * 0.02D;
                lifetime = 18 + random.nextInt(22);
                quadSize = 0.035F + random.nextFloat() * 0.05F;
                rCol = 1.0F;
                gCol = 0.35F + random.nextFloat() * 0.35F;
                bCol = 0.08F + random.nextFloat() * 0.1F;
            }
            hasPhysics = false;
            gravity = 0.0F;
        }

        @Override
        public void tick() {
            super.tick();
            if (!fixed) {
                xd *= 0.96D;
                zd *= 0.96D;
                yd = yd * 0.96D + 0.002D;
                alpha = 1.0F - (float) age / lifetime * 0.8F;
                quadSize *= 0.985F;
            }
        }

        @Override
        protected int getLightColor(float pt) {
            return 0xF000F0;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
            @Override
            public Particle createParticle(SimpleParticleType t, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Ember(level, x, y, z, vx, vy, vz, sprites);
            }
        }
    }

    public static class Ash extends TextureSheetParticle {
        private final SpriteSet sprites;

        Ash(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, 0.0D, 0.0D, 0.0D);
            this.sprites = sprites;
            xd = vx + (random.nextDouble() - 0.5D) * 0.015D;
            yd = vy + 0.008D;
            zd = vz + (random.nextDouble() - 0.5D) * 0.015D;
            lifetime = 30 + random.nextInt(30);
            quadSize = 0.12F + random.nextFloat() * 0.14F;
            float shade = 0.05F + random.nextFloat() * 0.08F;
            rCol = shade;
            gCol = shade * 0.92F;
            bCol = shade * 1.15F;
            alpha = 0.75F;
            hasPhysics = false;
            gravity = 0.0F;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            setSpriteFromAge(sprites);
            alpha = 0.75F * (1.0F - (float) age / lifetime);
            quadSize *= 1.01F;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
            @Override
            public Particle createParticle(SimpleParticleType t, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Ash(level, x, y, z, vx, vy, vz, sprites);
            }
        }
    }
}
