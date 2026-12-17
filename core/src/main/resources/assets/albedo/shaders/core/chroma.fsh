#version 330
#extension GL_ARB_separate_shader_objects : require

#include <albedo:chroma.glsl>

uniform sampler2D AlbedoPristine;
uniform sampler2D AlbedoTexels;

layout(std140) uniform AlbedoChroma {
    vec4 ChromaTurns[ALBEDO_CHROMA_VEC4S];
};

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec4 texel = texelFetch(AlbedoTexels, at, 0);
    int speed = albedoChromaSpeed(texel);
    if (speed == 0) discard;
    fragColor = albedoChroma(texelFetch(AlbedoPristine, at, 0), texel, albedoChromaTurn(ChromaTurns[speed / 4], speed), gl_FragCoord.xy);
}
