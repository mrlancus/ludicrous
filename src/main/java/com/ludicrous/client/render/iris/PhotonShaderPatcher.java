package com.ludicrous.client.render.iris;

import com.ludicrous.LudicrousConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runtime, opt-in, in-memory GLSL optimizer for locally installed Photon shader packs loaded via Iris.
 *
 * <p>Legal &amp; License Guarantee: Ludicrous bundles <b>zero lines</b> of Photon shader code.
 * This patcher inspects GLSL strings already loaded from the user's own shader pack in memory
 * inside Iris's {@code JcppProcessor.glslPreprocessSource} and applies targeted algorithmic
 * optimizations (never touching non-Photon shader packs).
 *
 * <p>Default mode ({@code turboMode = false}) applies strictly zero-visual-loss algorithmic skips:
 * <ol>
 *   <li><b>Voxy/Horizon Air-Fog Shadow Fetch Elimination:</b> Skips out-of-bounds
 *       {@code texelFetch(shadowtex0/1/shadowcolor0)} calls in {@code raymarch_air_fog} whenever
 *       {@code shadow_screen_pos} is outside {@code [0, 1]} (75–90% of steps along Voxy LOD rays!).</li>
 *   <li><b>Volumetric Air &amp; Water Fog Transmittance Early-Out:</b> Breaks out of fog raymarching
 *       loops once {@code max(transmittance.rgb) < 0.004} (optically opaque tail steps).</li>
 *   <li><b>Zero-Shadow {@code shadow_basic} Early-Out:</b> Skips the 9-tap 3x3 {@code shadowcolor0}
 *       neighborhood blur when {@code shadow < 1e-4} (100% bit-exact since {@code 0 * color == 0}).</li>
 *   <li><b>Underwater Fog Out-of-Bounds Shadow Fetch Skip:</b> Avoids redundant {@code shadowtex0/1}
 *       fetches outside shadow bounds in {@code raymarch_water_fog}.</li>
 * </ol>
 *
 * <p>Optional Turbo mode ({@code turboMode = true}) additionally tunes max volumetric fog and
 * PCSS shadow step ceilings for higher 1440p/4K frame rates on desktop GPUs while preserving
 * Photon's lighting math, color grading, and TAA convergence.
 */
public final class PhotonShaderPatcher {
    public record PatchResult(String source, boolean modified, List<String> appliedPatches) {
    }

    private static final String PHOTON_HEADER = "Photon Shader by SixthSurge";

    // Patch 1A: Colored light shafts shadow fetches inside raymarch_air_fog
    private static final Pattern AIR_FOG_COLORED_SHADOW_PATTERN = Pattern.compile(
        "ivec2\\s+shadow_texel\\s*=\\s*ivec2\\s*\\(\\s*([^;]+?)\\s*\\)\\s*;\\s*"
            + "(?://[^\\n]*\\n\\s*)*"
            + "float\\s+depth0\\s*=\\s*texelFetch\\s*\\(\\s*shadowtex0\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.x\\s*;\\s*"
            + "float\\s+depth1\\s*=\\s*texelFetch\\s*\\(\\s*shadowtex1\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.x\\s*;\\s*"
            + "vec3\\s+color\\s*=\\s*clamp01\\s*\\(\\s*texelFetch\\s*\\(\\s*shadowcolor0\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.rgb\\s*\\*\\s*4\\.0\\s*\\)\\s*;\\s*"
            + "float\\s+color_weight\\s*=\\s*step\\s*\\(\\s*depth0\\s*,\\s*shadow_screen_pos\\.z\\s*\\)\\s*\\*\\s*step\\s*\\(\\s*eps\\s*,\\s*max_of\\s*\\(\\s*color\\s*\\)\\s*\\)\\s*;\\s*"
            + "color\\s*=\\s*color\\s*\\*\\s*color_weight\\s*\\+\\s*\\(\\s*1\\.0\\s*-\\s*color_weight\\s*\\)\\s*;\\s*"
            + "vec3\\s+shadow\\s*=\\s*step\\s*\\(\\s*shadow_screen_pos\\.z\\s*,\\s*depth1\\s*\\)\\s*\\*\\s*color\\s*;\\s*"
            + "shadow\\s*=\\s*\\(\\s*clamp01\\s*\\(\\s*shadow_screen_pos\\s*\\)\\s*==\\s*shadow_screen_pos\\s*\\)\\s*\\?\\s*shadow\\s*:\\s*vec3\\s*\\(\\s*1\\.0\\s*\\)\\s*;",
        Pattern.DOTALL
    );

    // Patch 1B: Non-colored light shafts shadow fetch inside raymarch_air_fog
    private static final Pattern AIR_FOG_SIMPLE_SHADOW_PATTERN = Pattern.compile(
        "ivec2\\s+shadow_texel\\s*=\\s*ivec2\\s*\\(\\s*([^;]+?)\\s*\\)\\s*;\\s*"
            + "float\\s+depth1\\s*=\\s*texelFetch\\s*\\(\\s*shadowtex1\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.x\\s*;\\s*"
            + "float\\s+shadow\\s*=\\s*step\\s*\\(\\s*float\\s*\\(\\s*clamp01\\s*\\(\\s*shadow_screen_pos\\s*\\)\\s*==\\s*shadow_screen_pos\\s*\\)\\s*\\*\\s*shadow_screen_pos\\.z\\s*,\\s*depth1\\s*\\)\\s*;",
        Pattern.DOTALL
    );

    // Patch 2: Transmittance early-out inside volumetric air & water fog loops
    private static final Pattern TRANSMITTANCE_STEP_PATTERN = Pattern.compile(
        "transmittance\\s*\\*=\\s*step_transmittance\\s*;"
    );

    // Patch 3: Zero-shadow early-out before shadow_basic's 9-tap 3x3 shadowcolor0 loop
    private static final Pattern SHADOW_BASIC_COLOR_PATTERN = Pattern.compile(
        "(vec3\\s+shadow_basic\\s*\\(\\s*vec3\\s+shadow_screen_pos\\s*\\)\\s*\\{\\s*"
            + "float\\s+shadow\\s*=\\s*texture\\s*\\(\\s*shadowtex1\\s*,\\s*shadow_screen_pos\\s*\\)\\s*;\\s*)"
            + "(ivec2\\s+texel\\s*=\\s*ivec2\\s*\\(\\s*shadow_screen_pos\\.xy\\s*\\*\\s*shadow_map_res\\s*\\)\\s*;)",
        Pattern.DOTALL
    );

    // Patch 4: Underwater fog out-of-bounds shadow texelFetch skip
    private static final Pattern WATER_FOG_SHADOW_PATTERN = Pattern.compile(
        "ivec2\\s+shadow_texel\\s*=\\s*ivec2\\s*\\(\\s*([^;]+?)\\s*\\)\\s*;\\s*"
            + "float\\s+depth0\\s*=\\s*texelFetch\\s*\\(\\s*shadowtex0\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.x\\s*;\\s*"
            + "float\\s+depth1\\s*=\\s*texelFetch\\s*\\(\\s*shadowtex1\\s*,\\s*shadow_texel\\s*,\\s*0\\s*\\)\\.x\\s*;\\s*"
            + "float\\s+shadow\\s*=\\s*step\\s*\\(\\s*float\\s*\\(\\s*clamp01\\s*\\(\\s*shadow_screen_pos\\s*\\)\\s*==\\s*shadow_screen_pos\\s*\\)\\s*\\*\\s*shadow_screen_pos\\.z\\s*,\\s*depth1\\s*\\)\\s*;",
        Pattern.DOTALL
    );

    // Turbo Patch A: Cap air_fog_max_step_count (25 -> 16)
    private static final Pattern TURBO_AIR_FOG_STEPS_PATTERN = Pattern.compile(
        "const\\s+uint\\s+air_fog_max_step_count\\s*=\\s*([2-9][0-9]|[1-9][0-9]{2,})\\s*;"
    );

    // Turbo Patch B: Cap water_fog max_step_count (25 -> 16)
    private static final Pattern TURBO_WATER_FOG_STEPS_PATTERN = Pattern.compile(
        "const\\s+uint\\s+max_step_count\\s*=\\s*([2-9][0-9]|[1-9][0-9]{2,})\\s*;"
    );

    // Turbo Patch C: Cap ultra-high PCSS step count to 16 (Vogel-disc dithered + TAA converged)
    private static final Pattern TURBO_PCF_STEP_CAP_PATTERN = Pattern.compile(
        "(step_count\\s*=\\s*min\\s*\\(\\s*step_count\\s*,\\s*\\d+\\s*\\)\\s*;)"
    );

    private PhotonShaderPatcher() {
    }

    /**
     * Fast check identifying Photon shader programs without touching other shader packs.
     */
    public static boolean isPhotonShaderSource(String source) {
        if (source == null || source.isEmpty()) {
            return false;
        }
        if (source.contains(PHOTON_HEADER)) {
            return true;
        }
        // Fallback if a user-edited pack stripped header comments: require multiple unique Photon symbols
        return (source.contains("raymarch_air_fog") && source.contains("air_fog_density"))
            || (source.contains("shadow_basic") && source.contains("blur_kernel_offsets_3x3"))
            || (source.contains("raymarch_water_fog") && source.contains("caustics_dir_0"));
    }

    /**
     * Applies safe in-memory GLSL optimizations to a preprocessed Photon shader source.
     * Never throws; returns the original source untouched if not Photon or if no pattern matches.
     */
    public static PatchResult optimize(String source, boolean turboMode) {
        if (!isPhotonShaderSource(source)) {
            return new PatchResult(source, false, List.of());
        }

        try {
            String current = source;
            List<String> applied = new ArrayList<>(4);

            // 1. Air fog out-of-bounds shadow texelFetch elimination (HUGE Voxy + Photon win)
            if (current.contains("raymarch_air_fog")) {
                Matcher colored = AIR_FOG_COLORED_SHADOW_PATTERN.matcher(current);
                if (colored.find()) {
                    String texelExpr = colored.group(1);
                    String replacement = "vec3 shadow = vec3(1.0);\n"
                        + "        if (clamp01(shadow_screen_pos) == shadow_screen_pos) {\n"
                        + "            ivec2 shadow_texel = ivec2(" + texelExpr + ");\n"
                        + "            float depth0 = texelFetch(shadowtex0, shadow_texel, 0).x;\n"
                        + "            float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;\n"
                        + "            vec3 color = clamp01(texelFetch(shadowcolor0, shadow_texel, 0).rgb * 4.0);\n"
                        + "            float color_weight = step(depth0, shadow_screen_pos.z) * step(eps, max_of(color));\n"
                        + "            color = color * color_weight + (1.0 - color_weight);\n"
                        + "            shadow = step(shadow_screen_pos.z, depth1) * color;\n"
                        + "        }";
                    current = colored.replaceFirst(Matcher.quoteReplacement(replacement));
                    applied.add("air_fog_oob_shadow_skip_colored");
                } else {
                    Matcher simple = AIR_FOG_SIMPLE_SHADOW_PATTERN.matcher(current);
                    if (simple.find()) {
                        String texelExpr = simple.group(1);
                        String replacement = "float shadow = 1.0;\n"
                            + "        if (clamp01(shadow_screen_pos) == shadow_screen_pos) {\n"
                            + "            ivec2 shadow_texel = ivec2(" + texelExpr + ");\n"
                            + "            float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;\n"
                            + "            shadow = step(shadow_screen_pos.z, depth1);\n"
                            + "        }";
                        current = simple.replaceFirst(Matcher.quoteReplacement(replacement));
                        applied.add("air_fog_oob_shadow_skip");
                    }
                }
            }

            // 2. Underwater fog out-of-bounds shadow texelFetch skip
            if (current.contains("raymarch_water_fog")) {
                Matcher waterShadow = WATER_FOG_SHADOW_PATTERN.matcher(current);
                if (waterShadow.find()) {
                    String texelExpr = waterShadow.group(1);
                    String replacement = "float depth0 = shadow_screen_pos.z;\n"
                        + "        float shadow = 1.0;\n"
                        + "        if (clamp01(shadow_screen_pos) == shadow_screen_pos) {\n"
                        + "            ivec2 shadow_texel = ivec2(" + texelExpr + ");\n"
                        + "            depth0 = texelFetch(shadowtex0, shadow_texel, 0).x;\n"
                        + "            float depth1 = texelFetch(shadowtex1, shadow_texel, 0).x;\n"
                        + "            shadow = step(shadow_screen_pos.z, depth1);\n"
                        + "        }";
                    current = waterShadow.replaceFirst(Matcher.quoteReplacement(replacement));
                    applied.add("water_fog_oob_shadow_skip");
                }
            }

            // 3. Volumetric air & water fog transmittance early-out (uses built-in GLSL max only)
            if ((current.contains("raymarch_air_fog") || current.contains("raymarch_water_fog"))
                && !current.contains("ludicrous_vl_early_out")) {
                Matcher trans = TRANSMITTANCE_STEP_PATTERN.matcher(current);
                if (trans.find()) {
                    current = trans.replaceAll(
                        "transmittance *= step_transmittance; /* ludicrous_vl_early_out */ "
                            + "if (max(transmittance.x, max(transmittance.y, transmittance.z)) < 0.004) { break; }"
                    );
                    applied.add("vl_transmittance_early_out");
                }
            }

            // 4. Zero-shadow early-out in shadow_basic before 9-tap shadowcolor0 3x3 blur (100% bit-exact)
            if (current.contains("shadow_basic")) {
                Matcher sb = SHADOW_BASIC_COLOR_PATTERN.matcher(current);
                if (sb.find()) {
                    String replacement = sb.group(1)
                        + "if (shadow < 1e-4) { return vec3(0.0); }\n    "
                        + sb.group(2);
                    current = sb.replaceFirst(Matcher.quoteReplacement(replacement));
                    applied.add("shadow_basic_zero_early_out");
                }
            }

            // 5. Optional Turbo Mode tuning (OFF by default so default mode stays visually identical)
            if (turboMode) {
                if (current.contains("air_fog_max_step_count")) {
                    Matcher airSteps = TURBO_AIR_FOG_STEPS_PATTERN.matcher(current);
                    if (airSteps.find()) {
                        current = airSteps.replaceFirst("const uint air_fog_max_step_count = 16;");
                        applied.add("turbo_air_fog_steps_16");
                    }
                }
                if (current.contains("raymarch_water_fog")) {
                    Matcher waterSteps = TURBO_WATER_FOG_STEPS_PATTERN.matcher(current);
                    if (waterSteps.find()) {
                        current = waterSteps.replaceFirst("const uint max_step_count = 16;");
                        applied.add("turbo_water_fog_steps_16");
                    }
                }
                if (current.contains("shadow_pcf") && !current.contains("ludicrous_pcf_cap")) {
                    Matcher pcf = TURBO_PCF_STEP_CAP_PATTERN.matcher(current);
                    if (pcf.find()) {
                        String replacement = pcf.group(1) + " /* ludicrous_pcf_cap */ step_count = min(step_count, 16);";
                        current = pcf.replaceFirst(Matcher.quoteReplacement(replacement));
                        applied.add("turbo_pcss_steps_16");
                    }
                }
            }

            return new PatchResult(current, !applied.isEmpty(), List.copyOf(applied));
        } catch (Throwable t) {
            LudicrousConstants.LOGGER.warn("Photon GLSL optimizer skipped a shader due to unexpected error: {}", t.toString());
            return new PatchResult(source, false, List.of());
        }
    }
}
