#version 150

uniform sampler2D Scene;
uniform vec2 Size;
uniform vec4 Radius;
uniform vec2 ScreenSize;
uniform float PxScale;
uniform vec4 Region;
uniform float Refraction;
uniform float EdgeWidth;
uniform float Dispersion;
uniform float Blur;
uniform vec4 Tint;
uniform float Highlight;
uniform float Alpha;
uniform float EdgeOnly;

in vec2 vLocal;

out vec4 fragColor;

const float IOR = 1.52;
const float BASE_THICKNESS = 0.35;
const float MAX_SLOPE = 4.0;
const float REFRACTION_GAIN = 1.6;
const float SATURATION = 1.12;
const int BLUR_TAPS = 12;
const vec2 GOLDEN_ROT = vec2(-0.737368878, 0.675490294);
const vec2 LIGHT_DIR = vec2(-0.6, -0.8);

float cornerRadius(vec2 p, vec4 R) {
    vec2 s = step(vec2(0.0), p);
    return mix(mix(R.x, R.y, s.x), mix(R.w, R.z, s.x), s.y);
}

float roundedBox(vec2 p, vec4 R) {
    float r = cornerRadius(p, R);
    vec2 q = abs(p) - Size * 0.5 + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

vec2 roundedNormal(vec2 p, vec4 R) {
    float r = cornerRadius(p, R);
    vec2 q = abs(p) - Size * 0.5 + r;
    vec2 qp = max(q, vec2(0.0));
    vec2 g;
    if (dot(qp, qp) > 1e-8) {
        g = normalize(qp);
    } else {
        g = q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0);
    }
    vec2 sg = mix(vec2(-1.0), vec2(1.0), step(vec2(0.0), p));
    return g * sg;
}

vec2 mirrorUV(vec2 uv) {
    return 1.0 - abs(1.0 - mod(uv, 2.0));
}

vec3 tap(vec2 px) {
    vec2 uv = mirrorUV(px / ScreenSize);
    return texture(Scene, clamp(uv, Region.xy, Region.zw)).rgb;
}

vec3 blurred(vec2 px, float radiusPx, vec2 rot) {
    if (radiusPx < 0.5) {
        return tap(px);
    }

    vec3 sum = tap(px) * 1.5;
    float total = 1.5;
    vec2 dir = rot;

    for (int i = 0; i < BLUR_TAPS; i++) {
        float rr = sqrt((float(i) + 0.5) / float(BLUR_TAPS));
        float w = 1.0 - 0.5 * rr;
        sum += tap(px + dir * (rr * radiusPx)) * w;
        total += w;
        dir = vec2(dir.x * GOLDEN_ROT.x - dir.y * GOLDEN_ROT.y, dir.x * GOLDEN_ROT.y + dir.y * GOLDEN_ROT.x);
    }

    return sum / total;
}

void main() {
    vec2 p = vLocal - Size * 0.5;

    float aa = 1.0 / max(PxScale, 0.001);
    float d = roundedBox(p, Radius);
    float mask = clamp(0.5 - d / aa, 0.0, 1.0);

    if (mask <= 0.0) {
        discard;
    }

    float maxR = max(min(Size.x, Size.y) * 0.5, 0.001);
    float edge = clamp(EdgeWidth, 0.001, maxR);

    vec4 nr = min(max(Radius, vec4(edge)), vec4(maxR));
    float dN = roundedBox(p, nr);
    vec2 n = roundedNormal(p, nr);
    float t = clamp(-dN / edge, 0.0, 1.0);

    if (EdgeOnly > 0.5) {
        mask *= 1.0 - smoothstep(0.0, 1.0, t);
    }

    float u = 1.0 - t;
    float h = sqrt(max(1.0 - u * u, 0.0));
    float slope = min(u / max(h, 0.001), MAX_SLOPE);
    vec3 N = normalize(vec3(n * slope, 1.0));

    vec3 ray = refract(vec3(0.0, 0.0, -1.0), N, 1.0 / IOR);
    vec2 shift = ray.xy / max(-ray.z, 0.2) * (h + BASE_THICKNESS);

    float refr = sign(Refraction) * min(abs(Refraction), min(Size.x, Size.y));
    vec2 off = shift * refr * REFRACTION_GAIN;
    vec2 offPx = vec2(off.x, -off.y) * PxScale;

    vec2 fp = gl_FragCoord.xy;

    float noise = fract(52.9829189 * fract(dot(fp, vec2(0.06711056, 0.00583715))));
    float ang = noise * 6.2831853;
    vec2 rot = vec2(cos(ang), sin(ang));
    float radiusPx = Blur * PxScale * mix(0.6, 1.0, smoothstep(0.0, 0.6, t));

    vec3 col;

    if (abs(Dispersion) > 0.0001) {
        col = vec3(
            blurred(fp + offPx * (1.0 + Dispersion), radiusPx, rot).r,
            blurred(fp + offPx, radiusPx, rot).g,
            blurred(fp + offPx * (1.0 - Dispersion), radiusPx, rot).b
        );
    } else {
        col = blurred(fp + offPx, radiusPx, rot);
    }

    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    col = mix(vec3(luma), col, SATURATION);
    col = mix(col, Tint.rgb, Tint.a);

    float ndl = dot(n, LIGHT_DIR);
    float lit = 0.3 + 0.7 * max(ndl, 0.0) + 0.35 * max(-ndl, 0.0);
    float rim = pow(1.0 - t, 3.0);
    float line = 1.0 - smoothstep(0.0, 1.5 * aa, -d);
    float fresnel = pow(1.0 - N.z, 2.0);

    float glow = clamp(Highlight * (rim * lit + 0.6 * line * lit + 0.5 * fresnel * lit), 0.0, 1.0);
    col = 1.0 - (1.0 - clamp(col, 0.0, 1.0)) * (1.0 - glow);

    fragColor = vec4(col, mask * Alpha);
}