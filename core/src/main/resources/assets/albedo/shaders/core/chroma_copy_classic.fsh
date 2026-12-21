#include <albedo:classic_fragment.glsl>
#include <albedo:chroma_fetch.glsl>

uniform sampler2D AlbedoSource;

void main() {
    ALBEDO_FRAG_COLOR = ALBEDO_FETCH(AlbedoSource);
}
