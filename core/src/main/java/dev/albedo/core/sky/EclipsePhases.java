package dev.albedo.core.sky;

import java.util.Arrays;

import static dev.albedo.core.sky.SkyMath.PI;
import static dev.albedo.core.sky.SkyMath.TAU;
import static dev.albedo.core.sky.SkyMath.clamp;
import static dev.albedo.core.sky.SkyMath.clamp01;
import static dev.albedo.core.sky.SkyMath.exp;
import static dev.albedo.core.sky.SkyMath.fract;
import static dev.albedo.core.sky.SkyMath.gauss;
import static dev.albedo.core.sky.SkyMath.length;
import static dev.albedo.core.sky.SkyMath.smooth;

final class EclipsePhases {
    static final float[] ROW = {0.93969f, 0.34202f};
    static final float SUN = 0.93f;
    static final float WIDE = 2.3f;
    static final float FIRST = 1.32f;
    static final float[] FILTER = {1.1f, 0.74f, 1.15f}, PEACH = {0.79f, 0.34f};
    static final float[] DARKENING = {0.52f, 0.78f, 0.95f}, SHADOW = {0.82f, 1f, 1.25f};
    static final float[] ROSE = {1f, 0.085f, 0.11f}, HALO = {0.38f, 0.66f, 1.05f}, EMBER = {2.9f, 3f, 2.4f};
    static final float[] DARK = {0.0016f, 0.0022f, 0.0034f};
    static final float LIMB = 2.6f;
    // How much the dark moons hide: the three inner ones, the next, the two outer ones.
    static final float[] COVER = {0.52f, 0.6f, 0.66f};
    static final float GRANULE = 0.0125f;
    static final float CORE = 7f;
    // The two spot groups of each filtered sun, k = 3 to 5, first the left one: angle from the middle of the arc, place between the inner
    // and the outer edge, size, how the filament of the sun lies, or the place of that filament.
    private static final float[][] GROUP = {{0.38f, 0.5f, 0.62f, 0.1f}, {-0.5f, 0.45f, 0.35f, -0.2f},
            {-0.2f, 0.48f, 0.7f, -0.08f}, {0.52f, 0.5f, 0.35f, 0.22f}, {0.16f, 0.45f, 0.95f, 0.2f}, {-0.7f, 0.5f, 0.5f, -0.3f},
            {0.42f, 0.44f, 1.05f, 0.3f}, {-0.44f, 0.6f, 0.55f, -0.05f}, {-0.42f, 0.4f, 1.25f, 0.5f}, {0.27f, 0.74f, 0.8f, 0.62f},
            {-0.1f, 0.34f, 1f, -0.45f}, {-0.66f, 0.6f, 0.7f, 0.48f}};
    private static final ThreadLocal<Parts> PARTS = ThreadLocal.withInitial(Parts::new);

    private static final class Parts {
        float x, y, fp, detail, motion, time;
        int seed;
        float[] silver, gold;
        float mid, here, firstX, firstY;
        // The crescent that is drawn now.
        int k;
        float side, px, py, sx, sy, rm, rs, th, offset, relief, close, edge;
        // The crescent whose lit part is here, or -1.
        int lit;
        float flameAt, flameUp, flameOpen;
        final float[] shape = new float[4], dice = new float[3];
        final float[] spots = new float[2], rays = new float[2], surface = new float[3], light = new float[3];
    }

    private EclipsePhases() {}

    // out: distance along the row, widest part of the crescent, tilt of the lit side from level, exposure of the bloom.
    private static void shape(int k, float side, float[] out) {
        float lean = side < 0 ? 0f : 0.17f;
        out[0] = FIRST + 0.6f * k + 0.0352f * k * k;
        switch (k) {
            case 0: set(out, 0.015f, 0.42f + lean, 1f); break;
            case 1: set(out, 0.033f, 0.36f + lean, 1.35f); break;
            case 2: set(out, 0.048f, 0.26f + lean, 0.75f); break;
            case 3: set(out, 0.07f, 0.1f + 1.3f * lean, 0.05f); break;
            case 4: set(out, 0.155f, 0.04f + 1.2f * lean, 0f); break;
            default: set(out, 0.245f, lean, 0f);
        }
    }

    private static void set(float[] out, float y, float z, float w) {
        out[1] = y;
        out[2] = z;
        out[3] = w;
    }

    private static void dice(int x, int y, int z, int seed, float[] out) {
        int h = Noise.hash(x, y, z, seed);
        out[0] = (h >>> 22) / 1024f;
        out[1] = ((h >>> 12) & 1023) / 1024f;
        out[2] = ((h >>> 2) & 1023) / 1024f;
    }

    // Width of a crescent at the angle th from the middle of its arc.
    private static float width(float th, float offset) {
        float s = offset * (float) Math.sin(th);
        return SUN + offset * (float) Math.cos(th) - (float) Math.sqrt(1 - s * s);
    }

    // Light that an arc of radius SUN and half length arc, as thick as a crescent, throws on a point: the exact integral of
    // thickness / (distance^2 + a^2), over the widest thickness.
    private static float glare(float r, float th, float arc, float tip, float a) {
        float s = SUN;
        r = Math.max(r, 0.04f);
        float near = (r - s) * (r - s) + a * a, far = (r + s) * (r + s) + a * a;
        float mean = r * r + s * s + a * a, swing = 2 * r * s, k = (float) Math.sqrt(far / near);
        float p1 = arc - th, p0 = -arc - th;
        float whole = 2 / (float) Math.sqrt(near * far) * (half(k, p1) - half(k, p0));
        float even = (mean * whole - 2 * arc) / swing;
        float odd = (float) Math.log((mean - swing * (float) Math.cos(p1)) / (mean - swing * (float) Math.cos(p0))) / swing;
        return Math.max((float) Math.cos(th) * even - (float) Math.sin(th) * odd - tip * whole, 0f) / (1 - tip);
    }

    private static float half(float k, float p) {
        return (float) Math.atan2(k * (float) Math.sin(0.5f * p), (float) Math.cos(0.5f * p));
    }

    private static float granules(float gx, float gy, float turns, int seed, float[] h) {
        int bx = (int) Math.floor(gx), by = (int) Math.floor(gy);
        float fx = gx - bx, fy = gy - by;
        float d1 = 9, d2 = 9, tone = 0;
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                dice(bx + i, by + j, 0, seed, h);
                float a = TAU * (h[2] + fract(turns * (1 + (float) Math.floor(h[0] * 3))));
                float dx = i + 0.08f + 0.84f * h[0] + 0.16f * (float) Math.cos(a) - fx;
                float dy = j + 0.08f + 0.84f * h[1] + 0.16f * (float) Math.sin(a) - fy;
                float dd = dx * dx + dy * dy;
                if (dd < d1) {
                    d2 = d1;
                    d1 = dd;
                    tone = h[2];
                } else if (dd < d2) d2 = dd;
            }
        }
        float near = (float) Math.sqrt(d1);
        return smooth(-0.16f, 0.6f, (float) Math.sqrt(d2) - near) * (0.6f + 0.8f * tone) * (1.25f - 0.95f * near) - 0.46f;
    }

    // A sunspot group around p = 0. out: penumbra with its threads, umbra.
    private static void spots(float px, float py, float soft, int seed, float[] h, float[] out) {
        out[0] = 0;
        out[1] = 0;
        float slopeX = 0, slopeY = 0, darkX = 0, darkY = 0, big = 0;
        for (int o = 0; o < 6; o++) {
            float many = o < 2 ? 40 : o < 4 ? 93 : 210;
            float n = (o < 2 ? 0.34f : 0.2f) / many * (1 - smooth(0.2f, 0.5f, soft * many))
                    * Noise.noise(px * many, py * many, 0.7f + o, seed + 3);
            if (o % 2 == 0) px += n;
            else py += n;
        }
        for (int i = 0; i < 11; i++) {
            dice(i, 5, 9, seed, h);
            float cx = i < 3 ? -0.062f + 0.042f * h[0] : -0.02f + 0.13f * h[0];
            float cy = i < 3 ? 0.042f * (h[1] - 0.5f) : 0.075f * (h[1] + 0.25f * h[0] - 0.625f);
            float rad = i == 0 ? 0.031f : i < 3 ? 0.013f + 0.011f * h[2] : i == 3 ? 0.019f : 0.003f + 0.008f * h[2] * h[2];
            float wide = Math.max(rad, soft), dx = px - cx, dy = py - cy, d2 = dx * dx + dy * dy;
            float keep = rad / wide, e = exp(-d2 / (wide * wide)) * keep * keep, core = i < 4 ? 0.5f : 0.95f;
            slopeX -= dx * (e / wide);
            slopeY -= dy * (e / wide);
            darkX += e;
            if (i < 4) big += e;
            darkY += keep * keep * exp(-d2 / (core * core * wide * wide));
        }
        if (darkX < 0.02f) return;
        float slope = Math.max(length(slopeX, slopeY), 1e-5f);
        float wayX = slopeX / slope, wayY = slopeY / slope;
        float e = 0.05f + 6 * soft, thread = 0;
        for (int o = 0; o < 2; o++) {
            float many = o == 0 ? 10 : 23, clear = 1 - smooth(0.2f, 0.5f, soft * 28 * many);
            if (clear > 0) thread += clear * (o == 0 ? 1f : 0.7f) * Noise.noise(wayX * many, wayY * many, 1.5f * darkX, seed + 5 + o);
        }
        thread *= (1 - smooth(0.3f, 0.75f, darkY)) * big / darkX;
        float rim = 0.36f + 0.22f * thread;
        out[0] = smooth(rim - e, rim + e, darkX) * (0.72f + 0.36f * smooth(0.3f, 1f, darkX) + 1.3f * thread);
        out[1] = smooth(0.38f - e, 0.52f + e, darkY + 0.2f * thread);
    }

    // A dark band of cool gas that hangs over the surface, seen from above: threads that run along it at a slant.
    private static float filament(float ox, float oy, float a, float size, float soft, int seed) {
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        float dx = ox * cos + oy * sin, dy = oy * cos - ox * sin;
        float t = Math.abs(dx) / size;
        dy += 1.1f * (dx * dx - 0.4f * size * size) / size * (a > 0 ? 0.12f : -0.12f);
        if (t > 1 || Math.abs(dy) > 0.09f) return 0;
        dy += 0.03f * Noise.noise(dx * 6, 0.5f, 0, seed);
        float thin = Noise.noise(dx * 17, 0.5f, 2, seed + 1), slant = 0.16f * dx + 0.03f * dy;
        float thread = Noise.noise(slant * 130, dy * 130, 0.5f, seed + 2) * (1 - smooth(0.2f, 0.5f, soft * 130))
                + 0.7f * (Noise.noise(slant * 330, dy * 330, 0.5f, seed + 3) * (1 - smooth(0.2f, 0.5f, soft * 330)));
        thin = 0.017f * (float) Math.sqrt(1 - t * t) * (float) clamp(0.95f + 1.3f * thin, 0.5f, 1.6f);
        float wide = Math.max(thin, 0.7f * soft), x = dy / wide;
        return thin / wide * exp(-x * x * Math.max(1 + 1.1f * thread, 0.3f)) * clamp01(0.85f + 0.9f * thread) * (1 - t * t);
    }

    // Color of the filtered sun. r: distance from its middle, th: angle from the middle of the arc, offset: from the moon to the sun.
    private static void surface(Parts g) {
        float detail = g.detail, side = g.side, th = g.th, offset = g.offset, fp = g.fp / SUN, r = Math.min(g.rs / SUN, 0.99995f);
        int k = g.k, seed = g.seed;
        float mu = (float) Math.sqrt(1 - r * r), slant = fp / Math.max(mu, 0.12f), edge = 1 - mu;
        float gx = 0.9f * th, gy = (float) Math.asin(r);
        float nx = r * (float) Math.cos(th), ny = r * (float) Math.sin(th), nz = mu + 3 + 1.9f * k * side;
        float belt = 0, mottle = 0, lace = 0, prev = 0.7f, shade = 0, many = 3.4f;
        for (int o = 0; o < 9; o++) {
            // belts of activity, then the mottle, then the bright lace of the faculae
            float clear = 1 - smooth(0.2f, 0.5f, many * (o < 2 ? 0.5f : 1f) * slant);
            if (clear <= 0) break;
            float bend = o < 5 ? 0f : 0.8f * mottle;
            float v = clear * Noise.noise(nx * many + bend, ny * many + bend, nz * many + bend, seed + 40 + o);
            if (o < 2) belt += v * (o == 0 ? 0.9f : 0.45f);
            else if (o < 5) mottle += v * (o == 2 ? 0.9f : o == 3 ? 0.45f : 0.22f);
            else {
                v = Math.max(clear - 4.2f * Math.abs(v), 0f);
                v *= v * prev;
                lace += v * (o == 5 ? 0.55f : 1f);
                prev = 0.12f + 1.1f * v;
            }
            many *= o == 1 ? 1.9f : o == 4 ? 0.28f : 2.07f;
        }
        float blur = fp / (GRANULE * Math.max(mu, 0.02f));
        if (blur < 0.5f) {
            float drift = TAU * fract(Galaxy.turns(14, g.motion, g.time));
            float mx = gx / GRANULE + 1.6f * (float) Math.cos(drift), my = gy / GRANULE + 1.6f * (float) Math.sin(drift);
            float atX = mx, atY = my;
            for (int o = 0; o < 4; o++) {
                float w = o < 2 ? 0.7f * Noise.noise(0.43f * mx, 0.43f * my, 1.5f + 3 * o, seed + 45 + o)
                        : 0.22f * Noise.noise(1.9f * atX, 1.9f * atY, 1.5f + 3 * o, seed + 45 + o);
                if (o % 2 == 0) atX += w;
                else atY += w;
            }
            float grain = granules(atX, atY, Galaxy.turns(90, g.motion, g.time), seed + 43, g.dice);
            shade += 0.42f * (1 - smooth(0.2f, 0.5f, blur)) * grain * (1 + 0.8f * mottle);
        }
        int first = 4 * (k - 3) + (side < 0 ? 0 : 2);
        float darkX = 0, darkY = 0, plage = 0;
        for (int i = 0; i < 2; i++) {
            float[] at = GROUP[first + i];
            int key = seed + 60 + 40 * k + 10 * i + (side < 0 ? 0 : 5);
            float size = at[2], dx = (gx - 0.9f * at[0]) / size;
            float dy = (gy - (float) Math.asin(1 - (1 - at[1]) * width(at[0], offset) / SUN)) / size;
            float d2 = dx * dx + dy * dy;
            plage += Math.min(size, 1f) * exp(-d2 / 0.016f);
            if (d2 < 0.03f) {
                spots(dx, dy, 0.8f * slant / size, key, g.dice, g.spots);
                darkX = Math.max(darkX, g.spots[0]);
                darkY = Math.max(darkY, g.spots[1]);
            }
        }
        float place = GROUP[first + 1][3], tilt = GROUP[first][3];
        float hair = filament(gx - 0.9f * place, gy - (float) Math.asin(1 - 0.55f * width(place, offset) / SUN), tilt, 0.12f, slant,
                seed + 90 + 7 * k + (side < 0 ? 0 : 3));
        float lively = (float) clamp(1.3f * plage + 1.6f * Math.max(belt - 0.05f, 0f), 0f, 1.4f);
        shade += 0.19f * mottle + 0.36f * belt + lace * (0.1f + lively * (0.35f + 1.5f * edge * edge))
                + 0.45f * plage * edge * smooth(-0.1f, 0.6f, mottle);
        shade *= 1 - 0.85f * Math.min(darkX, 1f);
        float shadow = (1 - 0.46f * darkX) * (1 - 0.72f * darkY) * (1 - 0.5f * hair);
        float fall = 1 - 0.3f * exp(-mu / 0.13f), tone = Math.max(1 + detail * shade, 0.1f);
        float deep = (float) Math.log(Math.max(shadow, 0.05f)) * detail * 1.25f;
        for (int c = 0; c < 3; c++) {
            g.surface[c] = (1 - DARKENING[c] * edge) / (1 - DARKENING[c] * 0.4f) * fall * tone * exp(deep * SHADOW[c]);
        }
    }

    // Diffraction star of the diamond at d from the bead: a few hair-fine rays of uneven length.
    private static float star(float dx, float dy, float fp, float spin, int seed, float[] h) {
        float r2 = dx * dx + dy * dy, sum = 0;
        if (r2 > 0.64f) return 0;
        for (int i = 0; i < 7; i++) {
            dice(i, 2, 7, seed, h);
            float a = (i + 0.7f * h[0]) * PI / 7 + spin;
            float ex = (float) Math.cos(a), ey = (float) Math.sin(a);
            float along = dx * ex + dy * ey, across = Math.abs(dx * ey - dy * ex);
            float size = (i % 3 == 0 ? 0.74f : 0.3f) * (0.6f + 0.4f * (along > 0 ? h[1] : h[2]));
            float t = Math.abs(along) / size;
            if (t >= 1) continue;
            float thin = 0.0012f + 0.0034f * (1 - t) * (1 - t), wide = Math.max(thin, 0.7f * fp);
            sum += thin / wide * gauss(across / wide) * 1.5f * (1 - t) * (1 - t) / (1 + 9 * t);
        }
        return sum;
    }

    // Rose prominence on the limb of the sun, u along the limb and up above it: a sheaf of thin curved threads in a faint veil.
    private static float flame(float u, float up, float tall, float turns, float fp, int seed, float[] h) {
        if (up < -0.01f || up > 1.4f * tall || Math.abs(u) > 2 * tall) return 0;
        float x = up / tall, y = u / tall, blur = 0.7f * fp / tall, sum = 0;
        float curl = Noise.fbmSoft(y * 2.6f, x * 2.6f - 2, 0.4f, seed + 5, 3, 2.6f * fp / tall);
        y += 0.05f * curl + 0.05f * (float) Math.sin(TAU * (fract(turns) + 0.4f * x)) * x;
        for (int i = 0; i < 11; i++) {
            dice(i, 4, 1, seed, h);
            float top = 0.4f + 0.75f * h[0] * h[0], foot = (h[1] - 0.5f) * 0.9f, lean = 0.5f * (h[2] - 0.3f) - 0.9f * foot;
            float thin = 0.03f + 0.07f * h[2] * h[2] * (1 - 0.6f * x), wide = Math.max(thin, blur);
            float path = foot + lean * x + 0.8f * (h[0] - 0.4f) * x * x;
            float knot = 0.75f + 0.5f * (float) Math.sin(TAU * (1.3f * x + h[1] - fract(turns * (1 + i % 3))));
            sum += knot * thin / wide * gauss((y - path) / wide) * (1 - smooth(0.45f * top, top, x));
        }
        float veil = gauss(y / 0.5f) * exp(-Math.max(x, 0f) / 0.35f) * (1 - smooth(0.7f, 1.4f, x))
                * Math.max(0f, 1 + 1.6f * curl);
        return 0.45f * sum + 0.9f * veil;
    }

    // How uneven the glow of crescent i is, in g.rays: a slow swell along the arc, the fine rays of the glare.
    private static void rays(Parts g, int i) {
        float away = Math.abs(g.rs - SUN), around = Math.max(g.rs, 0.05f);
        float a = g.th * 5 / Galaxy.LOOP - TAU * fract(Galaxy.turns(110, g.motion, g.time));
        g.rays[0] = Noise.noise((float) Math.cos(a) * Galaxy.LOOP, (float) Math.sin(a) * Galaxy.LOOP, 1.7f * i, g.seed + 27);
        g.rays[1] = 0;
        if (away > 0.42f) return;
        for (int o = 1; o < 4; o++) {
            float many = o == 1 ? 13 : o == 2 ? 41 : 118;
            float n = Noise.noise(g.sx / around * many, g.sy / around * many, 1.7f * i + 5 * away, g.seed + 27 + o)
                    * (1 - smooth(0.2f, 0.5f, many * g.fp / around));
            // the finer ones come in tufts
            g.rays[1] += o == 1 ? n : n * (float) clamp(0.35f + 2.4f * g.rays[1], 0.1f, 1.6f);
        }
    }

    // Adds the light of the lit part of the crescent that g keeps.
    private static void body(Parts g, float[] sum) {
        place(g, g.lit);
        int k = g.k;
        float[] silver = g.silver, gold = g.gold;
        float fp = g.fp, th = g.th, side = g.side, shimmer = 0;
        if (k < 3) {
            float wave = TAU * fract(Galaxy.turns(170, g.motion, g.time)) + 9 * side * th + 3.1f * k + 2 * (float) Math.sin(5 * th);
            shimmer = 0.0004f * g.detail * (float) Math.sin(wave);
        }
        float outer = SUN + shimmer - g.rs, inner = g.rm - 1 - g.relief;
        float body = Math.max(0f, clamp01(0.5f + outer / fp) + clamp01(0.5f + inner / fp) - 1);
        if (body <= 0) return;
        if (k < 3) {
            float hot = 0.35f + 0.65f * smooth(0f, 0.0065f, Math.min(outer, inner));
            for (int c = 0; c < 3; c++) {
                float ember = gold[c] * EMBER[c], light = ember + (silver[c] * CORE - ember) * hot;
                // the share of the pixel counts after the shoulder of the film, or the edge would turn into stairs
                sum[c] -= (float) Math.log(1 - (1 - exp(-light)) * body);
            }
        } else {
            float pale = k == 5 ? 0f : k == 4 ? 0.35f : 0.8f;
            surface(g);
            for (int c = 0; c < 3; c++) {
                float filter = gold[c] * FILTER[c], peach = gold[c] * PEACH[0] + silver[c] * PEACH[1];
                float light = (filter + (peach - filter) * pale) * g.surface[c];
                sum[c] -= (float) Math.log(1 - Math.min(light, 0.985f) * body);
            }
        }
        sum[3] = sum[3] + body - sum[3] * body;
    }

    // out: light, and how much the dark moons of the row cover the corona and the sky behind them. inner: silver, outer: gold.
    static void light(float x, float y, float fp, float detail, float motion, float time, int seed, float[] inner, float[] outer,
            float[] out) {
        Arrays.fill(out, 0f);
        float along = x * ROW[0] + y * ROW[1], off = Math.abs(y * ROW[0] - x * ROW[1]);
        if (off > WIDE || Math.abs(along) > 5.2f + WIDE) return;
        float mid = length(x, y), here = along < 0 ? -1f : 1f;
        // the central moon hides all of it
        if (mid < 0.96f - 2 * fp) return;
        Parts g = PARTS.get();
        g.x = x;
        g.y = y;
        g.fp = fp;
        g.detail = detail;
        g.motion = motion;
        g.time = time;
        g.seed = seed;
        g.silver = inner;
        g.gold = outer;
        g.mid = mid;
        g.here = here;
        g.firstX = x - here * FIRST * ROW[0];
        g.firstY = y - here * FIRST * ROW[1];
        g.flameOpen = 0;
        g.lit = -1;
        for (int i = 0; i < 12; i++) {
            if (!place(g, i)) continue;
            float cover = disc(g);
            if (g.shape[3] > 0) glow(g, i);
            for (int c = 0; c < 3; c++) out[c] = out[c] * (1 - cover) + g.light[c];
            out[3] = out[3] + cover - out[3] * cover;
        }
        if (g.flameOpen > 0) {
            int which = g.flameAt < -0.7f ? 0 : g.flameAt < -0.355f ? 1 : 2;
            float root = which == 0 ? -0.95f : which == 1 ? -0.46f : -0.27f, tall = which == 0 ? 0.075f : which == 1 ? 0.08f : 0.05f;
            float fire = 2.1f * g.flameOpen
                    * flame((g.flameAt - root) * here, g.flameUp, tall, Galaxy.turns(60, motion, time), fp, seed + 31 + which, g.dice);
            for (int c = 0; c < 3; c++) out[c] += fire * ROSE[c];
        }
        float diamond = diamond(g);
        for (int c = 0; c < 3; c++) out[c] += inner[c] * diamond;
        if (g.lit >= 0) body(g, out);
    }

    // Puts g into the frame of crescent i. False: it is out of reach.
    private static boolean place(Parts g, int i) {
        int k = 5 - i / 2;
        float side = i % 2 == 0 ? -1f : 1f, fp = g.fp;
        float[] shape = g.shape;
        shape(k, side, shape);
        float px = g.x - side * shape[0] * ROW[0], py = g.y - side * shape[0] * ROW[1];
        float rm2 = px * px + py * py, reach = k > 3 ? 1.03f + shape[1] + 2 * fp : WIDE;
        if (rm2 > reach * reach) return false;
        float rm = (float) Math.sqrt(rm2), offset = 1 - SUN + shape[1];
        float litX = side * (float) Math.cos(shape[2]), litY = (float) Math.sin(shape[2]);
        float sx = px - litX * offset, sy = py - litY * offset;
        g.k = k;
        g.side = side;
        g.px = px;
        g.py = py;
        g.sx = sx;
        g.sy = sy;
        g.rm = rm;
        g.rs = length(sx, sy);
        g.th = (float) Math.atan2(litX * sy - litY * sx, litX * sx + litY * sy);
        g.offset = offset;
        g.edge = 1 - rm2 / (reach * reach);
        g.close = 1 - smooth(0.018f, 0.045f, Math.abs(rm - 1));
        g.relief = g.close > 0 ? EclipseLimb.profileSoft(px / rm, py / rm, fp, g.seed) : 0;
        if (rm > 0.98f - fp && g.rs < SUN + 0.01f + fp) g.lit = i;
        return true;
    }

    // The dark moon. Returns how much it covers.
    private static float disc(Parts g) {
        int k = g.k;
        float above = g.rm - 1 - g.relief;
        float cover = (k < 3 ? COVER[0] : k == 3 ? COVER[1] : COVER[2]) * clamp01(0.5f - above / g.fp)
                * smooth(k < 2 ? 2.1f : 1.8f, 3.4f, g.mid);
        // a plain dark disc: only the heights at its edge catch the glow of the sky
        float graze = cover <= 0 ? 0 : g.close * exp(-Math.abs(above) / Math.max(0.006f, g.fp))
                * (float) clamp(0.5f + 260 * g.relief, 0f, 2.5f);
        for (int c = 0; c < 3; c++) g.light[c] = g.silver[c] * DARK[c] * cover * (1 + LIMB * graze);
        return cover;
    }

    // The bloom around the lit arc of a crescent.
    private static void glow(Parts g, int i) {
        int k = g.k;
        float rs = g.rs, th = g.th, offset = g.offset, relief = g.relief, fp = g.fp, bloom = g.shape[3];
        float tip = (1 - SUN * SUN - offset * offset) / (2 * SUN * offset), arc = (float) Math.acos(tip), out1 = rs - SUN, glint = 0;
        float[] rays = g.rays, light = g.light;
        rays(g, i);
        if (k < 3) {
            float at = g.side * TAU * fract(Galaxy.turns(120, g.motion, g.time) + 0.35f + 0.4f * k);
            glint = exp(((float) Math.cos(th - at) - 1) * 14);
        }
        float g0 = glare(rs, th, arc, tip, 0.026f), g1 = glare(rs, th, arc, tip, 0.09f), g2 = glare(rs, th, arc, tip, 0.4f);
        float wide = width(th, offset), gap = Math.max(wide - relief, 0f), far = Math.max(Math.max(out1, -out1 - gap), 0f);
        // where a mountain shuts the arc, its glow is gone too; farther out the light of the neighbors fills in
        float seen = 1 + (Math.min((gap + 0.0015f) / (Math.max(wide, 0f) + 0.004f), 1.3f) - 1)
                * g.close * exp(-far / 0.016f);
        float uneven = Math.max(1 + 1.1f * rays[0] + (k == 0 ? 0.7f : 1.1f) * glint - (k == 0 ? 0f : 0.3f), 0.2f);
        float glare = bloom * 0.034f * uneven * (g0 - g1) * seen;
        glare *= exp((k < 3 ? 0.17f : 0.1f) * g.detail * rays[1] * smooth(0f, 0.03f, far)
                * (1 - smooth(0.05f, 0.34f, far)));
        // the far tail would add up to a fog between the moons
        glare *= glare / ((glare + 0.04f) * (1 + 0.2f * glare));
        float skirt = Math.max(0.005f, 0.8f * fp);
        float ember = k < 3 ? g.close * 0.003f / skirt * exp(-far / skirt) * Math.min(gap / 0.01f, 1f) : 0f;
        for (int c = 0; c < 3; c++) {
            float silver = g.silver[c], gold = g.gold[c];
            float warm = k == 3 ? gold * PEACH[0] + silver * PEACH[1] : silver, cool = k == 3 ? warm : warm * HALO[c];
            light[c] += g.edge * g.edge * (warm * glare + cool * bloom * 0.005f * (g1 - g2)) + ember * gold * EMBER[c];
        }
        if (k < 2 && g.rm > 1 + relief - fp && g.rm < 1.9f) ring(g, arc, glint);
    }

    // The last light around the two inner moons, white and rose, and where the flames stand.
    private static void ring(Parts g, float arc, float glint) {
        int k = g.k;
        float fp = g.fp, above = g.rm - 1 - g.relief, open = clamp01(0.5f + above / fp) * smooth(1.5f, 2.9f, g.mid);
        if (k == 1) {
            float clearance = length(g.firstX, g.firstY) - 1;
            open *= clamp01(0.5f + clearance / fp);
        }
        float ring = (0.6f + 0.4f * (float) Math.cos(g.th)) * (k == 0 ? 1f : 0.6f) * (1 + 2.6f * glint)
                * (1 - smooth(0.5f, 0.9f, above));
        float white = 0.13f * exp(-above / 0.022f), blue = 0.06f * exp(-above / 0.11f);
        float skin = Math.max(0.006f, fp);
        float rose = 0.0066f / skin * exp(-above / skin)
                * exp(-Math.max(Math.abs(g.th) - arc, 0f) / 0.25f);
        for (int c = 0; c < 3; c++) g.light[c] += open * (g.silver[c] * (white + blue * HALO[c]) * ring + ROSE[c] * rose);
        if (g.side == g.here && above < 0.12f) {
            g.flameAt = (float) Math.atan2(g.py, g.side * g.px);
            g.flameUp = g.rs - SUN;
            g.flameOpen = open;
        }
    }

    // The bead of the diamond ring on the innermost crescent.
    private static float diamond(Parts g) {
        float here = g.here;
        shape(0, here, g.shape);
        float turn = g.shape[2] - 0.1f;
        float x = g.firstX - 1.002f * here * (float) Math.cos(turn), y = g.firstY - 1.002f * (float) Math.sin(turn);
        float b2 = x * x + y * y, fade = 1 - b2 / 2.25f;
        if (fade <= 0) return 0;
        float breath = 1 + 0.06f * (float) Math.sin(TAU * fract(Galaxy.turns(370, g.motion, g.time)) + 5 * here);
        return breath * (fade * fade * (12 * 0.0016f / (b2 + 0.0016f) * 0.03f / ((float) Math.sqrt(b2) + 0.03f)
                + 0.06f * 0.03f / (b2 + 0.03f)) + 2.4f * g.detail * star(x, y, g.fp, 0.2f + 0.4f * here, g.seed + 37, g.dice));
    }
}
