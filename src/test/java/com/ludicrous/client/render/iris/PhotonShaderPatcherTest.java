package com.ludicrous.client.render.iris;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhotonShaderPatcherTest {
    @Test
    void ignoresNonPhotonShaderPacksCompletely() {
        String complementary = """
            #version 450 compatibility
            /* Complementary Reimagined */
            void main() {
                vec3 transmittance = vec3(1.0);
                transmittance *= step_transmittance;
            }
            """;
        PhotonShaderPatcher.PatchResult result = PhotonShaderPatcher.optimize(complementary, true);
        assertFalse(result.modified());
        assertEquals(complementary, result.source());
        assertTrue(result.appliedPatches().isEmpty());
    }

    @Test
    void optimizesPhotonAirFogSimpleShadowFetchesAndTransmittanceEarlyOut() {
        String photonVl = """
            #version 450 compatibility
            /* Photon Shader by SixthSurge */
            const uint air_fog_max_step_count = 25;
            mat2x3 raymarch_air_fog(vec3 world_start_pos, vec3 world_end_pos, bool sky, float skylight, float dither) {
                for (int i = 0; i < step_count; ++i) {
                    vec3 shadow_screen_pos = distort_shadow_space(shadow_pos) * 0.5 + 0.5;
                    ivec2 shadow_texel = ivec2(
                        shadow_screen_pos.xy * shadowMapResolution * 1.0
                    );
                    float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;
                    float shadow = step(
                        float(clamp01(shadow_screen_pos) == shadow_screen_pos)
                            * shadow_screen_pos.z,
                        depth1
                    );
                    transmittance *= step_transmittance;
                }
            }
            """;

        // Default mode: bit-exact shadow OOB skip + opaque transmittance early-out, keeps step count = 25
        PhotonShaderPatcher.PatchResult safe = PhotonShaderPatcher.optimize(photonVl, false);
        assertTrue(safe.modified());
        assertTrue(safe.appliedPatches().contains("air_fog_oob_shadow_skip"));
        assertTrue(safe.appliedPatches().contains("vl_transmittance_early_out"));
        assertTrue(safe.source().contains("if (clamp01(shadow_screen_pos) == shadow_screen_pos) {"));
        assertTrue(safe.source().contains("if (max(transmittance.x, max(transmittance.y, transmittance.z)) < 0.004) { break; }"));
        assertTrue(safe.source().contains("const uint air_fog_max_step_count = 25;"));

        // Idempotent on second pass
        PhotonShaderPatcher.PatchResult secondPass = PhotonShaderPatcher.optimize(safe.source(), false);
        assertFalse(secondPass.modified());

        // Turbo mode: additionally caps air_fog_max_step_count to 16
        PhotonShaderPatcher.PatchResult turbo = PhotonShaderPatcher.optimize(photonVl, true);
        assertTrue(turbo.modified());
        assertTrue(turbo.appliedPatches().contains("turbo_air_fog_steps_16"));
        assertTrue(turbo.source().contains("const uint air_fog_max_step_count = 16;"));
    }

    @Test
    void optimizesPhotonColoredLightShaftsAndWaterFog() {
        String photonColoredVl = """
            #version 450 compatibility
            /* Photon Shader by SixthSurge */
            mat2x3 raymarch_air_fog() {
                ivec2 shadow_texel = ivec2(shadow_screen_pos.xy * shadowMapResolution * 1.0);
                // Colored light shafts need the shadow color buffer
                float depth0 = texelFetch(shadowtex0, shadow_texel, 0).x;
                float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;
                vec3 color = clamp01(texelFetch(shadowcolor0, shadow_texel, 0).rgb * 4.0);
                float color_weight = step(depth0, shadow_screen_pos.z) * step(eps, max_of(color));
                color = color * color_weight + (1.0 - color_weight);
                vec3 shadow = step(shadow_screen_pos.z, depth1) * color;
                shadow = (clamp01(shadow_screen_pos) == shadow_screen_pos) ? shadow : vec3(1.0);
                transmittance *= step_transmittance;
            }
            mat2x3 raymarch_water_fog() {
                const uint max_step_count = 25;
                ivec2 shadow_texel = ivec2(shadow_screen_pos.xy * shadowMapResolution * 1.0);
                float depth0 = texelFetch(shadowtex0, shadow_texel, 0).x;
                float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;
                float shadow = step(float(clamp01(shadow_screen_pos) == shadow_screen_pos) * shadow_screen_pos.z, depth1);
                transmittance *= step_transmittance;
            }
            """;

        PhotonShaderPatcher.PatchResult result = PhotonShaderPatcher.optimize(photonColoredVl, true);
        assertTrue(result.modified());
        assertTrue(result.appliedPatches().contains("air_fog_oob_shadow_skip_colored"));
        assertTrue(result.appliedPatches().contains("water_fog_oob_shadow_skip"));
        assertTrue(result.appliedPatches().contains("vl_transmittance_early_out"));
        assertTrue(result.appliedPatches().contains("turbo_water_fog_steps_16"));
        assertTrue(result.source().contains("const uint max_step_count = 16;"));
    }

    @Test
    void optimizesPhotonShadowBasicZeroEarlyOutAndOptionalPcssCap() {
        String photonPcss = """
            #version 450 compatibility
            /* Photon Shader by SixthSurge */
            vec3 shadow_basic(vec3 shadow_screen_pos) {
                float shadow = texture(shadowtex1, shadow_screen_pos);
                ivec2 texel = ivec2(shadow_screen_pos.xy * shadow_map_res);
                return shadow * color;
            }
            vec3 shadow_pcf(vec3 shadow_screen_pos) {
                int step_count = int(4 + 8 * filter_scale);
                step_count = min(step_count, 32);
                return vec3(1.0);
            }
            """;

        PhotonShaderPatcher.PatchResult safe = PhotonShaderPatcher.optimize(photonPcss, false);
        assertTrue(safe.modified());
        assertTrue(safe.appliedPatches().contains("shadow_basic_zero_early_out"));
        assertFalse(safe.appliedPatches().contains("turbo_pcss_steps_16"));
        assertTrue(safe.source().contains("if (shadow < 1e-4) { return vec3(0.0); }"));

        PhotonShaderPatcher.PatchResult turbo = PhotonShaderPatcher.optimize(photonPcss, true);
        assertTrue(turbo.appliedPatches().contains("turbo_pcss_steps_16"));
        assertTrue(turbo.source().contains("step_count = min(step_count, 16);"));
    }
}
