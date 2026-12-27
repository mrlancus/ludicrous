package com.ludicrous.client.tick;

import net.minecraft.world.attribute.EnvironmentAttributeLayer;

/**
 * Duck-interface implemented by {@code AmbientParticlesFastViewMixin} on
 * {@code EnvironmentAttributeSystem}, letting {@code ClientAnimateTickFastPathMixin} prove at O(1)
 * that {@code EnvironmentAttributes.AMBIENT_PARTICLES} has ONLY vanilla's default biome layer
 * (no custom dimension/timeline/weather/mod layers).
 */
public interface AmbientParticlesFastView {
    ThreadLocal<EnvironmentAttributeLayer<?>> LAST_DEFAULT_BIOME_AMBIENT_LAYER = new ThreadLocal<>();

    boolean ludicrous$isDefaultBiomeOnlyAmbientParticles();
}
