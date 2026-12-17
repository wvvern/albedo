#include <albedo:classic_vertex.glsl>
#include <albedo:classic_transforms.glsl>

ALBEDO_OUT vec3 skyPosition;

#ifdef ALBEDO_FIXED_FUNCTION
void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    gl_Position.z = gl_Position.w;
    skyPosition = gl_Vertex.xyz;
}
#else
#ifdef ALBEDO_TRANSFORM_BLOCKS
layout(std140) uniform Projection {
    mat4 ProjMat;
};
#else
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
#endif

in vec3 Position;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef ALBEDO_REVERSED_DEPTH
#ifdef ALBEDO_DEPTH_ZERO_TO_ONE
    gl_Position.z = 0.0;
#else
    gl_Position.z = -gl_Position.w;
#endif
#else
    gl_Position.z = gl_Position.w;
#endif
    skyPosition = Position;
}
#endif
