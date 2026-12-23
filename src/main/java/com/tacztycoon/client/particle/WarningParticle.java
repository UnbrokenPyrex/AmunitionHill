package com.tacztycoon.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A glowing sprite that hangs still for a few ticks: the aim alert over the armed undead and the danger rings. */
public class WarningParticle extends TextureSheetParticle {
    private final float baseAlpha;
    /** Flashes (the aim has locked). */
    private boolean flash;

    protected WarningParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, float r, float g, float b,
                              float size, int life, float alpha) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.quadSize = size;
        this.lifetime = life;
        this.rCol = r;
        this.gCol = g;
        this.bCol = b;
        this.baseAlpha = alpha;
        this.alpha = alpha;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        // fade out over the last two ticks
        int left = lifetime - age;
        alpha = left <= 2 ? baseAlpha * Math.max(0, left) / 3.0F : baseAlpha;
        if (flash && (level.getGameTime() / 2) % 2 == 0) {
            alpha *= 0.45F;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0; // full brightness: visible in the dark
    }

    /** The small red alert icon over a mob that is taking aim (sent again every other tick, so it stays with it). */
    public record Alert(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new WarningParticle(level, x, y, z, sprites, 1.0F, 1.0F, 1.0F, 0.2F, 4, 0.95F);
        }
    }

    /** The same icon once the aim has locked: bigger, bright and flashing. The shot comes 0.4 s later. */
    public record Lock(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            WarningParticle p = new WarningParticle(level, x, y, z, sprites, 1.0F, 1.0F, 1.0F, 0.26F, 4, 1.0F);
            p.flash = true;
            return p;
        }
    }

    /** Danger rings on the ground (shock arcs, enemy grenades): orange. */
    public record Ring(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new WarningParticle(level, x, y, z, sprites, 1.0F, 0.55F, 0.1F, 0.12F, 6, 0.95F);
        }
    }

    /** Vehicle machine-gun tracers: short-lived bright yellow dots along the shot. */
    public record Tracer(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new WarningParticle(level, x, y, z, sprites, 1.0F, 0.85F, 0.35F, 0.07F, 2, 0.95F);
        }
    }
}
