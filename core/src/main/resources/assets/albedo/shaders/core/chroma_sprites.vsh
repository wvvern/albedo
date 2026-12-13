#version 330
#extension GL_ARB_separate_shader_objects : require

// The place of a moving sprite in the mip level of the atlas, already from -1 to 1.
layout(location = 0) in vec3 Position;

void main() {
    gl_Position = vec4(Position, 1.0);
}
