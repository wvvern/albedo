#include <albedo:sky_mask.glsl>
#include <albedo:classic_fragment.glsl>

#ifdef ALBEDO_REVERSED_DEPTH
#define ALBEDO_FAR_DEPTH 0.0
#else
#define ALBEDO_FAR_DEPTH 1.0
#endif

void main() {
    if (albedoShowsSky(ivec2(gl_FragCoord.xy), ALBEDO_FAR_DEPTH)) discard;
    ALBEDO_FRAG_COLOR = vec4(0.0);
    gl_FragDepth = 1.0 - ALBEDO_FAR_DEPTH;
}
