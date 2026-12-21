#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D AlbedoSource;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy) * 2;
    vec4 s = texelFetch(AlbedoSource, p, 0)
            + texelFetch(AlbedoSource, p + ivec2(1, 0), 0)
            + texelFetch(AlbedoSource, p + ivec2(0, 1), 0)
            + texelFetch(AlbedoSource, p + ivec2(1, 1), 0);
    fragColor = s * 0.25;
}
