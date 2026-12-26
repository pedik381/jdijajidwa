#version 150

uniform float time;
uniform vec2 mouse;
uniform vec2 resolution;

uniform vec3 color1;
uniform vec3 color2;
uniform vec3 color3;
uniform vec3 color4;

out vec4 outColor;

#define power 1.0
#define zoomOut 3.0
#define iter 10.0
#define glow 0.2
#define distortScale 0.8
#define distortPower 0.45
#define Speed 1.5
#define WaveSpeed 2.0

void main() {
    vec2 res = max(resolution, vec2(1.0, 1.0));
    vec2 uv = (gl_FragCoord.xy / res.xy) + mouse / 10.0;
    uv *= zoomOut;

    float halfDistort = distortScale / 0.5;
    float distortsc2 = distortScale / distortScale + halfDistort;

    for (float i = 1.0; i < iter; i++) {
        uv.x += distortPower / i * sin(i * distortScale * uv.y - time * Speed);
        uv.y += distortPower / i * sin(i * distortsc2 * uv.x + time * Speed);
    }

    vec3 col = vec3(glow) / sin(time * WaveSpeed - length(uv.yx) - uv.y);
    vec3 finalCol = col * col;

    float mixFactorX = fract(uv.x);
    float mixFactorY = fract(uv.y);

    vec3 colorX1 = mix(color1, color2, mixFactorX);
    vec3 colorX2 = mix(color3, color4, mixFactorX);
    vec3 Color = mix(colorX1, colorX2, mixFactorY);

    outColor = vec4(finalCol * Color, 1.0) * power;
}