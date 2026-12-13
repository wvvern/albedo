// The place of a moving sprite in the mip level of the atlas, already from -1 to 1, for PrecompiledChromaPass.

in vec3 Position;

void main() {
    gl_Position = vec4(Position, 1.0);
}
