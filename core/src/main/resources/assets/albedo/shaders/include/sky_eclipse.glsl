#ifndef ALBEDO_SKY_ECLIPSE_GLSL
#define ALBEDO_SKY_ECLIPSE_GLSL

// The moon at size 100 % has a radius of 6 degrees.
const float ALBEDO_ECLIPSE_RADIUS = 0.10471976;
const float ALBEDO_ECLIPSE_REACH = 9.0;
const float ALBEDO_ECLIPSE_CORONA = 0.6;

const float ALBEDO_ECLIPSE_LIMB_REACH = 1.54;
const float ALBEDO_ECLIPSE_LIMB_RIM = 0.0072;
const int ALBEDO_ECLIPSE_LIMB_STRING = 88;
const float ALBEDO_ECLIPSE_LIMB_BEHIND = 3.0;
const float ALBEDO_ECLIPSE_LIMB_SUN = 0.9982;
const int ALBEDO_ECLIPSE_LIMB_STARS = 3;
const int ALBEDO_ECLIPSE_LIMB_RAYS = 13;
const int ALBEDO_ECLIPSE_LIMB_RAY_SEED = 540;
const int ALBEDO_ECLIPSE_LIMB_PROMINENCES = 5;
const float ALBEDO_ECLIPSE_LIMB_RAY_WIDTH = 0.0020;
const float ALBEDO_ECLIPSE_LIMB_BEAD_REACH = 0.54;
const float ALBEDO_ECLIPSE_LIMB_PLASMA_REACH = 0.21;
const vec3 ALBEDO_ECLIPSE_LIMB_ROSE = vec3(1.0, 0.035, 0.070);
const vec3 ALBEDO_ECLIPSE_LIMB_FLAME = vec3(1.0, 0.25, 0.060);
const vec3 ALBEDO_ECLIPSE_LIMB_HOT = vec3(1.0, 0.86, 0.62);
const vec3 ALBEDO_ECLIPSE_LIMB_EMBER = vec3(1.0, 0.62, 0.35);
const vec3 ALBEDO_ECLIPSE_LIMB_EARTHSHINE = vec3(0.0061, 0.0079, 0.0113);
const vec3 ALBEDO_ECLIPSE_LIMB_LIGHT = vec3(0.50, 0.62, 0.60);
const vec2 ALBEDO_ECLIPSE_LIMB_TYCHO = vec2(-0.140, -0.680);
const vec2 ALBEDO_ECLIPSE_LIMB_COPERNICUS = vec2(-0.337, 0.174);
const float ALBEDO_ECLIPSE_LIMB_CONTRAST = 0.70;
const float ALBEDO_ECLIPSE_LIMB_RELIEF = 2.4;
const float ALBEDO_ECLIPSE_LIMB_PEAKS = 0.160;
const float ALBEDO_ECLIPSE_LIMB_SWELL = 0.0045;
const int ALBEDO_ECLIPSE_LIMB_NAMED = 10;
const int ALBEDO_ECLIPSE_LIMB_GRIDS = 7;

// x: angle, y: height, z: half width of an arch, or 0 for a flame, w: lean.
vec4 albedoEclipseLimbProminence(int i) {
    if (i == 0) return vec4(2.270, 0.110, 0.080, 0.30);
    if (i == 1) return vec4(-0.580, 0.115, 0.0, 0.60);
    if (i == 2) return vec4(-1.740, 0.060, 0.060, -0.35);
    if (i == 3) return vec4(-0.300, 0.075, 0.0, 0.50);
    return vec4(1.840, 0.052, 0.030, -0.50);
}

// Four values in 0..1 from one hash.
vec4 albedoEclipseLimbDice(int i, int j, int seed) {
    uint h = albedoHash(ivec3(i, j, 0), seed);
    return vec4(float(h >> 24u), float((h >> 16u) & 255u), float((h >> 8u) & 255u), float(h & 255u)) / 255.0;
}

float albedoEclipseLimbCycle(float perHour, float phase, float motion, float time) {
    return sin(2.0 * ALBEDO_PI * (fract(albedoTurns(perHour, motion, time)) + phase));
}

// Height of the edge of the moon over radius 1: smooth plains, ranges of mountains, craters seen from the side. soft: size of a pixel.
float albedoEclipseLimbProfileSoft(vec2 unit, float soft, int seed) {
    float h = 0.0, wild = 1.0, last = 1.0;
    for (int o = 0; o < 9; o++) {
        float many = o == 0 ? 2.6 : 5.7 * exp(0.79 * float(o - 1));
        float clear = 1.0 - albedoSmooth(0.25, 0.5, soft * many);
        if (clear <= 0.0) break;
        float n = albedoNoise(vec3(unit * many, 3.7 + 5.3 * float(o)), seed + 400 + o);
        if (o == 0) wild = 0.38 + 0.62 * albedoSmooth(-0.20, 0.26, n);
        else if (o == 1) h = ALBEDO_ECLIPSE_LIMB_SWELL * n;
        else {
            // the wide ranges are round, only the small ones have sharp crests
            float peak = 1.0 - 1.5 * sqrt(n * n + 0.004 + 6.0 / (many * many));
            float tall = ALBEDO_ECLIPSE_LIMB_PEAKS / (many + 16.0) * (1.0 + 0.045 * many) / (1.0 + 0.0095 * many);
            h += clear * wild * tall * (peak * peak - 0.45) * (0.5 + 0.5 * last);
            last = peak;
        }
    }
    float turn = atan(unit.y, unit.x) / (2.0 * ALBEDO_PI) + 1.0;
    for (int k = 0; k < 6; k++) {
        int row = k / 3, cells = row == 0 ? 19 : 53;
        float g = turn * float(cells);
        int at = int(floor(g)) + k - 3 * row - 1;
        vec4 o = albedoEclipseLimbDice(albedoRepeat(at, cells), 20 + row, seed + 400);
        float wide = 0.10 + 0.26 * o.y, x = abs(g - float(at) - 0.2 - 0.6 * o.x) / wide;
        if (x > 1.8 || o.z < 0.35) continue;
        float size = wide * 2.0 * ALBEDO_PI / float(cells);
        h += (row == 0 ? 0.05 : 0.10) * size * (0.4 + 0.6 * o.w) * (0.5 * albedoGauss((x - 1.0) / 0.32) - 1.0 + albedoSmooth(0.1, 1.05, x))
                * (1.0 - albedoSmooth(0.2, 0.5, soft / size));
    }
    h += 0.0016;
    return h > 0.0 ? h / (1.0 + 18.0 * h) : h / (1.0 - 70.0 * h);
}

float albedoEclipseLimbSea(vec2 p, float x, float y, float w, float h) {
    float u = (p.x - x) / w, v = (p.y - y) / h;
    return exp(-0.7 * (u * u + v * v));
}

// Known craters. xy: place on the disc, z: radius, w: depth.
vec4 albedoEclipseLimbNamed(int i) {
    if (i == 0) return vec4(ALBEDO_ECLIPSE_LIMB_TYCHO, 0.050, 1.25);
    if (i == 1) return vec4(ALBEDO_ECLIPSE_LIMB_COPERNICUS, 0.052, 1.15);
    if (i == 2) return vec4(-0.115, -0.850, 0.088, 0.85);
    if (i == 3) return vec4(0.045, -0.165, 0.062, 0.70);
    if (i == 4) return vec4(0.430, -0.195, 0.046, 1.00);
    if (i == 5) return vec4(0.800, -0.410, 0.060, 1.00);
    if (i == 6) return vec4(-0.605, -0.690, 0.075, 0.70);
    if (i == 7) return vec4(0.340, -0.560, 0.080, 0.75);
    if (i == 8) return vec4(-0.100, 0.780, 0.044, 0.80);
    return vec4(0.560, 0.700, 0.066, 0.80);
}

// The ground around one crater, d away from its middle. xyz: slope of the ground, w: light and dark ground.
vec4 albedoEclipseLimbCrater(vec3 d, float size, float deep, float foot, float swell) {
    float far = length(d), x = far / size * swell;
    if (x > 2.1) return vec4(0.0);
    float plain = 0.55 * albedoSmooth(0.03, 0.06, size);
    float s = albedoSmooth(plain, 0.86, x) * (1.0 - albedoSmooth(0.84, 1.03, x))
            - 0.42 * albedoSmooth(0.97, 1.12, x) * exp(-2.6 * max(x - 1.0, 0.0)) * (1.0 - albedoSmooth(1.4, 2.1, x));
    if (plain > 0.2) s -= 0.9 * x / 0.15 * albedoGauss(x / 0.15);
    return deep * (1.0 - albedoSmooth(0.32, 0.75, foot / size))
            * vec4(s / max(far, 1e-5) * d, 0.30 * albedoGauss((x - 1.0) / 0.13) - 0.22 * (1.0 - albedoSmooth(0.5, 0.95, x)));
}

// Craters on the sphere, from a few large ones to many dimples, summed.
vec4 albedoEclipseLimbCraters(vec3 p, float foot, float wobble, int seed) {
    vec2 m = p.xy * sqrt(2.0 / (1.0 + p.z));
    vec4 sum = vec4(0.0);
    float swell = 1.0 + 0.15 * wobble;
    for (int k = 0; k < ALBEDO_ECLIPSE_LIMB_NAMED; k++) {
        vec4 b = albedoEclipseLimbNamed(k);
        sum += albedoEclipseLimbCrater(p - vec3(b.xy, sqrt(1.0 - dot(b.xy, b.xy))), b.z, b.w, foot, swell);
    }
    for (int layer = 0; layer < ALBEDO_ECLIPSE_LIMB_GRIDS; layer++) {
        float cell = 0.40 * exp(-0.58 * float(layer));
        if (foot > 0.26 * cell) break;
        vec2 g = m / cell + vec2(19.71, 7.37) * float(layer + 1), base = floor(g);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                uint h = albedoHash(ivec3(int(base.x) + i, int(base.y) + j, layer), seed);
                float u = float(h & 1023u) / 1023.0, size = 0.12 + 0.23 * u * u;
                // most candidates are too far away, whatever the map stretches, or too small to see
                vec2 e = g - base - vec2(float(i), float(j)) - vec2(float(h >> 22u), float((h >> 12u) & 1023u)) / 1024.0;
                if (dot(e, e) > 13.0 * size * size || foot > 0.75 * cell * size) continue;
                e = m - e * cell;
                float far2 = dot(e, e);
                if (far2 > 2.6) continue;
                u = fract(u * 37.0);
                vec3 c = vec3(e * sqrt(1.0 - 0.25 * far2), 1.0 - 0.5 * far2);
                sum += albedoEclipseLimbCrater(p - c, cell * size, 0.30 + 0.90 * u * u, foot, swell);
            }
        }
    }
    return sum;
}

// The ground of the moon in earthshine. slope: how the craters tilt it, for other lights.
vec3 albedoEclipseLimbFace(vec2 q, float fp, float detail, int seed, out vec3 slope) {
    float z = sqrt(max(1.0 - dot(q, q), 0.0));
    vec3 p = vec3(q, z);
    float foot = fp / max(z, 0.12), rim = exp(-3.2 * z);
    vec3 toLight = normalize(ALBEDO_ECLIPSE_LIMB_LIGHT + 0.45 * rim * p);
    bool north = q.y > -0.12;
    vec2 t = north ? q - ALBEDO_ECLIPSE_LIMB_COPERNICUS : (q - ALBEDO_ECLIPSE_LIMB_TYCHO) * vec2(1.0, 1.35), m = q;
    float reach = north ? 0.24 : 0.66, tl = max(length(t), 1e-4), grain = 0.0, tone = 0.0, streak = 0.0, wobble = 0.0;
    float relief = 0.0, dorsa = 0.0;
    for (int o = 0; o < 11; o++) {
        // two octaves for each bend of the coasts, four of grain, the tone of the seas, two for the dust rays, that end at their reach
        if (o > 8 && tl >= reach) break;
        float many = o < 2 ? 4.4 : o < 4 ? 8.9 : o == 4 ? 15.0 : o == 5 ? 30.5 : o == 6 ? 61.8 : o == 7 ? 125.5
                : o == 8 ? 4.3 : o == 9 ? 3.1 : 9.7;
        float clear = 1.0 - albedoSmooth(0.25, 0.5, (o > 8 ? fp / tl : foot) * many);
        if (clear <= 0.0) continue;
        vec3 at = o > 8 ? vec3(t / tl * many, 2.0 + 1.5 * tl) : p * many + (o < 4 ? 5.0 * float(o) : 0.0);
        float n = clear * albedoNoise(at, seed + (o > 8 ? 21 : 11) + o);
        if (o == 0 || o == 2) m.x += (o == 0 ? 0.07 : 0.035) * n;
        else if (o < 4) m.y += (o == 1 ? 0.07 : 0.035) * n;
        else if (o < 8) {
            grain += n * (o == 4 ? 0.853 : o == 5 ? 0.427 : o == 6 ? 0.213 : 0.107);
            if (o < 6) wobble += n;
        } else if (o == 8) tone = n;
        else streak += (o == 9 ? 1.0 : 0.8) * n;
    }
    // the hills: how the ground falls toward the light
    for (int o = 0; o < 5; o++) {
        float many = o == 0 ? 6.0 : o == 1 ? 13.7 : o == 2 ? 31.0 : o == 3 ? 70.0 : 161.0;
        float clear = 1.0 - albedoSmooth(0.25, 0.5, foot * many);
        if (clear <= 0.0) break;
        for (int i = 0; i < 2; i++) {
            float n = clear * albedoNoise(p * many + 0.3 * float(i) * toLight, seed + 21 + o), up = i == 0 ? 1.0 : -1.0;
            relief -= up * sqrt(n * n + 0.004) * (o == 0 ? 0.5 : 1.0);
            if (o == 0) dorsa += up * albedoGauss(n / 0.035);
        }
    }
    float sea = albedoEclipseLimbSea(m, -0.27, 0.53, 0.29, 0.25) + albedoEclipseLimbSea(m, 0.28, 0.46, 0.17, 0.17)
            + albedoEclipseLimbSea(m, 0.48, 0.16, 0.24, 0.17) + albedoEclipseLimbSea(m, 0.82, 0.29, 0.065, 0.11)
            + albedoEclipseLimbSea(m, 0.75, -0.12, 0.11, 0.19) + albedoEclipseLimbSea(m, 0.55, -0.27, 0.09, 0.09)
            + 0.9 * albedoEclipseLimbSea(m, -0.24, -0.33, 0.20, 0.14) + albedoEclipseLimbSea(m, -0.57, -0.41, 0.09, 0.11)
            + albedoEclipseLimbSea(m, -0.72, 0.22, 0.15, 0.36) + 0.8 * albedoEclipseLimbSea(m, -0.46, -0.05, 0.21, 0.17)
            + 0.8 * albedoEclipseLimbSea(m, 0.02, 0.83, 0.42, 0.05) + 0.45 * albedoEclipseLimbSea(m, 0.05, 0.22, 0.09, 0.06);
    sea = albedoSmooth(0.60, 0.80, sea + 0.13 * grain) * (0.86 + 0.5 * tone);
    float rough = 1.0 - 0.85 * min(sea, 1.0);
    vec4 craters = albedoEclipseLimbCraters(p, fp / max(sqrt(z * sqrt(z)), 0.12), wobble, seed + 100);
    slope = craters.xyz * (1.0 - 0.6 * sea);
    float bright = 1.0 - 0.64 * sea + 0.25 * rough * grain + craters.w * (1.0 - 0.6 * sea);
    // dust thrown out by two young craters: long broken rays and a bright skirt
    float near = north ? 0.052 : 0.050, thrown = albedoSmooth(-0.02, 0.40, streak + 0.12 * grain) * (0.9 + 1.4 * tone + 1.1 * grain);
    bright += (1.7 * max(thrown, 0.0) * exp(-1.6 * tl / reach) * (1.0 - albedoSmooth(0.55, 1.0, tl / reach))
            + 0.35 * exp(-max(tl - near, 0.0) / near) * (1.0 + 1.2 * grain)) * albedoSmooth(0.7, 1.1, tl / near);
    bright += 0.45 * exp(-length(q - vec2(-0.61, 0.14)) / 0.032) + 0.75 * exp(-length(q - vec2(-0.67, 0.405)) / 0.02)
            + 0.5 * exp(-length(q - vec2(0.70, 0.276)) / 0.022);
    float lit = -ALBEDO_ECLIPSE_LIMB_RELIEF * dot(slope, toLight) + 0.8 * rough * relief + 0.35 * sea * dorsa;
    bright = max(bright, 0.12) * max(1.0 + lit / (1.0 + 0.35 * abs(lit)), 0.12) * (0.80 + 1.0 * rim);
    vec3 tint = mix(vec3(1.0, 1.0, 0.98), vec3(0.86, 1.0, 1.10), min(sea, 1.0));
    return ALBEDO_ECLIPSE_LIMB_EARTHSHINE * tint * (0.75 + (bright - 0.75) * ALBEDO_ECLIPSE_LIMB_CONTRAST * (0.3 + 0.7 * detail));
}

// Thin rays through a point: pairs on one line, each side with its own length. y: the part of the light near the tips.
vec2 albedoEclipseLimbRays(vec2 d, vec2 radial, float size, float fp, float motion, float time, int seed) {
    // rays along the limb would read as a flat streak, so they stay short
    vec2 sum = vec2(0.0);
    for (int k = 0; k < ALBEDO_ECLIPSE_LIMB_RAYS; k++) {
        vec4 o = albedoEclipseLimbDice(k, 0, seed);
        float a = ALBEDO_PI * (float(k) + 1.3 * o.x) / float(ALBEDO_ECLIPSE_LIMB_RAYS);
        vec2 e = vec2(cos(a), sin(a));
        float along = dot(d, e), across = d.x * e.y - d.y * e.x;
        // nothing is left at five widths
        if (abs(across) > max(0.011, 3.0 * fp)) continue;
        vec2 mine = along < 0.0 ? o.yz : vec2(o.w, fract(o.y + o.w));
        float u = mine.x, len = size * (0.12 + 0.88 * u * u * u) * (0.45 + 0.55 * abs(dot(e, radial)));
        len *= 1.0 + 0.16 * albedoEclipseLimbCycle(300.0 + 420.0 * u, mine.y, motion, time);
        float t = abs(along) / len;
        if (t >= 1.0) continue;
        float left = 1.0 - t;
        float thin = ALBEDO_ECLIPSE_LIMB_RAY_WIDTH * left * (0.35 + 0.65 * u) + 0.0002, wide = max(thin, 0.6 * fp);
        float v = left * left * thin / wide * albedoGauss(across / wide) / (1.0 + abs(along) / (0.25 * size));
        sum += v * vec2(1.0, t);
    }
    return sum;
}

// Fine short straight needles around a bead, mostly on one side. Returns a squared amount.
float albedoEclipseLimbFringe(vec2 d, vec2 dir, float lane, float fp, int seed) {
    float far = max(length(d), 1e-4), foot = fp / far;
    vec2 n = d / far;
    float mask = albedoSmooth(-0.55, 0.75, 0.5 * dot(n, vec2(cos(2.0 * lane), sin(2.0 * lane))) - 0.5 * dot(n, dir));
    float v = 0.30;
    for (int o = 0; o < 3; o++) {
        float many = o == 0 ? 8.0 : o == 1 ? 23.0 : 67.0;
        v += (o == 1 ? 1.3 : 0.9) * albedoNoise(vec3(n * many, lane), seed + o)
                * (1.0 - albedoSmooth(0.25, 0.5, many * foot));
    }
    v = max(v, 0.0);
    return mask * v * v;
}

// Noise around the limb. x: cells per radian, y: how fast it changes with height, z: its start, w: how far the sway moves it.
vec4 albedoEclipseLimbRing(int o) {
    if (o == 0) return vec4(34.0, 0.0, 1.3, 0.0);
    if (o == 1) return vec4(110.0, 0.0, 4.1, 0.0);
    if (o == 2) return vec4(223.0, 0.0, 8.3, 0.0);
    if (o == 3) return vec4(52.0, 0.0, 6.6, 0.0);
    if (o == 4) return vec4(4.0, 0.0, 7.7, 0.0);
    if (o == 5) return vec4(170.0, 26.0, 0.5, 0.35);
    if (o == 6) return vec4(430.0, 60.0, 0.5, -0.3);
    return vec4(300.0, 110.0, 0.5, 0.4);
}

// A sheet of plasma along a curve, with threads that stream inside it. x: density, y: how hot it is.
vec2 albedoEclipseLimbPlasma(float along, float across, float wide, float feet, float fp, float motion, float time, int seed) {
    if (abs(across) > 4.0 * wide) return vec2(0.0);
    float slow = albedoTurns(26.0, motion, time), fast = albedoTurns(41.0, motion, time);
    float w1 = 0.0, w2 = 0.0, a = 0.0, b = 0.0, c = 0.0, env = 1.0;
    for (int o = 0; o < 5; o++) {
        float run = o == 0 ? 12.0 : o == 1 ? 27.0 : o == 2 ? 9.0 : o == 3 ? 14.0 : 24.0;
        float many = o == 0 ? 16.0 : o == 1 ? 45.0 : o == 2 ? 75.0 : o == 3 ? 210.0 : 560.0;
        float skew = o < 2 ? 0.0 : o == 3 ? -0.9 : 0.65;
        float n = albedoLoop(along * run, o == 1 || o == 3 ? fast : slow, across * many + along * run * skew, seed + 1 + o);
        float v = max(1.0 - 2.2 * abs(n), 0.0);
        v = 0.33 + (v * v - 0.33) * (1.0 - albedoSmooth(0.25, 0.5, fp * many));
        if (o == 0) w1 = n;
        else if (o == 1) w2 = n;
        else if (o == 2) a = v;
        else if (o == 3) b = v;
        else c = v;
        if (o == 1) {
            across += wide * (0.50 * w1 + 0.25 * w2);
            // sharp on the outer side, hanging veils on the inner one
            float t = across / (wide * clamp(1.0 + 0.8 * w2, 0.5, 1.5));
            env = exp(-t * t * (t > 0.0 ? 3.0 : 0.6)) - 0.004;
            if (env <= 0.0) break;
        }
    }
    if (env <= 0.0) return vec2(0.0);
    float clump = max(0.75 + 0.8 * w2 - 0.7 * w1 + 0.9 * feet, 0.15);
    float threads = 0.55 * a + 0.75 * b * (0.35 + a) + 0.55 * c * (0.3 + b);
    float v = env * clump * (0.60 + 1.0 * threads);
    return vec2(v, clamp(0.9 * (threads - 0.45) * env + 0.25 * feet, 0.0, 1.0));
}

// One prominence: a sheet, and a smaller one behind it.
vec2 albedoEclipseLimbPlume(float u, float v, vec4 b, float fp, float motion, float time, int seed) {
    vec2 sum = vec2(0.0);
    for (int k = 0; k < 2; k++) {
        vec4 o = albedoEclipseLimbDice(k, 1, seed);
        float r1 = o.x - 0.5, r2 = o.y - 0.5, size = 1.0 - 0.38 * float(k), lean = b.w + 0.5 * r1;
        float up = v / (b.y * size), feet = exp(-4.5 * up);
        if (up > 1.9) continue;
        float along, across, wide, keep = 1.0;
        if (b.z > 0.0) {
            float foot = b.z * size * (1.0 + 0.3 * r2), low = min(foot, b.y * size);
            vec2 l = vec2((u - 0.8 * r2 * b.z * float(k) - lean * v) / foot, up);
            along = atan(l.y, l.x) * 0.5 * (foot + b.y * size);
            across = (length(l) - 0.90) * low;
            wide = (0.27 + 0.12 * feet) * low;
        } else {
            float curl = 0.34 * albedoEclipseLimbCycle(240.0, r1 - 0.55 * up, motion, time)
                    + 0.22 * albedoEclipseLimbCycle(150.0, r2 - 0.95 * up, motion, time);
            along = v;
            across = u - 0.5 * r2 * b.y * float(k) - lean * v * (0.35 + 0.5 * up) - 0.32 * b.y * up * curl;
            wide = b.y * (0.11 + 0.13 * up + 0.22 * feet);
            keep = 1.0 - albedoSmooth(0.35, 1.25, up);
        }
        vec2 p = albedoEclipseLimbPlasma(along, across, wide, feet, fp, motion, time, seed + 20 * k + 9);
        p.x *= keep * (1.0 - 0.45 * float(k)) * (1.0 - 0.45 * albedoSmooth(0.1, 1.1, up));
        sum += vec2(p.x, p.x * p.y);
    }
    return vec2(sum.x, sum.y / max(sum.x, 1e-4));
}

// What the beads add up to. bed: how much they flatten the mountains, valley: how deep they cut into the edge.
struct AlbedoEclipseLimbGlare {
    float glow, bed, valley;
    // the fan of the bead that is the brightest here
    float best, second, lane;
    vec2 fanAt;
    int star;
    float starPower, starSize;
    vec2 starAt, starOut;
};

// Adds four beads to the sum, the first is bead number i. x: angle, y: half length along the limb, z: power. rim: the pixel is
// close to the edge of the moon. Four calls and not one long loop, because looking up a bead costs more than most beads.
void albedoEclipseLimbBeads(int i, vec3 b0, vec3 b1, vec3 b2, vec3 b3, vec2 q, float r, vec2 dir, bool rim, float drops, float motion,
        float time, int seed, inout AlbedoEclipseLimbGlare sum) {
    for (int k = 0; k < 4; k++, i++) {
        vec3 b = k == 0 ? b0 : k == 1 ? b1 : k == 2 ? b2 : b3;
        // the glow ends at 0.8 of the reach, the rays of the first star go farther, and the seed moves a bead by up to 0.025
        vec2 from = q - ALBEDO_ECLIPSE_LIMB_SUN * vec2(cos(b.x), sin(b.x));
        float reach = max(0.8 * ALBEDO_ECLIPSE_LIMB_BEAD_REACH, 0.5385 * sqrt(b.z)) + 0.025;
        if (dot(from, from) > reach * reach) continue;
        vec4 o = albedoEclipseLimbDice(i, 2, seed);
        float at = b.x + 0.05 * (o.x - 0.5);
        vec2 e = vec2(cos(at), sin(at)), d = q - e * ALBEDO_ECLIPSE_LIMB_SUN;
        float far = length(d), u = dir.y * e.x - dir.x * e.y, v = r - ALBEDO_ECLIPSE_LIMB_SUN, broken = 1.0;
        float power = b.z * (1.0 + 0.16 * albedoEclipseLimbCycle(560.0 + 500.0 * o.y, o.z, motion, time)
                + 0.10 * albedoEclipseLimbCycle(1300.0 + 900.0 * o.z, o.y, motion, time));
        if (rim) {
            broken += (drops - 1.0) * exp(-abs(v) / 0.007);
            sum.bed = max(sum.bed, albedoGauss(0.7 * u / b.y));
            sum.valley += albedoGauss(u / b.y) * (0.0020 + 0.0090 * b.z) * drops;
        }
        float beside = max(abs(u) - 0.5 * b.y, 0.0), near = sqrt(beside * beside + v * v);
        float x = near / (0.0055 + 0.0100 * b.z), fall = 1.0 - albedoSmooth(0.15, 0.8, far / ALBEDO_ECLIPSE_LIMB_BEAD_REACH);
        sum.glow += power * fall * broken * 11.0 / ((1.0 + x * x) * (1.0 + 0.5 * x));
        float fan = power * fall * exp(-near / (0.007 + 0.048 * b.z * b.z));
        sum.second = max(sum.second, min(fan, sum.best));
        if (fan > sum.best) {
            sum.best = fan;
            sum.fanAt = d;
            sum.lane = 3.7 * float(i);
        }
        // the stars are too far apart to overlap
        if (i < ALBEDO_ECLIPSE_LIMB_STARS && far < 0.5 * sqrt(b.z) + 0.05) {
            sum.star = i;
            sum.starAt = d;
            sum.starOut = e;
            sum.starPower = power;
            sum.starSize = 0.46 * sqrt(b.z);
        }
    }
}

vec4 albedoEclipseLimb(vec2 q, float fp, float detail, float motion, float time, int seed, vec3 silver, vec3 gold) {
    float r = length(q);
    if (r > ALBEDO_ECLIPSE_LIMB_REACH) return vec4(0.0);
    vec2 dir = r > 1e-5 ? q / r : vec2(1.0, 0.0);
    float edge = 1.0, fringe = 0.0, rich = 0.2 + detail;
    vec2 rays = vec2(0.0);
    float chop = 0.0, fine = 0.0, drops = 1.0, uneven = 1.0, spike = 0.0, vein = 0.0, height = 0.0;
    // the beads cut into the edge, which a large pixel touches from farther away
    bool rim = abs(r - 1.0) < max(0.08, 0.5 * fp + 0.03);
    if (rim) {
        float sway = albedoEclipseLimbCycle(170.0, 0.0, motion, time);
        drops = 0.0;
        for (int o = 0; o < 8; o++) {
            vec4 k = albedoEclipseLimbRing(o);
            float clear = 1.0 - albedoSmooth(0.25, 0.5, fp * k.x);
            if (clear <= 0.0) continue;
            float n = albedoNoise(vec3(dir * k.x, (r - 1.0) * k.y + k.z + k.w * sway), seed + (o < 4 ? 20 : 23) + o);
            if (o == 0) chop = n * clear;
            else if (o < 3) fine += n * clear * (o == 1 ? 1.07 : 0.53);
            else if (o == 3) drops = (2.6 * albedoSmooth(-0.40, 0.95, n + 0.22 * fine) - 1.0) * clear;
            else if (o == 4) uneven += 1.2 * n;
            else if (o < 7) spike += (0.45 - 1.8 * abs(n)) * clear;
            else vein = n * clear;
        }
        drops += 1.0;
        uneven = max(uneven + 0.8 * chop + 0.15 * fine, 0.12);
        if (abs(r - 1.0) < 0.03) height = albedoEclipseLimbProfileSoft(dir, fp, seed);
    }
    AlbedoEclipseLimbGlare sum = AlbedoEclipseLimbGlare(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, vec2(1.0, 0.0), -1, 0.0, 0.0, vec2(0.0), dir);
    if (r > 1.0 - ALBEDO_ECLIPSE_LIMB_BEAD_REACH) {
        albedoEclipseLimbBeads(0, vec3(-1.047, 0.070, 1.0), vec3(0.017, 0.055, 0.70), vec3(-2.290, 0.062, 0.62), vec3(-1.500, 0.032, 0.42),
                q, r, dir, rim, drops, motion, time, seed, sum);
        albedoEclipseLimbBeads(4, vec3(-1.290, 0.050, 0.34), vec3(-1.960, 0.060, 0.50), vec3(-2.590, 0.040, 0.36),
                vec3(-0.755, 0.028, 0.44),
                q, r, dir, rim, drops, motion, time, seed, sum);
        albedoEclipseLimbBeads(8, vec3(-0.445, 0.011, 0.14), vec3(-0.140, 0.016, 0.26), vec3(0.175, 0.036, 0.36), vec3(0.600, 0.013, 0.09),
                q, r, dir, rim, drops, motion, time, seed, sum);
        albedoEclipseLimbBeads(12, vec3(1.290, 0.050, 0.24), vec3(1.650, 0.012, 0.05), vec3(3.080, 0.010, 0.07), vec3(2.390, 0.009, 0.04),
                q, r, dir, rim, drops, motion, time, seed, sum);
    }
    if (rim) {
        // a string of small beads between the large ones, dense along the lower and right edge
        float turn = atan(dir.y, dir.x) / (2.0 * ALBEDO_PI) * float(ALBEDO_ECLIPSE_LIMB_STRING), v = r - ALBEDO_ECLIPSE_LIMB_SUN;
        float where = albedoSmooth(-0.55, 0.75, dot(dir, vec2(0.42, -0.90)));
        for (int i = -1; i <= 1; i++) {
            float cell = floor(turn) + float(i);
            vec4 o = albedoEclipseLimbDice(albedoRepeat(int(cell), ALBEDO_ECLIPSE_LIMB_STRING), 3, seed);
            float big = o.x * o.x * o.x, u = (turn - cell - 0.15 - 0.7 * o.y) / float(ALBEDO_ECLIPSE_LIMB_STRING) * 2.0 * ALBEDO_PI;
            float power = (0.04 + 0.75 * big) * albedoSmooth(0.75 - 0.75 * where, 0.95, o.z + 0.2 * where)
                    * (1.0 + 0.22 * albedoEclipseLimbCycle(500.0 + 700.0 * o.w, o.y, motion, time));
            float size = 0.0035 + 0.0060 * big, beside = max(abs(u) - 0.012 * o.w * o.x, 0.0);
            float x2 = (beside * beside + v * v) / (size * size + 0.2 * fp * fp);
            sum.glow += power * 11.0 / ((1.0 + x2) * (1.0 + 0.25 * x2)) * (1.0 - albedoSmooth(0.03, 0.06, abs(v)));
            sum.bed = max(sum.bed, min(4.0 * power, 1.0) * albedoGauss(u / (0.014 + 0.012 * o.w)));
            sum.valley += 0.006 * min(5.0 * power, 1.0) * albedoGauss(u / (0.006 + 0.010 * o.w));
        }
    }
    if (sum.star >= 0) {
        rays = 10.0 * sum.starPower * albedoEclipseLimbRays(sum.starAt, sum.starOut, sum.starSize, fp, motion, time,
                seed + ALBEDO_ECLIPSE_LIMB_RAY_SEED + 10 * sum.star);
    }
    float lead = sum.best - sum.second - 0.001;
    if (lead > 0.0) fringe = 2.0 * rich * lead * albedoEclipseLimbFringe(sum.fanAt, dir, sum.lane, fp, seed + 33);
    height *= 1.0 - 0.9 * sum.bed;
    edge += height - sum.valley;
    float cover = clamp((edge - r) / fp + 0.5, 0.0, 1.0);
    float sun = max(clamp((ALBEDO_ECLIPSE_LIMB_SUN - r) / fp + 0.5, 0.0, 1.0) - cover, 0.0) * albedoSmooth(0.0002, 0.0012, sum.valley);
    vec3 warm = gold / max(max(gold.r, gold.g), max(gold.b, 1e-3));
    vec3 slope = vec3(0.0), face = vec3(0.0);
    if (cover > 0.0) face = albedoEclipseLimbFace(q, fp, detail, seed, slope);
    // the beads light the ground around them at a grazing angle
    float glow = sum.glow * mix(1.0, clamp(1.0 + 1.2 * dot(slope.xy, sum.fanAt) / max(length(sum.fanAt), 1e-4), 0.35, 1.9), cover);
    float burn = 5.0 + 28.0 * albedoSmooth(0.0, 0.005, ALBEDO_ECLIPSE_LIMB_SUN - r);
    vec3 light = -log(1.0 - 0.9999 * sun * (1.0 - exp(-burn * ALBEDO_ECLIPSE_LIMB_HOT)))
            + (glow + fringe + rays.x - rays.y) * warm + rays.y * warm * ALBEDO_ECLIPSE_LIMB_EMBER;
    float v = r - 1.0, veil = 0.0;
    vec3 fire = vec3(0.0);
    if (abs(v) < 0.08) {
        float side = 0.35 + 0.65 * albedoSmooth(-0.7, 0.8, dot(dir, vec2(0.42, -0.9)));
        // a low shell of fire around the sun: the mountains hide it, the valleys and plains let it through
        float high = ALBEDO_ECLIPSE_LIMB_RIM * side * uneven * max(1.0 + 1.2 * rich * spike, 0.2), wide = max(high, 0.45 * fp);
        vec3 tint = mix(ALBEDO_ECLIPSE_LIMB_ROSE, warm, 0.25 + 0.6 * side * min(uneven, 1.0));
        float shell = high / wide * exp(-max(v, 0.0) / wide) * (1.0 - albedoSmooth(0.045, 0.08, v));
        veil = 1.0 - exp(-2.2 * shell);
        float flow = (0.7 + 5.0 * shell * shell) * max(1.0 + 1.1 * vein + 0.4 * chop, 0.2);
        fire = veil * flow * mix(ALBEDO_ECLIPSE_LIMB_ROSE, tint, min(1.3 * shell, 1.0));
        // light that spills over the edge
        float spill = exp(-max(edge - r, 0.0) / max(0.0012, 0.5 * fp)) * exp(-max(height, 0.0) / 0.0035);
        light += cover * spill * min(0.0012 / fp, 1.0) * (0.35 * silver + 1.6 * side * uneven * tint);
        light += side * side * uneven * (0.20 * exp(-abs(v) / 0.008) + 0.10 * exp(-abs(v) / 0.022)) * warm * ALBEDO_ECLIPSE_LIMB_EMBER;
    }
    if (v > -0.02 && v < ALBEDO_ECLIPSE_LIMB_PLASMA_REACH && cover < 1.0) {
        vec4 b = vec4(0.0);
        vec2 e = -dir;
        int which = 0;
        for (int i = 0; i < ALBEDO_ECLIPSE_LIMB_PROMINENCES; i++) {
            vec4 c = albedoEclipseLimbProminence(i);
            vec2 to = vec2(cos(c.x), sin(c.x));
            if (dot(dir, to) > dot(dir, e)) {
                b = c;
                e = to;
                which = i;
            }
        }
        float u = r * (dir.y * e.x - dir.x * e.y);
        if (dot(dir, e) > 0.9 && abs(u) < 0.24) {
            vec2 plasma = albedoEclipseLimbPlume(u, max(v, 0.0), b, fp, motion, time, seed + 60 + 100 * which);
            float thick = 0.99 * (1.0 - exp(-8.0 * plasma.x));
            vec3 tint = mix(ALBEDO_ECLIPSE_LIMB_ROSE, ALBEDO_ECLIPSE_LIMB_FLAME, plasma.y);
            fire = fire * (1.0 - thick) + thick * (0.45 + 1.1 * plasma.x) * tint;
            veil += (1.0 - veil) * thick;
        }
    }
    // the edge counts after the shoulder of the film, or the bright corona behind it would turn it into stairs
    float hide = 1.0 + log(1.0 - (1.0 - exp(-ALBEDO_ECLIPSE_LIMB_BEHIND)) * (1.0 - cover)) / ALBEDO_ECLIPSE_LIMB_BEHIND;
    light += cover * face + (1.0 - hide) * fire;
    return vec4(light, hide + (1.0 - hide) * veil);
}

const vec2 ALBEDO_ECLIPSE_PHASES_ROW = vec2(0.93969, 0.34202);
const float ALBEDO_ECLIPSE_PHASES_SUN = 0.93;
const float ALBEDO_ECLIPSE_PHASES_WIDE = 2.3;
const float ALBEDO_ECLIPSE_PHASES_FIRST = 1.32;
const vec3 ALBEDO_ECLIPSE_PHASES_FILTER = vec3(1.10, 0.74, 1.15);
const vec2 ALBEDO_ECLIPSE_PHASES_PEACH = vec2(0.79, 0.34);
const vec3 ALBEDO_ECLIPSE_PHASES_DARKENING = vec3(0.52, 0.78, 0.95);
const vec3 ALBEDO_ECLIPSE_PHASES_SHADOW = vec3(0.82, 1.0, 1.25);
const vec3 ALBEDO_ECLIPSE_PHASES_ROSE = vec3(1.0, 0.085, 0.11);
const vec3 ALBEDO_ECLIPSE_PHASES_HALO = vec3(0.38, 0.66, 1.05);
const vec3 ALBEDO_ECLIPSE_PHASES_EMBER = vec3(2.9, 3.0, 2.4);
const vec3 ALBEDO_ECLIPSE_PHASES_DARK = vec3(0.0016, 0.0022, 0.0034);
const float ALBEDO_ECLIPSE_PHASES_LIMB = 2.6;
// How much the dark moons hide: the three inner ones, the next, the two outer ones.
const vec3 ALBEDO_ECLIPSE_PHASES_COVER = vec3(0.52, 0.60, 0.66);
const float ALBEDO_ECLIPSE_PHASES_GRANULE = 0.0125;
const float ALBEDO_ECLIPSE_PHASES_CORE = 7.0;

// Distance of a moon from the middle of the row.
float albedoEclipsePhasesAlong(int k) {
    return ALBEDO_ECLIPSE_PHASES_FIRST + (0.6 + 0.0352 * float(k)) * float(k);
}

// x: widest part of the crescent, y: tilt of the lit side from level, z: exposure of the bloom.
vec3 albedoEclipsePhasesShape(int k, float side) {
    float lean = side < 0.0 ? 0.0 : 0.17;
    if (k == 0) return vec3(0.0150, 0.42 + lean, 1.0);
    if (k == 1) return vec3(0.0330, 0.36 + lean, 1.35);
    if (k == 2) return vec3(0.0480, 0.26 + lean, 0.75);
    if (k == 3) return vec3(0.0700, 0.10 + 1.3 * lean, 0.05);
    if (k == 4) return vec3(0.1550, 0.04 + 1.2 * lean, 0.0);
    return vec3(0.2450, lean, 0.0);
}

// Three values in 0..1 from one hash.
vec3 albedoEclipsePhasesDice(ivec3 cell, int seed) {
    uint h = albedoHash(cell, seed);
    return vec3(float(h >> 22u), float((h >> 12u) & 1023u), float((h >> 2u) & 1023u)) / 1024.0;
}

// Width of a crescent in the direction dir, x: to the middle of its arc.
float albedoEclipsePhasesWidth(vec2 dir, float offset) {
    dir *= offset;
    return ALBEDO_ECLIPSE_PHASES_SUN + dir.x - sqrt(1.0 - dir.y * dir.y);
}

// Light that an arc of radius sun and half length arc, as thick as a crescent, throws on a point: the exact integral of
// thickness / (distance^2 + a^2), over the widest thickness, for the three squares a2. tip: cosine of arc.
vec3 albedoEclipsePhasesGlare(float r, float th, vec2 dir, float arc, float tip, vec3 a2) {
    r = max(r, 0.04);
    float swing = 2.0 * r * ALBEDO_ECLIPSE_PHASES_SUN, s = sqrt(1.0 - tip * tip);
    vec3 mean = r * r + ALBEDO_ECLIPSE_PHASES_SUN * ALBEDO_ECLIPSE_PHASES_SUN + a2, root = sqrt((mean - swing) * (mean + swing));
    vec3 whole = 2.0 / root * atan(root * s, mean * tip - swing * dir.x);
    vec3 even = mean * whole - 2.0 * arc;
    vec3 odd = log((mean - swing * cos(arc - th)) / (mean - swing * cos(arc + th)));
    return max((dir.x * even - dir.y * odd) / swing - tip * whole, 0.0) / (1.0 - tip);
}

float albedoEclipsePhasesGranules(vec2 g, float turns, int seed) {
    vec2 base = floor(g), f = g - base;
    float d1 = 9.0, d2 = 9.0, tone = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec3 h = albedoEclipsePhasesDice(ivec3(int(base.x) + i, int(base.y) + j, 0), seed);
            float a = 2.0 * ALBEDO_PI * (h.z + fract(turns * (1.0 + floor(h.x * 3.0))));
            vec2 d = vec2(float(i) + 0.08 + 0.84 * h.x + 0.16 * cos(a), float(j) + 0.08 + 0.84 * h.y + 0.16 * sin(a)) - f;
            float dd = dot(d, d);
            if (dd < d1) {
                d2 = d1;
                d1 = dd;
                tone = h.z;
            } else if (dd < d2) d2 = dd;
        }
    }
    float near = sqrt(d1);
    return albedoSmooth(-0.16, 0.60, sqrt(d2) - near) * (0.60 + 0.80 * tone) * (1.25 - 0.95 * near) - 0.46;
}

// The two spot groups of a filtered sun. x: angle from the middle of the arc, y: place between the inner and the outer edge,
// z: size, w: how the filament of the sun lies, or the place of that filament.
vec4 albedoEclipsePhasesGroup(int k, float side, int i) {
    if (k == 5 && side < 0.0) return i == 0 ? vec4(-0.42, 0.40, 1.25, 0.50) : vec4(0.27, 0.74, 0.80, 0.62);
    if (k == 5) return i == 0 ? vec4(-0.10, 0.34, 1.00, -0.45) : vec4(-0.66, 0.60, 0.70, 0.48);
    if (k == 4 && side < 0.0) return i == 0 ? vec4(0.16, 0.45, 0.95, 0.20) : vec4(-0.70, 0.50, 0.50, -0.30);
    if (k == 4) return i == 0 ? vec4(0.42, 0.44, 1.05, 0.30) : vec4(-0.44, 0.60, 0.55, -0.05);
    if (side < 0.0) return i == 0 ? vec4(0.38, 0.50, 0.62, 0.10) : vec4(-0.50, 0.45, 0.35, -0.20);
    return i == 0 ? vec4(-0.20, 0.48, 0.70, -0.08) : vec4(0.52, 0.50, 0.35, 0.22);
}

// A sunspot group around p = 0. x: penumbra with its threads, y: umbra.
vec2 albedoEclipsePhasesSpots(vec2 p, float soft, int seed) {
    vec2 slope = vec2(0.0), dark = vec2(0.0);
    float big = 0.0;
    for (int o = 0; o < 6; o++) {
        float many = o < 2 ? 40.0 : o < 4 ? 93.0 : 210.0;
        float clear = 1.0 - albedoSmooth(0.2, 0.5, soft * many);
        if (clear <= 0.0) break;
        float n = (o < 2 ? 0.34 : 0.20) / many * clear * albedoNoise(vec3(p * many, 0.7 + float(o)), seed + 3);
        if (o == 0 || o == 2 || o == 4) p.x += n;
        else p.y += n;
    }
    for (int i = 0; i < 11; i++) {
        vec3 h = albedoEclipsePhasesDice(ivec3(i, 5, 9), seed);
        vec2 c = i < 3 ? vec2(-0.062 + 0.042 * h.x, 0.042 * (h.y - 0.5)) : vec2(-0.02 + 0.13 * h.x, 0.075 * (h.y + 0.25 * h.x - 0.625));
        float rad = i == 0 ? 0.031 : i < 3 ? 0.013 + 0.011 * h.z : i == 3 ? 0.019 : 0.003 + 0.008 * h.z * h.z, wide = max(rad, soft);
        vec2 d = p - c;
        float keep = rad / wide, e = exp(-dot(d, d) / (wide * wide)) * keep * keep, core = i < 4 ? 0.50 : 0.95;
        slope -= d * (e / wide);
        dark.x += e;
        if (i < 4) big += e;
        dark.y += keep * keep * exp(-dot(d, d) / (core * core * wide * wide));
    }
    if (dark.x < 0.02) return vec2(0.0);
    vec2 way = slope / max(length(slope), 1e-5);
    float e = 0.05 + 6.0 * soft, thread = 0.0;
    for (int o = 0; o < 2; o++) {
        float many = o == 0 ? 10.0 : 23.0, clear = 1.0 - albedoSmooth(0.2, 0.5, soft * 28.0 * many);
        if (clear > 0.0) thread += clear * (o == 0 ? 1.0 : 0.7) * albedoNoise(vec3(way * many, 1.5 * dark.x), seed + 5 + o);
    }
    thread *= (1.0 - albedoSmooth(0.30, 0.75, dark.y)) * big / dark.x;
    float rim = 0.36 + 0.22 * thread;
    return vec2(albedoSmooth(rim - e, rim + e, dark.x) * (0.72 + 0.36 * albedoSmooth(0.3, 1.0, dark.x) + 1.3 * thread),
            albedoSmooth(0.38 - e, 0.52 + e, dark.y + 0.20 * thread));
}

// A dark band of cool gas that hangs over the surface, seen from above: threads that run along it at a slant.
float albedoEclipsePhasesFilament(vec2 g, vec2 at, float a, float size, float soft, int seed) {
    vec2 d = g - at;
    d = vec2(d.x * cos(a) + d.y * sin(a), d.y * cos(a) - d.x * sin(a));
    float t = abs(d.x) / size;
    d.y += 1.1 * (d.x * d.x - 0.4 * size * size) / size * (a > 0.0 ? 0.12 : -0.12);
    if (t > 1.0 || abs(d.y) > 0.09) return 0.0;
    float thin = 0.0, thread = 0.0;
    for (int o = 0; o < 4; o++) {
        float many = o == 0 ? 6.0 : o == 1 ? 17.0 : o == 2 ? 130.0 : 330.0;
        float clear = o < 2 ? 1.0 : 1.0 - albedoSmooth(0.2, 0.5, soft * many);
        if (clear <= 0.0) break;
        vec3 at = o < 2 ? vec3(d.x * many, 0.5, 2.0 * float(o)) : vec3((0.16 * d.x + 0.03 * d.y) * many, d.y * many, 0.5);
        float n = albedoNoise(at, seed + o);
        if (o == 0) d.y += 0.030 * n;
        else if (o == 1) thin = n;
        else thread += n * clear * (o == 2 ? 1.0 : 0.7);
    }
    thin = 0.017 * sqrt(1.0 - t * t) * clamp(0.95 + 1.3 * thin, 0.5, 1.6);
    float wide = max(thin, 0.7 * soft), x = d.y / wide;
    return thin / wide * exp(-x * x * max(1.0 + 1.1 * thread, 0.3)) * clamp(0.85 + 0.9 * thread, 0.0, 1.0) * (1.0 - t * t);
}

// Color of the filtered sun. r: distance from its middle, th: angle from the middle of the arc, offset: from the moon to the sun.
vec3 albedoEclipsePhasesSurface(int k, float side, float r, float th, float offset, float fp, float detail, float motion,
        float time, int seed) {
    r = min(r, 0.99995);
    float mu = sqrt(1.0 - r * r), slant = fp / max(mu, 0.12), edge = 1.0 - mu;
    // the last term is the steep fall in the last hundredth before the edge
    vec3 c = (1.0 - ALBEDO_ECLIPSE_PHASES_DARKENING * edge) / (1.0 - ALBEDO_ECLIPSE_PHASES_DARKENING * 0.4)
            * (1.0 - 0.30 * exp(-mu / 0.13));
    vec2 g = vec2(0.9 * th, asin(r));
    vec3 n = vec3(r * cos(th), r * sin(th), mu + 3.0 + 1.9 * float(k) * side);
    float turns = albedoTurns(90.0, motion, time), drift = 2.0 * ALBEDO_PI * fract(albedoTurns(14.0, motion, time));
    float belt = 0.0, mottle = 0.0, lace = 0.0, prev = 0.7, shade = 0.0, many = 3.4;
    for (int o = 0; o < 9; o++) {
        // belts of activity, then the mottle, then the bright lace of the faculae
        float clear = 1.0 - albedoSmooth(0.2, 0.5, many * (o < 2 ? 0.5 : 1.0) * slant);
        if (clear <= 0.0) break;
        float v = clear * albedoNoise(n * many + (o < 5 ? 0.0 : 0.8 * mottle), seed + 40 + o);
        if (o < 2) belt += v * (o == 0 ? 0.9 : 0.45);
        else if (o < 5) mottle += v * (o == 2 ? 0.9 : o == 3 ? 0.45 : 0.22);
        else {
            v = max(clear - 4.2 * abs(v), 0.0);
            v *= v * prev;
            lace += v * (o == 5 ? 0.55 : 1.0);
            prev = 0.12 + 1.1 * v;
        }
        many *= o == 1 ? 1.9 : o == 4 ? 0.28 : 2.07;
    }
    float blur = fp / (ALBEDO_ECLIPSE_PHASES_GRANULE * max(mu, 0.02));
    if (blur < 0.5) {
        vec2 at = g / ALBEDO_ECLIPSE_PHASES_GRANULE + 1.6 * vec2(cos(drift), sin(drift)), m = at;
        for (int o = 0; o < 4; o++) {
            float w = albedoNoise(vec3((o < 2 ? 0.43 * m : 1.9 * at), 1.5 + 3.0 * float(o)), seed + 45 + o) * (o < 2 ? 0.7 : 0.22);
            if (o == 0 || o == 2) at.x += w;
            else at.y += w;
        }
        shade += 0.42 * (1.0 - albedoSmooth(0.2, 0.5, blur)) * albedoEclipsePhasesGranules(at, turns, seed + 43) * (1.0 + 0.8 * mottle);
    }
    vec2 dark = vec2(0.0);
    float plage = 0.0, tilt = 0.0, place = 0.0;
    for (int i = 0; i < 2; i++) {
        vec4 at = albedoEclipsePhasesGroup(k, side, i);
        int key = seed + 60 + 40 * k + 10 * i + (side < 0.0 ? 0 : 5);
        vec2 g0 = vec2(0.9 * at.x,
                asin(1.0 - (1.0 - at.y) * albedoEclipsePhasesWidth(vec2(cos(at.x), sin(at.x)), offset) / ALBEDO_ECLIPSE_PHASES_SUN));
        vec2 d = (g - g0) / at.z;
        plage += min(at.z, 1.0) * exp(-dot(d, d) / 0.016);
        if (dot(d, d) < 0.03) dark = max(dark, albedoEclipsePhasesSpots(d, 0.8 * slant / at.z, key));
        if (i == 0) tilt = at.w;
        else place = at.w;
    }
    vec2 g1 = vec2(0.9 * place,
            asin(1.0 - 0.55 * albedoEclipsePhasesWidth(vec2(cos(place), sin(place)), offset) / ALBEDO_ECLIPSE_PHASES_SUN));
    float hair = albedoEclipsePhasesFilament(g, g1, tilt, 0.12, slant, seed + 90 + 7 * k + (side < 0.0 ? 0 : 3));
    float lively = clamp(1.3 * plage + 1.6 * max(belt - 0.05, 0.0), 0.0, 1.4);
    shade += 0.19 * mottle + 0.36 * belt + lace * (0.10 + lively * (0.35 + 1.5 * edge * edge))
            + 0.45 * plage * edge * albedoSmooth(-0.1, 0.6, mottle);
    shade *= 1.0 - 0.85 * min(dark.x, 1.0);
    float shadow = (1.0 - 0.46 * dark.x) * (1.0 - 0.72 * dark.y) * (1.0 - 0.50 * hair);
    c *= max(1.0 + detail * shade, 0.1);
    return c * exp(log(max(shadow, 0.05)) * detail * 1.25 * ALBEDO_ECLIPSE_PHASES_SHADOW);
}

// Diffraction star of the diamond at d from the bead: a few hair-fine rays of uneven length.
float albedoEclipsePhasesStar(vec2 d, float fp, float spin, int seed) {
    float r2 = dot(d, d), sum = 0.0;
    if (r2 > 0.64) return 0.0;
    for (int i = 0; i < 7; i++) {
        vec3 h = albedoEclipsePhasesDice(ivec3(i, 2, 7), seed);
        float a = (float(i) + 0.7 * h.x) * ALBEDO_PI / 7.0 + spin;
        vec2 e = vec2(cos(a), sin(a));
        float along = dot(d, e), across = abs(d.x * e.y - d.y * e.x);
        float size = (i % 3 == 0 ? 0.74 : 0.30) * (0.6 + 0.4 * (along > 0.0 ? h.y : h.z));
        float t = abs(along) / size;
        if (t >= 1.0) continue;
        float thin = 0.0012 + 0.0034 * (1.0 - t) * (1.0 - t), wide = max(thin, 0.7 * fp);
        sum += thin / wide * albedoGauss(across / wide) * 1.5 * (1.0 - t) * (1.0 - t) / (1.0 + 9.0 * t);
    }
    return sum;
}

// Rose prominence on the limb of the sun, u along the limb and up above it: a sheaf of thin curved threads in a faint veil.
float albedoEclipsePhasesFlame(float u, float up, float tall, float turns, float fp, int seed) {
    if (up < -0.01 || up > 1.4 * tall || abs(u) > 2.0 * tall) return 0.0;
    float x = up / tall, y = u / tall, blur = 0.7 * fp / tall, sum = 0.0;
    float curl = albedoFbmSoft(vec3(y * 2.6, x * 2.6 - 2.0, 0.4), seed + 5, 3, 2.6 * fp / tall);
    y += 0.05 * curl + 0.05 * sin(2.0 * ALBEDO_PI * (fract(turns) + 0.4 * x)) * x;
    for (int i = 0; i < 11; i++) {
        vec3 h = albedoEclipsePhasesDice(ivec3(i, 4, 1), seed);
        float top = 0.40 + 0.75 * h.x * h.x, foot = (h.y - 0.5) * 0.9, lean = 0.5 * (h.z - 0.3) - 0.9 * foot;
        float thin = 0.03 + 0.07 * h.z * h.z * (1.0 - 0.6 * x), wide = max(thin, blur);
        float path = foot + lean * x + 0.8 * (h.x - 0.4) * x * x;
        float knot = 0.75 + 0.5 * sin(2.0 * ALBEDO_PI * (1.3 * x + h.y - fract(turns * (1.0 + float(i % 3)))));
        sum += knot * thin / wide * albedoGauss((y - path) / wide) * (1.0 - albedoSmooth(0.45 * top, top, x));
    }
    float veil = albedoGauss(y / 0.5) * exp(-max(x, 0.0) / 0.35) * (1.0 - albedoSmooth(0.7, 1.4, x)) * max(0.0, 1.0 + 1.6 * curl);
    return 0.45 * sum + 0.9 * veil;
}

// How uneven the glow of a crescent is in the direction dir. x: a slow swell along the arc, y: the fine rays of the glare, which
// nobody sees where fine is 0. away: distance from the edge of its sun.
vec2 albedoEclipsePhasesRays(vec2 dir, float rs, float away, float turn, float fine, float fp, float at, int seed) {
    vec2 sum = vec2(0.0), slow = vec2(cos(turn), sin(turn));
    for (int o = 0; o < 4; o++) {
        float many = o == 0 ? ALBEDO_GALAXY_LOOP : o == 1 ? 13.0 : o == 2 ? 41.0 : 118.0;
        float clear = o == 0 ? 1.0 : 1.0 - albedoSmooth(0.2, 0.5, many * fp / max(rs, 0.05));
        if (clear <= 0.0 || (o > 0 && fine <= 0.0)) break;
        float n = clear * albedoNoise(vec3((o == 0 ? slow : dir) * many, at + (o == 0 ? 0.0 : 5.0 * away)), seed + o);
        // the finer ones come in tufts
        if (o == 0) sum.x = n;
        else sum.y += o == 1 ? n : n * clamp(0.35 + 2.4 * sum.y, 0.1, 1.6);
    }
    return sum;
}

// Light of the lit part of one crescent. rm, rs: distance from the center of the moon and of the sun.
vec4 albedoEclipsePhasesBody(int k, float side, float rm, float rs, float th, float offset, float relief, float fp, float detail,
        float motion, float time, int seed, vec3 silver, vec3 gold) {
    float hot = k < 3 ? 1.0 : 0.0;
    float wave = 2.0 * ALBEDO_PI * fract(albedoTurns(170.0, motion, time)) + 9.0 * side * th + 3.1 * float(k) + 2.0 * sin(5.0 * th);
    float shimmer = hot * 0.0004 * detail * sin(wave);
    float outer = ALBEDO_ECLIPSE_PHASES_SUN + shimmer - rs, inner = rm - 1.0 - relief;
    float body = max(0.0, clamp(0.5 + outer / fp, 0.0, 1.0) + clamp(0.5 + inner / fp, 0.0, 1.0) - 1.0);
    if (body <= 0.0) return vec4(0.0);
    if (k < 3) {
        float deep = albedoSmooth(0.0, 0.0065, min(outer, inner));
        vec3 c = mix(gold * ALBEDO_ECLIPSE_PHASES_EMBER, silver * ALBEDO_ECLIPSE_PHASES_CORE, 0.35 + 0.65 * deep);
        // the share of the pixel counts after the shoulder of the film, or the edge would turn into stairs
        return vec4(-log(1.0 - (1.0 - exp(-c)) * body), body);
    }
    float pale = k == 5 ? 0.0 : k == 4 ? 0.35 : 0.8;
    vec3 peach = gold * ALBEDO_ECLIPSE_PHASES_PEACH.x + silver * ALBEDO_ECLIPSE_PHASES_PEACH.y;
    vec3 tone = mix(gold * ALBEDO_ECLIPSE_PHASES_FILTER, peach, pale);
    vec3 c = tone * albedoEclipsePhasesSurface(k, side, rs / ALBEDO_ECLIPSE_PHASES_SUN, th, offset, fp / ALBEDO_ECLIPSE_PHASES_SUN, detail,
            motion, time, seed);
    return vec4(-log(1.0 - min(c, 0.985) * body), body);
}

// rgb: light. a: how much the dark moons of the row cover the corona and the sky behind them.
vec4 albedoEclipsePhases(vec2 q, float fp, float detail, float motion, float time, int seed, vec3 silver, vec3 gold) {
    vec4 sum = vec4(0.0);
    float along = dot(q, ALBEDO_ECLIPSE_PHASES_ROW), off = abs(dot(q, vec2(-ALBEDO_ECLIPSE_PHASES_ROW.y, ALBEDO_ECLIPSE_PHASES_ROW.x)));
    // the two outer moons have no glow around them
    float dark = 1.28 + 2.0 * fp;
    if (off > ALBEDO_ECLIPSE_PHASES_WIDE || abs(along) > 5.2 + dark) return sum;
    float mid = length(q), here = along < 0.0 ? -1.0 : 1.0;
    float inner = length(q - here * ALBEDO_ECLIPSE_PHASES_FIRST * ALBEDO_ECLIPSE_PHASES_ROW) - 1.0;
    int bodyK = -1;
    vec4 bodyAt = vec4(0.0);
    vec2 flame = vec2(0.0, 9.0);
    float flameOpen = 0.0, bodyRelief = 0.0;
    for (int i = 0; i < 8; i++) {
        // of the moons on the other side only the two inner ones reach over the middle
        int k = i < 6 ? 5 - i : 7 - i;
        float side = i < 6 ? here : -here;
        vec2 p = q - side * albedoEclipsePhasesAlong(k) * ALBEDO_ECLIPSE_PHASES_ROW;
        float rm2 = dot(p, p), reach = k > 3 ? dark : ALBEDO_ECLIPSE_PHASES_WIDE;
        if (rm2 > reach * reach) continue;
        vec3 shape = albedoEclipsePhasesShape(k, side);
        float rm = sqrt(rm2), offset = 1.0 - ALBEDO_ECLIPSE_PHASES_SUN + shape.x;
        vec2 lit = vec2(side * cos(shape.y), sin(shape.y));
        vec2 ps = p - lit * offset, dir = vec2(dot(lit, ps), lit.x * ps.y - lit.y * ps.x);
        float rs = length(ps), th = atan(dir.y, dir.x);
        dir /= max(rs, 1e-6);
        float relief = 0.0, close = 1.0 - albedoSmooth(0.018, 0.045, abs(rm - 1.0));
        if (close > 0.0) relief = albedoEclipseLimbProfileSoft(p / rm, fp, seed);
        if (rm > 0.98 - fp && rs < ALBEDO_ECLIPSE_PHASES_SUN + 0.01 + fp) {
            bodyK = k;
            bodyAt = vec4(rm, rs, th, offset);
            bodyRelief = relief;
        }
        float cover = (k < 3 ? ALBEDO_ECLIPSE_PHASES_COVER.x : k == 3 ? ALBEDO_ECLIPSE_PHASES_COVER.y : ALBEDO_ECLIPSE_PHASES_COVER.z)
                * clamp(0.5 - (rm - 1.0 - relief) / fp, 0.0, 1.0)
                * albedoSmooth(k < 2 ? 2.1 : 1.8, 3.4, mid);
        vec3 light = vec3(0.0);
        if (cover > 0.0) {
            // a plain dark disc: only the heights at its edge catch the glow of the sky
            float graze = close * exp(-abs(rm - 1.0 - relief) / max(0.006, fp)) * clamp(0.5 + 260.0 * relief, 0.0, 2.5);
            light = silver * ALBEDO_ECLIPSE_PHASES_DARK * cover * (1.0 + ALBEDO_ECLIPSE_PHASES_LIMB * graze);
        }
        if (shape.z > 0.0) {
            float sun2 = ALBEDO_ECLIPSE_PHASES_SUN * ALBEDO_ECLIPSE_PHASES_SUN, out1 = rs - ALBEDO_ECLIPSE_PHASES_SUN;
            float tip = (1.0 - sun2 - offset * offset) / (2.0 * ALBEDO_ECLIPSE_PHASES_SUN * offset), arc = acos(tip);
            float edge = 1.0 - rm2 / (reach * reach), glint = 0.0;
            if (k < 3) {
                float at = side * 2.0 * ALBEDO_PI * fract(albedoTurns(120.0, motion, time) + 0.35 + 0.4 * float(k));
                glint = exp((cos(th - at) - 1.0) * 14.0);
            }
            vec3 g = albedoEclipsePhasesGlare(rs, th, dir, arc, tip, vec3(0.026 * 0.026, 0.09 * 0.09, 0.4 * 0.4));
            vec3 warm = silver, cool = silver * ALBEDO_ECLIPSE_PHASES_HALO;
            if (k == 3) warm = cool = gold * ALBEDO_ECLIPSE_PHASES_PEACH.x + silver * ALBEDO_ECLIPSE_PHASES_PEACH.y;
            float wide = albedoEclipsePhasesWidth(dir, offset), gap = max(wide - relief, 0.0), far = max(max(out1, -out1 - gap), 0.0);
            // where a mountain shuts the arc, its glow is gone too; farther out the light of the neighbors fills in
            float seen = mix(1.0, min((gap + 0.0015) / (max(wide, 0.0) + 0.004), 1.3), close * exp(-far / 0.016));
            float fine = detail * albedoSmooth(0.0, 0.03, far) * (1.0 - albedoSmooth(0.05, 0.34, far));
            float turn = th * 5.0 / ALBEDO_GALAXY_LOOP - 2.0 * ALBEDO_PI * fract(albedoTurns(110.0, motion, time));
            vec2 rays = albedoEclipsePhasesRays(ps / max(rs, 0.05), rs, abs(out1), turn, fine, fp,
                    1.7 * float(10 - 2 * k + (side < 0.0 ? 0 : 1)), seed + 27);
            float uneven = max(1.0 + 1.1 * rays.x + (k == 0 ? 0.7 : 1.1) * glint - (k == 0 ? 0.0 : 0.30), 0.2);
            float glare = shape.z * 0.034 * uneven * (g.x - g.y) * seen;
            glare *= exp((k < 3 ? 0.17 : 0.10) * fine * rays.y);
            // the far tail would add up to a fog between the moons
            glare *= glare / ((glare + 0.04) * (1.0 + 0.20 * glare));
            light += edge * edge * (warm * glare + cool * shape.z * 0.005 * (g.y - g.z));
            float skirt = max(0.0050, 0.8 * fp), ember = 0.0030 / skirt * exp(-far / skirt) * min(gap / 0.010, 1.0);
            if (k < 3) light += close * ember * gold * ALBEDO_ECLIPSE_PHASES_EMBER;
            if (k < 2 && rm > 1.0 + relief - fp && rm < 1.9) {
                float above = rm - 1.0 - relief, open = clamp(0.5 + above / fp, 0.0, 1.0) * albedoSmooth(1.5, 2.9, mid);
                if (k == 1) open *= clamp(0.5 + inner / fp, 0.0, 1.0);
                vec3 ring = (0.13 * exp(-above / 0.022) + 0.06 * exp(-above / 0.11) * ALBEDO_ECLIPSE_PHASES_HALO) * (0.6 + 0.4 * dir.x);
                float skin = max(0.006, fp), rose = 0.0066 / skin * exp(-above / skin - max(abs(th) - arc, 0.0) / 0.25);
                light += open * (silver * ring * ((k == 0 ? 1.0 : 0.6) * (1.0 + 2.6 * glint) * (1.0 - albedoSmooth(0.5, 0.9, above)))
                        + ALBEDO_ECLIPSE_PHASES_ROSE * rose);
                if (side == here && above < 0.12) {
                    flame = vec2(atan(p.y, side * p.x), rs - ALBEDO_ECLIPSE_PHASES_SUN);
                    flameOpen = open;
                }
            }
        }
        sum.rgb = sum.rgb * (1.0 - cover) + light;
        sum.a = sum.a + cover - sum.a * cover;
    }
    if (flameOpen > 0.0) {
        int which = flame.x < -0.70 ? 0 : flame.x < -0.355 ? 1 : 2;
        float root = which == 0 ? -0.95 : which == 1 ? -0.46 : -0.27, tall = which == 0 ? 0.075 : which == 1 ? 0.080 : 0.050;
        float u = (flame.x - root) * here, turns = albedoTurns(60.0, motion, time);
        float fire = albedoEclipsePhasesFlame(u, flame.y, tall, turns, fp, seed + 31 + which);
        sum.rgb += 2.1 * flameOpen * fire * ALBEDO_ECLIPSE_PHASES_ROSE;
    }
    float turn = albedoEclipsePhasesShape(0, here).y - 0.1;
    vec2 bead = q - here * ALBEDO_ECLIPSE_PHASES_FIRST * ALBEDO_ECLIPSE_PHASES_ROW - 1.002 * vec2(here * cos(turn), sin(turn));
    float b2 = dot(bead, bead), fade = 1.0 - b2 / 2.25;
    if (fade > 0.0) {
        float breath = 1.0 + 0.06 * sin(2.0 * ALBEDO_PI * fract(albedoTurns(370.0, motion, time)) + 5.0 * here);
        sum.rgb += silver * (breath * (fade * fade * (12.0 * 0.0016 / (b2 + 0.0016) * 0.03 / (sqrt(b2) + 0.03) + 0.06 * 0.03 / (b2 + 0.03))
                + 2.4 * detail * albedoEclipsePhasesStar(bead, fp, 0.2 + 0.4 * here, seed + 37)));
    }
    if (bodyK >= 0) {
        vec4 body = albedoEclipsePhasesBody(bodyK, here, bodyAt.x, bodyAt.y, bodyAt.z, bodyAt.w, bodyRelief, fp, detail, motion,
                time, seed, silver, gold);
        sum = vec4(sum.rgb + body.rgb, sum.a + body.a - sum.a * body.a);
    }
    return sum;
}

const float ALBEDO_ECLIPSE_CORONA_REACH = 4.8;
const float ALBEDO_ECLIPSE_CORONA_TAU = 6.28318530718;
const float ALBEDO_ECLIPSE_CORONA_BEND_SOFT = 0.3;
const int ALBEDO_ECLIPSE_CORONA_ARCADE = 10;
const int ALBEDO_ECLIPSE_CORONA_OCTAVES = 10;
const int ALBEDO_ECLIPSE_CORONA_LOOP = 32;
const float ALBEDO_ECLIPSE_CORONA_PLEATS = 3.4;
const int ALBEDO_ECLIPSE_CORONA_KNOTS = 50;
const float ALBEDO_ECLIPSE_CORONA_KNOT_LONG = 0.30;
const vec2 ALBEDO_ECLIPSE_CORONA_GILD = vec2(0.30, -0.95);
const vec3 ALBEDO_ECLIPSE_CORONA_SHADE = vec3(0.88, 0.93, 1.06);

vec2 albedoEclipseCoronaCorner(int x, int y, int seed) {
    uint h = albedoHash(ivec3(x, y, 0), seed);
    return vec2(float(h >> 21u), float((h >> 10u) & 2047u)) / 1023.5 - 1.0;
}

// Gradient noise that repeats after nx cells across and ALBEDO_ECLIPSE_CORONA_LOOP cells along, so a whole number of loops per hour closes.
// x lies between -nx and nx. x: value, y and z: its slopes across and along.
vec3 albedoEclipseCoronaNoise(float x, float y, int nx, int seed) {
    float ix = floor(x), iy = floor(y), fx = x - ix, fy = y - iy;
    int x0 = int(ix), y0 = int(iy) & (ALBEDO_ECLIPSE_CORONA_LOOP - 1);
    if (x0 < 0) x0 += nx;
    int x1 = x0 + 1 == nx ? 0 : x0 + 1, y1 = (y0 + 1) & (ALBEDO_ECLIPSE_CORONA_LOOP - 1);
    float ux = fx * fx * fx * (fx * (fx * 6.0 - 15.0) + 10.0), uy = fy * fy * fy * (fy * (fy * 6.0 - 15.0) + 10.0);
    vec2 g00 = albedoEclipseCoronaCorner(x0, y0, seed), g10 = albedoEclipseCoronaCorner(x1, y0, seed);
    vec2 g01 = albedoEclipseCoronaCorner(x0, y1, seed), g11 = albedoEclipseCoronaCorner(x1, y1, seed);
    float a = dot(g00, vec2(fx, fy)), b = dot(g10, vec2(fx - 1.0, fy));
    float c = dot(g01, vec2(fx, fy - 1.0)), d = dot(g11, vec2(fx - 1.0, fy - 1.0));
    vec3 low = mix(vec3(a, g00), vec3(b, g10), ux), high = mix(vec3(c, g01), vec3(d, g11), ux);
    float dx = 30.0 * fx * fx * (fx - 1.0) * (fx - 1.0) * mix(b - a, d - c, uy);
    float dy = 30.0 * fy * fy * (fy - 1.0) * (fy - 1.0) * (high.x - low.x);
    return 1.25 * (mix(low, high, uy) + vec3(0.0, dx, dy));
}

// Zero for seed 1, so that seed 1 keeps the hand-made composition.
vec4 albedoEclipseCoronaJitter(int seed, int slot) {
    uint a = albedoHash(ivec3(slot, 5, 0), seed + 1301), b = albedoHash(ivec3(slot, 5, 0), 1302);
    return vec4(float(a >> 24u) - float(b >> 24u), float((a >> 16u) & 255u) - float((b >> 16u) & 255u),
            float((a >> 8u) & 255u) - float((b >> 8u) & 255u), float(a & 255u) - float(b & 255u)) / 256.0;
}

// x: foot angle, y: half width, z: bend, w: convergence. Sheet 0: short straight rays all around; the last ones: arcades of closed loops.
vec4 albedoEclipseCoronaPlace(int s) {
    if (s == 0) return vec4(0.35, 9.0, 0.10, 0.0);
    if (s == 1) return vec4(0.62, 0.85, 0.60, 0.50);
    if (s == 2) return vec4(2.62, 0.42, 0.85, 0.10);
    if (s == 3) return vec4(3.30, 0.75, 0.90, 0.30);
    if (s == 4) return vec4(2.92, 0.30, 1.40, 0.12);
    if (s == 5) return vec4(3.52, 0.34, 1.00, 0.15);
    if (s == 6) return vec4(3.92, 0.15, 0.80, 0.40);
    if (s == 7) return vec4(0.27, 0.50, 0.84, 0.38);
    if (s == 8) return vec4(0.76, 0.30, 0.35, 0.20);
    if (s == 9) return vec4(1.27, 0.46, 0.16, 0.12);
    if (s == 10) return vec4(2.02, 0.21, 0.05, 1.2);
    if (s == 11) return vec4(5.62, 0.17, -0.08, 1.2);
    if (s == 12) return vec4(0.02, 0.15, 0.10, 1.2);
    return vec4(4.36, 0.13, 0.10, 1.2);
}

// x: reach (arcades: height over half width), y: gain, z: warmth, w: curl at the far end.
vec4 albedoEclipseCoronaLook(int s) {
    if (s == 0) return vec4(1.0, 0.0, 0.05, 0.0);
    if (s == 1) return vec4(1.5, 0.40, 0.12, 0.0);
    if (s == 2) return vec4(3.4, 0.20, 0.12, 0.0);
    if (s == 3) return vec4(1.3, 0.55, 0.05, 0.0);
    if (s == 4) return vec4(4.0, 0.78, 0.10, 0.06);
    if (s == 5) return vec4(2.8, 0.68, 0.10, 0.0);
    if (s == 6) return vec4(1.0, 0.70, 0.10, 0.9);
    if (s == 7) return vec4(4.4, 0.84, 0.14, -0.035);
    if (s == 8) return vec4(1.8, 0.45, 0.10, 0.0);
    if (s == 9) return vec4(3.9, 0.84, 0.05, 0.0);
    return vec4(1.6, 0.75, 0.10, 0.0);
}

// The octaves of the finest threads, k of albedoEclipseCoronaWave.
vec3 albedoEclipseCoronaOctave(int o) {
    if (o == 6) return vec3(410.0, 1.8, 15.0);
    if (o == 7) return vec3(830.0, 2.2, 17.0);
    if (o == 8) return vec3(1477.0, 3.2, 20.0);
    return vec3(3079.0, 3.6, 22.0);
}

// One octave of the lines. k.x: cells around the limb, k.y: cells per unit of log radius, k.z: loops per hour.
// x: value, y and z: its slopes across and along, w: how much of it the footprint leaves.
vec4 albedoEclipseCoronaWave(vec3 k, float foot, float x, float lane, float line, float motion, float time, int seed) {
    float clear = 1.0 - albedoSmooth(0.25, 0.6, line * k.x), cells = k.x / ALBEDO_ECLIPSE_CORONA_TAU;
    if (clear <= 0.0) return vec4(0.0);
    vec3 n = albedoEclipseCoronaNoise(foot * cells,
            k.y * x + lane - float(ALBEDO_ECLIPSE_CORONA_LOOP) * fract(albedoTurns(k.z, motion, time)),
            int(k.x), seed);
    return clear * vec4(n.x, n.y * cells, n.z, 1.0);
}

// Thin bright lines where the noise crosses zero, in place of an even wave.
float albedoEclipseCoronaThread(vec4 wave, float width) {
    return (exp(-6.0 * sqrt(wave.x * wave.x + width * width)) - 0.36) * wave.w;
}

// Place and look of a sheet for this seed, with place.x as the angle from the sheet to this point. Returns the squeeze of the angles.
float albedoEclipseCoronaSheet(int s, int seed, float theta, float x, float bend, out vec4 place, out vec4 look) {
    vec4 jitter = albedoEclipseCoronaJitter(seed, s);
    place = albedoEclipseCoronaPlace(s);
    look = albedoEclipseCoronaLook(s);
    place.yz *= 1.0 + vec2(0.35, 0.3) * jitter.yz;
    float d = theta - place.x - 0.14 * jitter.x - place.z * bend - look.w * x * x * x * x;
    place.x = d - ALBEDO_ECLIPSE_CORONA_TAU * floor(d / ALBEDO_ECLIPSE_CORONA_TAU + 0.5);
    look.x *= 1.0 + 0.3 * jitter.w;
    if (s == 0) {
        float up = 0.5 + 0.5 * cos(place.x - 1.85), down = 0.5 + 0.5 * cos(place.x - 4.60);
        look.x = 0.4 + 1.5 * up * up * up + 1.1 * down * down * down;
    }
    return exp(place.w * bend);
}

// The bit of the sheet if it can reach this point, else 0.
int albedoEclipseCoronaBit(int s, int seed, float theta, float x, float bend, float rr) {
    vec4 place, look;
    float foot = albedoEclipseCoronaSheet(s, seed, theta, x, bend, place, look) * place.x;
    return abs(foot) > (s < ALBEDO_ECLIPSE_CORONA_ARCADE ? 1.5 : 1.0) * place.y || rr > 1.0 + 1.8 * look.x ? 0 : 1 << s;
}

// tall: how much longer the footprint is along the radius than across it.
vec3 albedoEclipseCorona(vec2 q, float fp, float tall, float detail, float motion, float time, int seed, vec3 silver, vec3 gold) {
    float r = length(q);
    if (r > ALBEDO_ECLIPSE_CORONA_REACH) return vec3(0.0);
    float rr = max(r, 1.0), x0 = log(rr), theta = atan(q.y, q.x);
    // a seed may turn the corona a little or by half a turn, but never lays a plume along the row of phases
    vec4 pose = albedoEclipseCoronaJitter(seed, 90);
    theta -= (pose.x > 0.0 ? 0.32 : 0.10) * pose.x + (abs(pose.y) > 0.3 ? 0.5 * ALBEDO_ECLIPSE_CORONA_TAU : 0.0);
    float soft = x0 + ALBEDO_ECLIPSE_CORONA_BEND_SOFT, bend = x0 * x0 / soft;
    float bendSlope = x0 * (soft + ALBEDO_ECLIPSE_CORONA_BEND_SOFT) / (soft * soft);
    // a little rosier than the gold itself, because dim yellow reads as olive
    vec3 amber = vec3(1.0, 1.0, 0.84) * log(max(gold / max(gold.r, max(gold.g, max(gold.b, 1e-3))), vec3(1e-3)));
    vec3 light = vec3(0.0);
    // written out, because compilers fold the constants of each sheet here and not in a loop
    int sheets = albedoEclipseCoronaBit(0, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(1, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(2, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(3, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(4, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(5, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(6, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(7, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(8, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(9, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(10, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(11, seed, theta, x0, bend, rr)
            + albedoEclipseCoronaBit(12, seed, theta, x0, bend, rr) + albedoEclipseCoronaBit(13, seed, theta, x0, bend, rr);
    // back to front
    for (int s = 0; sheets >> s > 0; s++) {
        if ((sheets >> s & 1) == 0) continue;
        vec4 place, look;
        float squeeze = albedoEclipseCoronaSheet(s, seed, theta, x0, bend, place, look);
        int key = seed * 101 + s * 1009;
        bool rays = s == 0, arcade = s >= ALBEDO_ECLIPSE_CORONA_ARCADE;
        float x = x0, d = place.x, wide = place.y, reach = look.x, foot = d * squeeze, level = 0.0;
        float turn = (place.w * d - place.z) * bendSlope - 4.0 * look.w * x * x * x;
        float line = fp * squeeze / rr * sqrt(1.0 + tall * tall * turn * turn) / ALBEDO_ECLIPSE_CORONA_TAU;
        float phase = albedoUnit(albedoHash(ivec3(s, 9, 0), seed));
        if (arcade) {
            // field lines over a dipole: level is 0 at the middle of the base and 1 on the open lines at the sides
            float u = 0.25 * ALBEDO_ECLIPSE_CORONA_TAU * foot / wide, fall = exp(-0.25 * ALBEDO_ECLIPSE_CORONA_TAU * x / (wide * reach));
            level = 1.0 - cos(u) * fall;
            foot = 2.5 * wide * level;
            line *= 0.625 * ALBEDO_ECLIPSE_CORONA_TAU;
            x = 0.16 * u;
        } else if (rays) {
            foot += 0.006 * x * sin(ALBEDO_ECLIPSE_CORONA_TAU * (fract(albedoTurns(180.0, motion, time)) - 0.8 * x) + 5.0 * d);
        } else {
            // slow transverse waves that run outward along the lines
            float sway = 0.028 * sin(ALBEDO_ECLIPSE_CORONA_TAU * (fract(albedoTurns(140.0, motion, time)) + phase - 0.55 * x + 0.25 * foot))
                    + 0.017 * sin(ALBEDO_ECLIPSE_CORONA_TAU
                            * (fract(albedoTurns(231.0, motion, time)) + 0.37 - phase - 1.1 * x - 0.6 * foot));
            foot += sway * x * squeeze;
        }
        float lane = 1.3 * sin(5.0 * foot + 9.0 * phase) + 0.9 * sin(11.0 * foot + 23.0 * phase) + 16.0;
        float laneSlope = 6.5 * cos(5.0 * foot + 9.0 * phase) + 9.9 * cos(11.0 * foot + 23.0 * phase);
        // the bend levels off, or the far lines would fold back over themselves like marble
        float give = rays ? 0.25 * x : arcade ? 0.25 : 0.55 * x / (0.55 + x), lay = foot, base = line, deep = min(x, 1.0);
        // how the lines are stretched by the bends below: slopes of foot across and along the lines, for the footprint
        vec2 slope = vec2(1.0, 0.0), spread = vec2(base, fp * tall / (rr * ALBEDO_ECLIPSE_CORONA_TAU));
        vec4 wave = albedoEclipseCoronaWave(vec3(15.0, 1.5, 0.0), foot, x, lane, line, motion, time, key);
        float open = wave.x;
        foot += 0.20 * give * open;
        slope += 0.20 * give * (wave.y * slope + wave.z * vec2(laneSlope, 1.5));
        line = max(base, length(slope * spread));
        wave = albedoEclipseCoronaWave(vec3(25.0, 1.0, 7.0), foot, x, lane, line, motion, time, key + 1);
        float broad = wave.x, tilt = 0.35 * (wave.y * slope.x + wave.z * laneSlope);
        wave = albedoEclipseCoronaWave(vec3(41.0, 3.0, 18.0), foot, x, lane, line, motion, time, key + 2);
        float cloud = wave.x;
        tilt += 0.12 * (wave.y * slope.x + wave.z * laneSlope);
        foot += 0.06 * give * cloud;
        slope += 0.06 * give * (wave.y * slope + wave.z * vec2(laneSlope, 3.0));
        line = max(base, length(slope * spread));
        // the finer octaves cannot bring this point back into the sheet
        if (!arcade && !rays && abs((0.6 * lay + 0.4 * foot) / wide + 0.20 * broad + 0.08 * cloud) > 1.0 + 0.2 * deep) continue;
        wave = albedoEclipseCoronaWave(vec3(69.0, 1.5, 10.0), foot, x, lane, line, motion, time, key + 3);
        float strand = wave.x, wisp = 0.6 * albedoEclipseCoronaThread(wave, line * 69.0);
        wave = albedoEclipseCoronaWave(vec3(97.0, 7.0, 38.0), foot, x, lane, line, motion, time, key + 4);
        float puff = wave.x;
        foot += 0.018 * give * puff;
        slope += 0.018 * give * (wave.y * slope + wave.z * vec2(laneSlope, 7.0));
        line = max(base, length(slope * spread));
        wave = albedoEclipseCoronaWave(vec3(190.0, 1.6, 13.0), foot, x, lane, line, motion, time, key + 5);
        float hair = wave.x, fine = rays ? hair : 0.85 * albedoEclipseCoronaThread(wave, line * 190.0);
        float edge = (0.6 * lay + 0.4 * foot) / wide + 0.20 * broad + 0.08 * cloud + (0.04 + 0.10 * deep) * (strand + hair);
        float h = (rr - 1.0) / (reach * max(rays ? 1.0 + 0.7 * strand + 0.5 * hair + 0.6 * broad
                : 1.0 + 0.35 * open + 0.5 * broad + 0.12 * strand + 0.15 * cloud + 0.14 * hair, 0.1));
        float fade = 1.0 - albedoSmooth(rays ? -0.5 : -0.1, 1.0, h), shape = fade * fade * fade;
        if (arcade) {
            shape = albedoSmooth(0.0, 0.25, level) * exp(-3.0 * x0 / (wide * reach))
                    * (1.0 - albedoSmooth(0.5, 0.92, level + 0.12 * strand));
        } else if (!rays) {
            float hemEnd = -0.62 + 0.42 * deep + 6.0 * (line / wide + 0.5 * base * abs(tilt));
            shape = fade * fade * albedoSmooth(-0.98, hemEnd, edge) * (1.0 - albedoSmooth(0.0, 1.0, edge));
        }
        if (shape <= 0.0) continue;
        for (int o = 6; o < ALBEDO_ECLIPSE_CORONA_OCTAVES; o++) {
            vec3 k = albedoEclipseCoronaOctave(o);
            wave = albedoEclipseCoronaWave(k, foot, x, lane, 1.5 * line, motion, time, key + o);
            if (wave.w <= 0.0) break;
            fine += rays && o == 6 ? wave.x : 0.85 * albedoEclipseCoronaThread(wave, line * k.x);
        }
        // where the gas turns across the flow the threads dissolve, else they would show as the grain of wood
        tilt = base * abs(ALBEDO_ECLIPSE_CORONA_PLEATS * (0.45 + 0.55 * slope.x) + tilt);
        slope *= slope;
        fine *= 1.05 * slope.x / (slope.x + 0.35 * slope.y + 0.05);
        // knots of plasma on the lines, a blunt head and a soft tail
        float knotCell = ALBEDO_ECLIPSE_CORONA_TAU / float(ALBEDO_ECLIPSE_CORONA_KNOTS), knot = 0.0;
        float knotX = foot / knotCell, knotY = x / ALBEDO_ECLIPSE_CORONA_KNOT_LONG
                + float(ALBEDO_ECLIPSE_CORONA_LOOP) * (1.0 - fract(albedoTurns(19.0, motion, time))) + 9.0 * phase;
        float column = floor(knotX), row = floor(knotY);
        ivec3 at = ivec3(albedoRepeat(int(column), ALBEDO_ECLIPSE_CORONA_KNOTS), albedoRepeat(int(row), ALBEDO_ECLIPSE_CORONA_LOOP), 2);
        uint spot = albedoHash(at, key);
        if ((spot >> 24u) < 110u) {
            float grain = float((spot >> 16u) & 255u) / 255.0, thin = 0.005 + 0.010 * grain * grain;
            float blur = 0.8 * line * ALBEDO_ECLIPSE_CORONA_TAU;
            float across = (knotX - column - 0.35 - 0.3 * float(spot & 255u) / 255.0) * knotCell;
            float ahead = (knotY - row - 0.6 - 0.2 * float((spot >> 8u) & 255u) / 255.0) * ALBEDO_ECLIPSE_CORONA_KNOT_LONG;
            float wider = sqrt(thin * thin + blur * blur), far = ahead > 0.0 ? 1.6 * wider : 0.012 + 0.02 * grain + 1.6 * wider;
            knot = (0.4 + grain) * thin / wider * exp(1.4 * fine - across * across / (wider * wider) - ahead * ahead / (far * far))
                    * detail * albedoSmooth(0.06, 0.25, x);
        }
        float body, warm, shade = 0.0;
        if (rays) {
            body = shape * exp(1.5 * strand + 2.2 * detail * fine + 1.2 * broad);
            // the beads at the lower right gild the rays above them
            warm = 0.05 + 0.35 * h + 0.60 * albedoSmooth(0.20, 1.0, dot(q, ALBEDO_ECLIPSE_CORONA_GILD) / rr);
        } else if (arcade) {
            body = shape * look.y * exp(1.2 * strand + 1.5 * cloud + 1.3 * puff + 2.8 * detail * fine);
            warm = look.z;
        } else {
            // pleats of the sheet: a hard bright hem on one side, a long soft fall on the other
            float u = ALBEDO_ECLIPSE_CORONA_PLEATS * (0.45 * lay + 0.55 * foot) + 0.35 * broad + 0.12 * cloud + 0.04 * strand
                    + 40.0 + 7.0 * phase;
            float pleat = floor(u), hem = max(0.16, 12.0 * tilt);
            float one = albedoUnit(albedoHash(ivec3(int(pleat), 3, 0), key));
            u -= pleat;
            float smoke = 0.65 * cloud + 0.7 * puff;
            float drape = (0.35 + 0.9 * one) * (1.0 - u) * (0.62 + 0.08 / sqrt(u + 0.03)) * albedoSmooth(0.0, hem, u);
            // pleats squeezed below a pixel blend into their mean
            drape += (0.35 - drape) * albedoSmooth(0.2, 0.6, ALBEDO_ECLIPSE_CORONA_TAU * tilt);
            float silk = 0.30 + 0.75 * albedoSmooth(-0.3, 0.4, open + 0.3 * cloud) + 0.8 * albedoSmooth(0.4, 0.9, h);
            float gap = 0.75 * albedoSmooth(0.08, 0.40, -open - 0.25 * broad + 0.25 * (x - 0.9)) * albedoSmooth(0.1, 0.5, x)
                    * albedoSmooth(-0.8, -0.4, edge);
            float rim = exp(-2.5 * max(edge + 0.9, 0.0));
            // the thinner the gas, the more it falls apart into threads
            float threads = silk * (0.20 * strand + 1.8 * wisp * (1.0 + 1.5 * broad) + 0.20 * hair + 3.0 * detail * fine)
                    * (1.0 + 0.3 * (1.0 - shape));
            body = 1.05 * exp(0.8 * broad + 1.8 * smoke + 0.65 * threads);
            float lit = (0.40 * drape + 0.22 * rim) * exp(0.9 * smoke + 1.0 * threads);
            float share = lit / (lit + body);
            body = (body + lit) * shape * look.y * (1.25 + 0.75 * albedoSmooth(0.2, 1.3, x)) * (1.0 - gap);
            knot *= (1.0 - gap) * (0.5 + drape);
            shade = (1.0 - albedoSmooth(0.15, 0.6, share)) * albedoSmooth(0.05, 0.4, x);
            warm = look.z + 0.62 * albedoSmooth(0.1, 2.0, rr - 1.0) * (0.80 + 0.45 * share) + 0.12 * cloud;
        }
        body += 4.0 * knot * shape * (rays ? 0.5 : look.y);
        warm += 0.08 * min(knot, 1.0);
        // dim gold would read as brown
        warm *= 0.35 + 0.65 * albedoSmooth(0.05, 0.65, body);
        light = light * (1.0 - 0.3 * min(body, 1.0))
                + body * silver * exp(max(warm, 0.0) * amber) * (vec3(1.0) + shade * (ALBEDO_ECLIPSE_CORONA_SHADE - vec3(1.0)));
    }
    light /= 1.0 + 0.16 * light.g;
    float r2 = rr * rr, out2 = 1.0 - albedoSmooth(1.0, ALBEDO_ECLIPSE_CORONA_REACH, r);
    vec3 base = silver * exp(albedoSmooth(-0.2, 1.0, dot(q, ALBEDO_ECLIPSE_CORONA_GILD) / rr) * 0.7 * amber);
    light += base * (0.60 / (r2 * r2 * r2 * r2) + 0.02 * out2 * out2 / r2);
    return light * (1.0 - albedoSmooth(2.4, ALBEDO_ECLIPSE_CORONA_REACH, r));
}

const vec2 ALBEDO_ECLIPSE_AIR_ROW = vec2(0.9613, 0.2756);
const vec2 ALBEDO_ECLIPSE_AIR_PLUMES = vec2(0.62, 0.785);
const vec2 ALBEDO_ECLIPSE_AIR_START = vec2(3.0, 33.0);
const vec2 ALBEDO_ECLIPSE_AIR_WIND = vec2(0.906, 0.423);
const vec2 ALBEDO_ECLIPSE_AIR_LOW_WIND = vec2(0.978, -0.208);
const float ALBEDO_ECLIPSE_AIR_REACH = 9.0;
const float ALBEDO_ECLIPSE_AIR_DRIFT = 36.0;
const float ALBEDO_ECLIPSE_AIR_HIGH = 0.105;
const float ALBEDO_ECLIPSE_AIR_LOW = 0.082;
const float ALBEDO_ECLIPSE_AIR_LINING = 0.24;
const float ALBEDO_ECLIPSE_AIR_AUREOLE = 0.012;
const vec3 ALBEDO_ECLIPSE_AIR_AMBER = vec3(0.14, 0.19, 0.08);
const vec3 ALBEDO_ECLIPSE_AIR_NEAR = vec3(0.54, 0.77, 1.0);
const vec3 ALBEDO_ECLIPSE_AIR_FAR = vec3(0.10, 0.36, 0.72);

// Octave o of the ice cloud high up. Every octave bends the coordinates of the next one, so that the fibres feather and hook
// instead of running straight. The octaves get finer in order, so that the loops can end at the first one that has faded.
// shape: cells along and across the wind, then the rate and start of the depth.
// bend: xy: that bend, z: weight in the cover, w: weight in the fibres.
void albedoEclipseAirIce(int o, float detail, out vec4 shape, out vec4 bend) {
    if (o == 0) {
        shape = vec4(0.21, 0.21, 1.0, 0.0);
        bend = vec4(0.0, 1.2, 0.65, 0.0);
    } else if (o == 1) {
        shape = vec4(0.24, 0.48, 1.0, 7.3);
        bend = vec4(1.6, 0.35, 1.0, 0.0);
    } else if (o == 2) {
        shape = vec4(0.42, 1.35, 1.3, 3.1);
        bend = vec4(0.9, 0.15, 0.3, 0.55);
    } else if (o == 3) {
        shape = vec4(0.8, 3.6, 1.6, 5.7);
        bend = vec4(0.4, 0.055, 0.0, 0.50 * detail);
    } else if (o == 4) {
        shape = vec4(1.5, 9.1, 2.0, 9.1);
        bend = vec4(0.2, 0.024, 0.0, 0.40 * detail);
    } else if (o == 5) {
        shape = vec4(2.7, 21.0, 2.4, 1.9);
        bend = vec4(0.11, 0.011, 0.0, 0.50 * detail);
    } else if (o == 6) {
        shape = vec4(5.1, 47.0, 2.8, 4.3);
        bend = vec4(0.06, 0.005, 0.0, 0.38 * detail);
    } else {
        shape = vec4(9.7, 101.0, 3.1, 6.7);
        bend = vec4(0.03, 0.002, 0.0, 0.28 * detail);
    }
}

// Octave o of the rounder mist below it.
void albedoEclipseAirMist(int o, float detail, out vec4 shape, out vec4 bend) {
    if (o == 0) {
        shape = vec4(0.3, 0.42, 1.17, 0.0);
        bend = vec4(1.1, 0.8, 0.9, 0.0);
    } else if (o == 1) {
        shape = vec4(0.62, 1.05, 1.63, 4.1);
        bend = vec4(0.7, -0.4, 0.6, 0.0);
    } else if (o == 2) {
        shape = vec4(1.4, 2.6, 2.1, 8.3);
        bend = vec4(0.35, 0.16, 0.30, 1.0);
    } else if (o == 3) {
        shape = vec4(3.1, 5.9, 2.68, 2.7);
        bend = vec4(0.14, -0.08, 0.25 * detail, 0.75 * detail);
    } else if (o == 4) {
        shape = vec4(6.7, 12.7, 3.38, 6.1);
        bend = vec4(0.06, 0.03, 0.17 * detail, 0.50 * detail);
    } else {
        shape = vec4(14.0, 28.0, 3.9, 3.9);
        bend = vec4(0.03, -0.015, 0.10 * detail, 0.27 * detail);
    }
}

// x: along the wind, y: across it.
vec2 albedoEclipseAirTurn(vec2 p, vec2 wind) {
    return vec2(dot(p, wind), wind.x * p.y - wind.y * p.x);
}

// Amount of high and of low cloud at the drifted points. z, w: how much of each is a thin edge that lets the light through.
vec4 albedoEclipseAirClouds(vec2 above, vec2 below, float z, float gather, float fp, float detail, int seed) {
    vec4 shape, bend;
    vec2 p = albedoEclipseAirTurn(above, ALBEDO_ECLIPSE_AIR_WIND), high = vec2(gather, 0.0), low = high;
    float comb = 0.0;
    for (int o = 0; o < 8; o++) {
        // the cover is complete and so thin that no ice remains, whatever the fibres are
        if (o == 3 && high.x <= -0.385) break;
        albedoEclipseAirIce(o, detail, shape, bend);
        // earlier than half a cycle a pixel, because the bends squeeze the pattern up to twofold
        float clear = 1.0 - albedoSmooth(0.15, 0.40, fp * shape.y);
        if (clear <= 0.0) break;
        float n = clear * albedoNoise(vec3((o == 0 ? above : p) * shape.xy, z * shape.z + shape.w), seed + o);
        p += bend.xy * n;
        high += bend.zw * n;
        comb += o == 0 ? -n : o == 1 ? 0.4 * n : 0.0;
    }
    p = albedoEclipseAirTurn(below, ALBEDO_ECLIPSE_AIR_LOW_WIND);
    for (int o = 0; o < 6; o++) {
        albedoEclipseAirMist(o, detail, shape, bend);
        float clear = 1.0 - albedoSmooth(0.15, 0.40, fp * shape.y);
        if (clear <= 0.0) break;
        float n = clear * albedoNoise(vec3(p * shape.xy, z * shape.z + shape.w), seed + 39 + o);
        p += bend.xy * n;
        low += bend.zw * n;
    }
    float cover = albedoSmooth(-0.5, 0.9, high.x), fibre = 0.5 + high.y * (1.15 - 0.45 * cover);
    comb = albedoSmooth(-0.4, 0.3, comb);
    // the fibres eat the thin edges and leave the thick heart soft
    float ice = albedoSmooth(0.02, 0.86, cover - (1.0 - cover) * (0.7 + 0.8 * comb) * (1.0 - albedoSmooth(-0.1, 1.1, fibre)));
    float mist = albedoSmooth(-0.05, 0.75, low.x);
    vec2 amount = vec2(ice * max(0.0, 0.22 + 1.05 * fibre), mist * max(0.0, 0.75 + 0.75 * low.y));
    return vec4(amount, 4.0 * amount * (1.0 - min(vec2(ice, mist), 1.0)));
}

vec3 albedoEclipseAir(vec2 q, float fp, float detail, float motion, float time, int seed, vec3 silver, vec3 gold) {
    float r = length(q);
    float along = dot(q, ALBEDO_ECLIPSE_AIR_ROW), across = ALBEDO_ECLIPSE_AIR_ROW.x * q.y - ALBEDO_ECLIPSE_AIR_ROW.y * q.x;
    float rho2 = 0.55 * along * along + across * across;
    float edge = 1.0 - albedoSmooth(3.0, ALBEDO_ECLIPSE_AIR_REACH, r);
    float lit = 1.0 / (1.0 + rho2 * sqrt(rho2) / 12.0);
    // the clouds end where they would be too dim to see
    edge *= albedoSmooth(0.012, 0.05, edge * lit);
    if (edge <= 0.0) return vec3(0.0);
    float a = 2.0 * ALBEDO_PI * time / 3600.0, go = ALBEDO_ECLIPSE_AIR_DRIFT * motion;
    // one wide circle an hour: a steady drift that closes, first along the fibres
    vec2 drift = go * (sin(a) * ALBEDO_ECLIPSE_AIR_WIND + (1.0 - cos(a)) * vec2(-ALBEDO_ECLIPSE_AIR_WIND.y, ALBEDO_ECLIPSE_AIR_WIND.x));
    float gather = 0.45 * lit - 0.25;
    vec4 clouds = albedoEclipseAirClouds(q - drift + ALBEDO_ECLIPSE_AIR_START, q - 0.7 * vec2(drift.x, -drift.y) + ALBEDO_ECLIPSE_AIR_START,
            0.3 * go * sin(a), gather, fp, detail, seed + 300);
    float warm = albedoSmooth(0.5, 1.0, abs(dot(q / r, ALBEDO_ECLIPSE_AIR_PLUMES))) * albedoGauss((r - 2.7) / 1.6);
    vec3 cold = silver * mix(ALBEDO_ECLIPSE_AIR_FAR, ALBEDO_ECLIPSE_AIR_NEAR, lit * lit);
    vec3 amber = mix(cold, 0.5 * gold + silver * ALBEDO_ECLIPSE_AIR_AMBER, 0.35 * warm);
    // the corona stands in front of its own haze: keep the veil thin there
    float hush = 0.12 + 0.88 * albedoSmooth(1.4, 3.6, r);
    // the light shines through the thin edges, and the mist stands in front of the ice
    vec2 shine = clouds.xy + ALBEDO_ECLIPSE_AIR_LINING * lit * clouds.zw;
    float ice = ALBEDO_ECLIPSE_AIR_HIGH * shine.x * (1.0 - 0.55 * min(clouds.y, 1.0)), mist = ALBEDO_ECLIPSE_AIR_LOW * shine.y;
    return edge * (hush * lit * (amber * ice + cold * mist)
            + cold * (ALBEDO_ECLIPSE_AIR_AUREOLE / ((1.0 + rho2 / 3.0) * sqrt(1.0 + rho2 / 3.0))));
}

vec4 albedoEclipse(int layer, vec3 p, float footprint) {
    vec4 values = albedoLayer(layer, 1);
    vec4 shape = albedoLayer(layer, 2);
    float radius = ALBEDO_ECLIPSE_RADIUS * shape.x;
    // An arc tangent stays exact near the center, where an arc cosine loses the small angles.
    float across = length(p.xy);
    float r = atan(across, -p.z) / radius;
    if (r >= ALBEDO_ECLIPSE_REACH) return vec4(0.0);
    vec2 q = across > 0.0 ? p.xy / across * r : vec2(0.0);
    float fp = footprint / radius;
    float phases = albedoLayer(layer, 5).w, detail = values.w, motion = albedoLayer(layer, 5).x;
    float time = max(SkyHeader.w, 0.0);
    int seed = int(shape.y);
    vec3 inner = albedoLayer(layer, 3).rgb * shape.z, outer = albedoLayer(layer, 4).rgb * shape.w;
    float size = values.z / ALBEDO_ECLIPSE_CORONA, bright = albedoLayer(layer, 4).w / ALBEDO_ECLIPSE_CORONA;
    vec4 moon = albedoEclipseLimb(q, fp, detail, motion, time, seed, inner, outer);
    vec3 light = vec3(0.0);
    float cover = 0.0;
    // the parts below count on this test and do not look for the moon themselves
    if (moon.a < 1.0) {
        if (size > 0.0 && bright > 0.0) {
            // The size stretches the rays away from the limb, where they stay as bright as they are.
            float pull = r > 1.0 ? (1.0 + (r - 1.0) / size) / r : 1.0;
            // a small corona lights less of the clouds
            light = bright * (min(size, 1.0) * albedoEclipseAir(q, fp, detail, motion, time, seed, inner, outer)
                    + albedoEclipseCorona(q * pull, fp * pull, 1.0 / (size * pull), detail, motion, time, seed, inner, outer));
        }
        if (phases > 0.0) {
            vec4 row = albedoEclipsePhases(q, fp, detail, motion, time, seed, inner, outer) * phases;
            light = light * (1.0 - row.a) + row.rgb;
            cover = row.a;
        }
    }
    light = light * (1.0 - moon.a) + moon.rgb;
    cover = max(cover, moon.a);
    // The shoulder of film keeps the hue of bright light, which a clamp turns into flat white.
    light = 1.0 - exp(-light);
    float a = max(cover, max(light.r, max(light.g, light.b)));
    return vec4(light / max(a, 1e-6), a);
}

#endif
