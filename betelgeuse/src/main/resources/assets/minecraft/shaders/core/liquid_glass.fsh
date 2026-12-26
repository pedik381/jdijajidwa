#version 150

in vec2 FragCoord;
in vec2 TexCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
uniform vec2  Size;
uniform vec4  Radius;
uniform float Smoothness;
uniform vec2  ScreenSize;

uniform float RefractStrength;
uniform float RefractFalloff;
uniform float RefractExponent;
uniform float ChromaticSplit;
uniform float HighlightStrength;

out vec4 OutColor;

float sdRoundRect(vec2 p, vec2 halfSize, float r) {
    vec2 q = abs(p) - halfSize + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec2 uv       = FragCoord - 0.5;
    vec2 halfSize = Size * 0.5;
    float r       = Radius.x;

    float dist = -sdRoundRect(uv * Size, halfSize, r);
    float edge = smoothstep(0.0, Smoothness, dist);
    if (edge <= 0.0) discard;

    vec2 normal = normalize(vec2(
        sdRoundRect(uv * Size + vec2(1.0, 0.0), halfSize, r)
            - sdRoundRect(uv * Size - vec2(1.0, 0.0), halfSize, r),
        sdRoundRect(uv * Size + vec2(0.0, 1.0), halfSize, r)
            - sdRoundRect(uv * Size - vec2(0.0, 1.0), halfSize, r)
    ));

    float t        = clamp(dist / RefractFalloff, 0.0, 1.0);
    float strength = pow(1.0 - t, RefractExponent) * RefractStrength;

    vec2 refractOffset = normal * strength / ScreenSize;
    vec2 chroma        = normal * ChromaticSplit * 0.002;

    vec3 color;
    color.r = texture(Sampler0, TexCoord + refractOffset + chroma).r;
    color.g = texture(Sampler0, TexCoord + refractOffset).g;
    color.b = texture(Sampler0, TexCoord + refractOffset - chroma).b;

    float rim = smoothstep(0.0, 1.0, 1.0 - t) * HighlightStrength;
    color += rim;

    vec4 tint = FragColor;
    color = mix(color, tint.rgb, tint.a);

    OutColor = vec4(color, edge * tint.a);
}