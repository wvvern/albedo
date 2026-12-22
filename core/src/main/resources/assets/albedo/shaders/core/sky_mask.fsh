#version 330
#extension GL_ARB_separate_shader_objects : require

#include <albedo:sky_mask.glsl>

layout(location = 0) out vec4 fragColor;

void main() {
    if (albedoShowsSky(ivec2(gl_FragCoord.xy), 0.0)) discard;
    fragColor = vec4(0.0);
    gl_FragDepth = 1.0;
}
