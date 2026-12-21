#include <albedo:classic_fragment.glsl>

uniform sampler2D AlbedoSource;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy) * 2;
    vec4 s = texelFetch(AlbedoSource, p, 0)
            + texelFetch(AlbedoSource, p + ivec2(1, 0), 0)
            + texelFetch(AlbedoSource, p + ivec2(0, 1), 0)
            + texelFetch(AlbedoSource, p + ivec2(1, 1), 0);
    ALBEDO_FRAG_COLOR = s * 0.25;
}
