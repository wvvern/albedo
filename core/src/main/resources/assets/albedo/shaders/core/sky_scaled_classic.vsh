#ifdef ALBEDO_FIXED_FUNCTION
void main() {
    gl_Position = vec4(gl_Vertex.xy, 1.0, 1.0);
}
#else
#ifdef ALBEDO_REVERSED_DEPTH
#ifdef ALBEDO_DEPTH_ZERO_TO_ONE
#define ALBEDO_FAR_Z 0.0
#else
#define ALBEDO_FAR_Z -1.0
#endif
#else
#define ALBEDO_FAR_Z 1.0
#endif

void main() {
    vec2 uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, ALBEDO_FAR_Z, 1.0);
}
#endif
