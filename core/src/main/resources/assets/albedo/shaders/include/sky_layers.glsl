#ifndef ALBEDO_SKY_LAYERS_GLSL
#define ALBEDO_SKY_LAYERS_GLSL

#include <albedo:oklab.glsl>

#define ALBEDO_MAX_LAYERS 8
#define ALBEDO_LAYER_VEC4S 10
#define ALBEDO_RING 64

#define ALBEDO_BLEND_ADD 1
#define ALBEDO_BLEND_SCREEN 2
#define ALBEDO_BLEND_MULTIPLY 3

#define ALBEDO_FLAG_TWINKLE 1
#define ALBEDO_FLAG_TRAILS 2
#define ALBEDO_FLAG_SPIKES 4
#define ALBEDO_FLAG_PULSE 8
#define ALBEDO_FLAG_DUST 16
#define ALBEDO_FLAG_JETS 32
#define ALBEDO_FLAG_DETAIL 64
#define ALBEDO_FLAG_MOTION 128
#define ALBEDO_FLAG_CLOUD 256

#define ALBEDO_CLOUD_OCTAVES 6
#define ALBEDO_CLOUD_FIELD_OCTAVES 3

#ifdef ALBEDO_PLAIN_UNIFORMS
uniform vec4 SkyHeader;
uniform vec4 SkyWorld[3];
uniform vec4 SkyLayers[ALBEDO_MAX_LAYERS * ALBEDO_LAYER_VEC4S];
uniform vec4 SkyRing[ALBEDO_RING];
#else
layout(std140) uniform AlbedoSky {
    vec4 SkyHeader;
    vec4 SkyWorld[3];
    vec4 SkyLayers[ALBEDO_MAX_LAYERS * ALBEDO_LAYER_VEC4S];
    vec4 SkyRing[ALBEDO_RING];
};
#endif

uniform sampler2D AlbedoTerms;

#if __VERSION__ >= 130
#define ALBEDO_TERM_ROWS float(textureSize(AlbedoTerms, 0).y)
#define ALBEDO_TERM_READ(uv) textureLod(AlbedoTerms, uv, 0.0)
#else
#define ALBEDO_TERM_ROWS float(textureSize2D(AlbedoTerms, 0).y)
#define ALBEDO_TERM_READ(uv) texture2D(AlbedoTerms, uv)
#endif

const float ALBEDO_PI = 3.14159265358979;
const float ALBEDO_FADE = 3.0;

#include <albedo:sky_noise.glsl>

float albedoSmooth(float a, float b, float t) {
    float x = clamp((t - a) / (b - a), 0.0, 1.0);
    return x * x * (3.0 - 2.0 * x);
}

float albedoLightness(vec3 c) {
    return albedoLinearToLab(c).x;
}

vec4 albedoLightAlpha(vec3 light, vec3 empty) {
    float a = min(1.0, max(light.r, max(light.g, light.b)));
    return vec4(a > 0.0 ? light / a : empty, a);
}

vec4 albedoLayer(int layer, int slot) {
    return SkyLayers[layer * ALBEDO_LAYER_VEC4S + slot];
}

vec4 albedoMix(int layer, float t) {
    t = clamp(t, 0.0, 1.0);
    vec4 alphas = albedoLayer(layer, 2);
    vec3 lab = mix(albedoLayer(layer, 5).xyz, albedoLayer(layer, 6).xyz, t);
    return vec4(albedoLabToLinear(lab), alphas.z + (alphas.w - alphas.z) * t);
}

vec4 albedoGradient(int layer, vec3 p) {
    vec4 values = albedoLayer(layer, 1);
    float t = asin(clamp(p.y, -1.0, 1.0)) / (ALBEDO_PI / 2.0);
    float soft = 0.03 + values.z * 0.9;
    return albedoMix(layer, albedoSmooth(values.w - soft, values.w + soft, t));
}

vec4 albedoGlow(int layer, vec3 p) {
    vec4 values = albedoLayer(layer, 1);
    float el = degrees(asin(clamp(p.y, -1.0, 1.0)));
    float band = max(1.0, values.w * 60.0);
    float v = el >= 0.0 ? el / band : -el / (band * 0.35);
    float along = 1.0;
    if (values.z < 1.0) {
        float az = atan(p.x, -p.z);
        float spread = 0.15 + values.z * ALBEDO_PI;
        along = exp(-(az / spread) * (az / spread));
    }
    return vec4(albedoLayer(layer, 3).rgb, exp(-v * v) * along * albedoLayer(layer, 2).z);
}

#ifdef ALBEDO_SCREEN_SPIKES
vec3 albedoScreenUp = vec3(0.0, 1.0, 0.0);
#endif

#include <albedo:sky_stars.glsl>

float albedoPulseNoise(int layer, vec3 p) {
    vec4 shape = albedoLayer(layer, 2);
    return albedoNoise(p * (2.2 / shape.x), int(shape.y) + 71);
}

float albedoPulse(int layer, float n, float v) {
    float amount = albedoLayer(layer, 4).w;
    if (amount <= 0.0) return 1.0;
    float region = albedoSmooth(-0.35, 0.0, n);
    if (region <= 0.0) return 1.0;
    float phase = 1.5 * n, m = 0.5 + 0.5 * sin(9.0 * n);
    float time = max(SkyHeader.w, 0.0);
    float wave = (1.0 - m) * (1.0 - m) * albedoWave(1.0 / 4.5, phase, time)
            + 2.0 * m * (1.0 - m) * albedoWave(1.0 / 5.625, phase * 1.3, time) + m * m * albedoWave(1.0 / 7.2, phase * 1.6, time);
    return exp(amount * amount * 2.4 * region * wave * (0.4 + 0.6 * v));
}

vec3 albedoBrighten(vec3 c, float k) {
    float peak = max(c.r, max(c.g, c.b));
    if (k > 1.0 && peak > 0.0) {
        float room = max(1.0 - peak, 1e-4);
        k = (peak + room * (1.0 - exp(-peak * (k - 1.0) / room))) / peak;
    }
    return c * k;
}

vec4 albedoCloudsField(int layer, vec3 p, int flags) {
    vec4 shape = albedoLayer(layer, 2);
    float v = albedoFbmPart(p * (2.5 / shape.x), int(shape.y), 0, ALBEDO_CLOUD_FIELD_OCTAVES, ALBEDO_CLOUD_OCTAVES) * 0.5 + 0.5;
    return vec4(v, (flags & ALBEDO_FLAG_PULSE) != 0 ? albedoPulseNoise(layer, p) : 0.0, 0.0, 0.0);
}

vec4 albedoClouds(int layer, vec3 p, vec4 field, int flags) {
    vec4 values = albedoLayer(layer, 1);
    vec4 shape = albedoLayer(layer, 2);
    float v = field.x + albedoFbmPart(p * (2.5 / shape.x), int(shape.y), ALBEDO_CLOUD_FIELD_OCTAVES, ALBEDO_CLOUD_OCTAVES,
            ALBEDO_CLOUD_OCTAVES) * 0.5;
    vec4 c = albedoMix(layer, v);
    float edge = 1.0 - values.z * 1.2;
    c.a *= albedoSmooth(edge - 0.12, edge + 0.12, v);
    if ((flags & ALBEDO_FLAG_PULSE) != 0) c.rgb = albedoBrighten(c.rgb, albedoPulse(layer, field.y, v));
    return c;
}

vec4 albedoFractalField(int layer, vec3 p, int flags) {
    vec4 shape = albedoLayer(layer, 2);
    int seed = int(shape.y);
    vec3 q = p * (1.6 / shape.x);
    vec3 bend = vec3(albedoFbm(q + vec3(5.2, 1.3, 2.8), seed + 11, 4), albedoFbm(q + vec3(1.7, 9.2, 4.4), seed + 23, 4),
            albedoFbm(q + vec3(8.3, 2.8, 7.1), seed + 37, 4));
    return vec4(bend, (flags & ALBEDO_FLAG_PULSE) != 0 ? albedoPulseNoise(layer, p) : 0.0);
}

vec4 albedoFractal(int layer, vec3 p, vec4 field, int flags) {
    vec4 values = albedoLayer(layer, 1);
    vec4 shape = albedoLayer(layer, 2);
    vec3 q = p * (1.6 / shape.x);
    float v = albedoRidged(q + values.z * 1.6 * field.xyz, int(shape.y), 6);
    v = v * v;
    vec4 c = albedoMix(layer, v);
    c.a *= clamp(v * 1.6, 0.0, 1.0);
    if ((flags & ALBEDO_FLAG_PULSE) != 0) c.rgb = albedoBrighten(c.rgb, albedoPulse(layer, field.w, v));
    return c;
}

#include <albedo:sky_galaxy.glsl>

#include <albedo:sky_deep_field.glsl>

#include <albedo:sky_meteors.glsl>

#include <albedo:sky_aurora.glsl>

#include <albedo:sky_eclipse.glsl>

vec3 albedoBlend(int blend, vec3 b, vec3 v, float k) {
    if (blend == ALBEDO_BLEND_ADD) return b + v * k;
    if (blend == ALBEDO_BLEND_SCREEN) {
        vec3 bb = clamp(b, 0.0, 1.0);
        vec3 vv = clamp(v, 0.0, 1.0);
        return b + (vv - bb * vv) * k;
    }
    if (blend == ALBEDO_BLEND_MULTIPLY) return b + (b * v - b) * k;
    return b + (v - b) * k;
}

vec3 albedoRing(float azimuth) {
    float at = mod(azimuth, 360.0) / 360.0 * float(ALBEDO_RING) - 0.5;
    float base = floor(at);
    int i0 = int(mod(base, float(ALBEDO_RING)));
    int i1 = int(mod(base + 1.0, float(ALBEDO_RING)));
    return mix(SkyRing[i0].rgb, SkyRing[i1].rgb, at - base);
}

vec4 albedoField(int slot, vec3 dir) {
    float rows = ALBEDO_TERM_ROWS;
    float slotRows = rows / max(1.0, SkyHeader.z);
    float u = atan(dir.x, -dir.z) / (2.0 * ALBEDO_PI);
    float y = clamp((0.5 - asin(clamp(dir.y, -1.0, 1.0)) / ALBEDO_PI) * slotRows, 0.5, slotRows - 0.5);
    return ALBEDO_TERM_READ(vec2(u, (float(slot) * slotRows + y) / rows));
}

vec3 albedoTerm(int slot, vec3 dir) {
    return albedoField(slot, dir).rgb;
}

float albedoToSrgb(float linear) {
    return albedoLinearToSrgb(clamp(linear, 0.0, 1.0)) * 255.0;
}

float albedoByteToLinear(float channel) {
    return albedoSrgbToLinear(channel / 255.0);
}

vec3 albedoPosterize(int layer, vec3 img) {
    float steps = floor(2.0 + albedoLayer(layer, 1).z * 14.0 + 0.5) - 1.0;
    vec3 result = vec3(0.0);
    for (int c = 0; c < 3; c++) {
        float q = floor(albedoToSrgb(img[c]) / 255.0 * steps + 0.5) / steps;
        result[c] = albedoByteToLinear(floor(q * 255.0 + 0.5));
    }
    return result;
}

vec3 albedoHueShift(int layer, vec3 img) {
    float angle = albedoLayer(layer, 1).z * 2.0 * ALBEDO_PI;
    float c = cos(angle), s = sin(angle);
    vec3 lab = albedoLinearToLab(max(img, 0.0));
    return max(albedoLabToLinear(vec3(lab.x, lab.y * c - lab.z * s, lab.y * s + lab.z * c)), 0.0);
}

vec3 albedoVignette(int layer, vec3 img, vec3 p) {
    float radius = radians(90.0 * albedoLayer(layer, 2).x);
    float dist = acos(clamp(-p.z, -1.0, 1.0));
    float k = albedoSmooth(radius * 0.3, radius, dist) * albedoLayer(layer, 1).z * albedoLayer(layer, 2).z;
    return img + (albedoLayer(layer, 3).rgb - img) * k;
}

vec4 albedoBloom(int layer, vec3 img, vec3 dir) {
    return vec4(img + albedoTerm(int(albedoLayer(layer, 3).w), dir), 1.0);
}

vec4 albedoTermFilter(int layer, vec3 dir) {
    return vec4(albedoTerm(int(albedoLayer(layer, 3).w), dir), 1.0);
}

vec3 albedoFrame(int layer, vec3 dir) {
    return vec3(dot(albedoLayer(layer, 7).xyz, dir), dot(albedoLayer(layer, 8).xyz, dir), dot(albedoLayer(layer, 9).xyz, dir));
}

float albedoMaskLight[ALBEDO_MAX_LAYERS];
float albedoMaskDark[ALBEDO_MAX_LAYERS];

void albedoMaskSource(int layer, vec4 s) {
    float a = clamp(s.a, 0.0, 1.0);
    float lightness = clamp(albedoLightness(clamp(s.rgb, 0.0, 1.0)), 0.0, 1.0);
    albedoMaskLight[layer] = lightness * a;
    albedoMaskDark[layer] = (1.0 - lightness) * a;
}

vec3 albedoShow(vec3 img, vec4 s, int layer, int blend, int maskIndex, bool maskDark) {
    float maskValue = maskIndex < 0 ? 1.0 : maskDark ? albedoMaskDark[maskIndex] : albedoMaskLight[maskIndex];
    float k = albedoLayer(layer, 1).y * maskValue * clamp(s.a, 0.0, 1.0);
    return k > 0.0 ? albedoBlend(blend, img, s.rgb, k) : img;
}

vec3 albedoSky(vec3 dir, float footprint) {
    float el = degrees(asin(clamp(dir.y, -1.0, 1.0)));
    float fade = SkyHeader.y > 0.5 ? 0.0 : albedoSmooth(0.0, ALBEDO_FADE, -el);
    vec3 img = vec3(0.0);
    if (fade < 1.0) {
        vec4 s;
        vec3 world = vec3(dot(SkyWorld[0].xyz, dir), dot(SkyWorld[1].xyz, dir), dot(SkyWorld[2].xyz, dir));
        ALBEDO_LAYER_STEPS
    }
    if (fade > 0.0) img += (albedoRing(degrees(atan(dir.x, -dir.z))) - img) * fade;
    return img;
}

vec3 albedoEncode(vec3 linear, ivec2 pixel) {
    float d = albedoUnit(albedoHash(ivec3(pixel, 0), 77)) - 0.5;
    vec3 srgb = vec3(albedoToSrgb(linear.r), albedoToSrgb(linear.g), albedoToSrgb(linear.b)) + d;
    return clamp(floor(srgb + 0.5), 0.0, 255.0) / 255.0;
}

vec3 albedoSharpPixel(vec3 position, ivec2 pixel) {
    vec3 dir = normalize(position);
    float footprint = max(length(dFdx(dir)), length(dFdy(dir)));
#ifdef ALBEDO_SCREEN_SPIKES
    albedoScreenUp = dFdy(dir);
#endif
    return albedoEncode(albedoSky(dir, footprint), pixel);
}

#endif
