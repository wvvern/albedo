#ifndef ALBEDO_SKY_MASK_GLSL
#define ALBEDO_SKY_MASK_GLSL

#include <albedo:sky_scale.glsl>

uniform sampler2D AlbedoDepth;

#if __VERSION__ >= 130
#define ALBEDO_DEPTH_AT(p) texelFetch(AlbedoDepth, p, 0).r
#else
#define ALBEDO_DEPTH_AT(p) texelFetch2D(AlbedoDepth, p, 0).r
#endif

// Whether the sky shows in one of the main pixels in this texel. The enlarged draw leaves out the texels where it does not.
bool albedoShowsSky(ivec2 texel, float farDepth) {
    vec2 pixels = SkyScale.zw / SkyScale.xy;
    // The pixels with their center in the texel. The margin is above the rounding error, so that no pixel is between two texels.
    ivec2 first = ivec2(max(ceil(vec2(texel) * pixels - 0.51), 0.0));
    ivec2 end = ivec2(min(ceil(vec2(texel + 1) * pixels - 0.49), SkyScale.zw));
    for (int y = first.y; y < end.y; y++) {
        for (int x = first.x; x < end.x; x++) {
            if (ALBEDO_DEPTH_AT(ivec2(x, y)) == farDepth) return true;
        }
    }
    return false;
}

#endif
