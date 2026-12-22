#version 330
#extension GL_ARB_separate_shader_objects : require

#include <albedo:sky_scale.glsl>

uniform sampler2D AlbedoScaled;

layout(location = 0) out vec4 fragColor;

void main() {
    // The alpha is the part of the filter that the sky drew, and the texels that the mask skipped are 0.
    vec4 sky = texture(AlbedoScaled, gl_FragCoord.xy / SkyScale.zw);
    fragColor = vec4(sky.rgb / sky.a, 1.0);
}
