#include <albedo:sky_scale.glsl>
#include <albedo:classic_fragment.glsl>

uniform sampler2D AlbedoScaled;

#if __VERSION__ >= 130
#define ALBEDO_SCALED_READ(uv) texture(AlbedoScaled, uv)
#else
#define ALBEDO_SCALED_READ(uv) texture2D(AlbedoScaled, uv)
#endif

void main() {
    // The alpha is the part of the filter that the sky drew, and the texels that the mask skipped are 0.
    vec4 sky = ALBEDO_SCALED_READ(gl_FragCoord.xy / SkyScale.zw);
    ALBEDO_FRAG_COLOR = vec4(sky.rgb / sky.a, 1.0);
}
