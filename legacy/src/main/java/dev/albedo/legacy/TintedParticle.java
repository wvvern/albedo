package dev.albedo.legacy;

import dev.albedo.core.texture.ParticleTints;

/** A particle of the game, for the particle classes that draw their quad in their own way. */
public interface TintedParticle extends ParticleTints.Particle {
    /** Before the particle draws. */
    void albedoDraws();
}
