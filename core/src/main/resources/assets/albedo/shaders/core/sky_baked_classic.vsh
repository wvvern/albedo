uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

in vec3 Position;
in vec2 UV0;

out vec2 skyUv;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    skyUv = UV0;
}
