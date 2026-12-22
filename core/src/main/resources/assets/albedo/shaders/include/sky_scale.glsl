#ifndef ALBEDO_SKY_SCALE_GLSL
#define ALBEDO_SKY_SCALE_GLSL

// The size of the small target in xy and of the main target in zw.
#ifdef ALBEDO_PLAIN_UNIFORMS
uniform vec4 SkyScale;
#else
layout(std140) uniform AlbedoScale {
    vec4 SkyScale;
};
#endif

#endif
