#include <albedo:chroma.glsl>
#include <albedo:classic_fragment.glsl>
#include <albedo:chroma_fetch.glsl>

uniform sampler2D AlbedoPristine;
uniform sampler2D AlbedoTexels;

#ifdef ALBEDO_PLAIN_UNIFORMS
uniform vec4 ChromaTurns[ALBEDO_CHROMA_VEC4S];
#else
layout(std140) uniform AlbedoChroma {
    vec4 ChromaTurns[ALBEDO_CHROMA_VEC4S];
};
#endif

void main() {
    vec4 texel = ALBEDO_FETCH(AlbedoTexels);
    int speed = albedoChromaSpeed(texel);
    if (speed == 0) discard;
    ALBEDO_FRAG_COLOR = albedoChroma(ALBEDO_FETCH(AlbedoPristine), texel, albedoChromaTurn(ChromaTurns[speed / 4], speed), gl_FragCoord.xy);
}
