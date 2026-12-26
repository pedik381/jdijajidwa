#version 150

in vec2 FragCoord;
in vec2 TexCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;

uniform vec2  Size;
uniform vec4  Radius;
uniform float Smoothness;
uniform float BlurRadius;
uniform vec2  ScreenSize;
uniform vec2  QuadOrigin;

uniform vec4  Blob0;
uniform vec4  Blob1;
uniform float MergeRadius;
uniform float Distortion;
uniform float WaveSize;
uniform float EdgeLight;
uniform float Depth;
uniform vec4  TintColor;

out vec4 OutColor;

float roundedBoxSDF(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float smoothUnion(float a, float b, float k) {
    if (k <= 0.0) return min(a, b);
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

void main() {
    vec2 screenCoord = QuadOrigin + FragCoord * Size;

    vec2 half0 = Blob0.zw * 0.5;
    float d0 = roundedBoxSDF(screenCoord - (Blob0.xy + half0), half0, min(Radius.x, min(half0.x, half0.y)));
    float dist = d0;

    bool hasBlob1 = Blob1.z > 0.5 && Blob1.w > 0.5;
    if (hasBlob1) {
        vec2 half1 = Blob1.zw * 0.5;
        float d1 = roundedBoxSDF(screenCoord - (Blob1.xy + half1), half1, min(Radius.x, min(half1.x, half1.y)));
        dist = smoothUnion(d0, d1, max(MergeRadius, 0.0));
    }

    float smoothing = max(fwidth(dist), 0.75);
    float fillAlpha = 1.0 - smoothstep(-smoothing, smoothing, dist);
    if (fillAlpha < 0.01) discard;

    float edge = EdgeLight > 0.0 ? 1.0 - smoothstep(0.0, EdgeLight, abs(dist)) : 0.0;

    vec2 texCoord = TexCoord;
    if (Distortion > 0.0) {
        vec2 center = Blob0.xy + Blob0.zw * 0.5;
        if (hasBlob1) {
            center = (center + (Blob1.xy + Blob1.zw * 0.5)) * 0.5;
        }
        vec2 fromCenter = screenCoord - center;
        vec2 dir = normalize(fromCenter + vec2(0.0001));

        float waveA = sin((screenCoord.y * 0.15 + screenCoord.x * 0.05) * WaveSize);
        float waveB = cos((screenCoord.x * 0.18 - screenCoord.y * 0.04) * WaveSize);

        vec2 bend = dir * (0.4 + edge * 1.6) + vec2(waveA, waveB) * 0.3;
        texCoord += bend * Distortion / ScreenSize;
    }

    vec3 color = texture(Sampler0, clamp(texCoord, vec2(0.0), vec2(1.0))).rgb;
    color = mix(color, TintColor.rgb, TintColor.a);

    vec2 normal = normalize(vec2(dFdx(dist), dFdy(dist)) + vec2(0.0001));
    float topLight    = clamp(dot(normal, normalize(vec2(-0.65, -0.95))), 0.0, 1.0);
    float bottomShade = clamp(dot(normal, normalize(vec2( 0.65,  0.95))), 0.0, 1.0);

    float rimLight = edge * (0.35 + topLight * 0.65);
    color += vec3(1.0) * rimLight * Depth * 0.16;
    color -= vec3(0.05, 0.09, 0.12) * edge * bottomShade * Depth * 0.18;

    color = clamp(color, vec3(0.0), vec3(1.0));

    float alpha = fillAlpha * FragColor.a;
    OutColor = vec4(color, alpha);
}