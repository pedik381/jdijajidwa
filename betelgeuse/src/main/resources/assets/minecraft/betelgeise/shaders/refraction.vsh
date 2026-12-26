#version 150

in vec2 Position;

uniform mat4 Mvp;
uniform vec4 Rect;

out vec2 vLocal;

const float PAD = 1.0;

void main() {
    vec2 local = Position * (Rect.zw + 2.0 * PAD) - PAD;
    vLocal = local;
    gl_Position = Mvp * vec4(Rect.xy + local, 0.0, 1.0);
}