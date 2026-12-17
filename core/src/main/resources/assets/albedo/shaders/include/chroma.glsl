#ifndef ALBEDO_CHROMA_GLSL
#define ALBEDO_CHROMA_GLSL

#include <albedo:oklab.glsl>

#define ALBEDO_CHROMA_VEC4S 26
#define ALBEDO_CHROMA_MAX_AMOUNT 0.26

bool albedoChromaInGamut(vec3 rgb) {
    return all(greaterThanEqual(rgb, vec3(-1e-6))) && all(lessThanEqual(rgb, vec3(1.0 + 1e-6)));
}

vec3 albedoChromaSrgb(vec3 lab) {
    vec3 rgb = albedoLabToLinear(lab);
    if (!albedoChromaInGamut(rgb)) {
        float lo = 0.0;
        float hi = 1.0;
        for (int i = 0; i < 8; i++) {
            float mid = (lo + hi) * 0.5;
            if (albedoChromaInGamut(albedoLabToLinear(vec3(lab.x, lab.yz * mid)))) lo = mid;
            else hi = mid;
        }
        rgb = albedoLabToLinear(vec3(lab.x, lab.yz * lo));
    }
    rgb = clamp(rgb, 0.0, 1.0);
    return vec3(albedoLinearToSrgb(rgb.r), albedoLinearToSrgb(rgb.g), albedoLinearToSrgb(rgb.b));
}

int albedoChromaSpeed(vec4 texel) {
    return int(texel.a * 255.0 + 0.5);
}

float albedoChromaTurn(vec4 turns, int speed) {
    int i = speed - (speed / 4) * 4;
    return dot(turns, vec4(equal(ivec4(i), ivec4(0, 1, 2, 3))));
}

float albedoChromaDither(vec2 at) {
    vec2 p = floor(at);
    float level = 0.0;
    float weight = 64.0;
    for (int i = 0; i < 4; i++) {
        vec2 bit = mod(p, 2.0);
        level += weight * mod(2.0 * bit.x + 3.0 * bit.y, 4.0);
        weight *= 0.25;
        p = floor(p * 0.5);
    }
    return (level + 0.5) / 256.0 - 0.5;
}

vec4 albedoChroma(vec4 color, vec4 texel, float turn, vec2 at) {
    if (color.a == 0.0) return color;
    float hue = (floor(texel.r * 255.0 + 0.5) * 256.0 + floor(texel.g * 255.0 + 0.5)) / 65536.0 + turn;
    float angle = 6.283185307 * fract(hue);
    vec3 rgb = vec3(albedoSrgbToLinear(color.r), albedoSrgbToLinear(color.g), albedoSrgbToLinear(color.b));
    vec3 lab = albedoLinearToLab(rgb);
    lab.yz += texel.b * ALBEDO_CHROMA_MAX_AMOUNT * vec2(cos(angle), sin(angle));
    return vec4(albedoChromaSrgb(lab) + albedoChromaDither(at) / 255.0, color.a);
}

#endif
