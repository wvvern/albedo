uniform sampler2D AlbedoSource;

out vec4 fragColor;

void main() {
    fragColor = texelFetch(AlbedoSource, ivec2(gl_FragCoord.xy), 0);
}
