package dev.albedo.core.sky;

import static dev.albedo.core.sky.SkyMath.clamp01;
import static dev.albedo.core.sky.SkyMath.gauss;
import static dev.albedo.core.sky.SkyMath.smooth;
import static dev.albedo.core.sky.SkyMath.wave;

final class Galaxy {
    static final float REACH = 3f;
    static final float JET_LENGTH = 1.4f;
    static final float KNOT_CELL = 0.05f;
    static final float[] DUST_REDDENING = {0.75f, 1f, 1.3f};
    static final float[] HALPHA = {1f, 0.1441f, 0.2705f}, LOBE = {0.9f, 0.1f, 0.35f}, NUCLEUS = {1f, 0.9047f, 0.7913f};
    static final float HALO = 0.4f;
    static final float LOBE_RING = 0.16f;
    static final float DUST_THREADS = 1.3f;
    static final float GAS_CELL = 0.1f, CLUSTER_CELL = 0.08f;
    static final float LOOP = 4f;
    static final float[] JET_END = {0.5f, 0.38f, 1f}, LOBE_RIM = {1f, 0.3f, 0.16f}, HOT_SPOT = {0.75f, 0.88f, 1f},
            BOW_SHOCK = {1f, 0.55f, 0.75f}, ION_CONE = {0.1f, 0.85f, 0.6f}, GAS_CORE = {1f, 0.62f, 0.72f};
    static final float[] BULGE_CORE = {1f, 1.1f, 1.25f}, BULGE_EDGE = {1f, 0.82f, 0.62f}, DUST_GLOW = {1f, 0.4f, 0.14f};
    static final float[] STREAM = {0.75f, 0.8f, 1f}, SUPERNOVA = {0.8f, 0.9f, 1f};
    static final float STREAM_TURN = 0.6f, STREAM_HEAD = 3.6f, STREAM_LONG = 1.8f;
    private static final ThreadLocal<Parts> PARTS = ThreadLocal.withInitial(Parts::new);

    private static final class Parts {
        float x, y, rr, fp;
        float detail, motion, time;
        float ci, si, qs, qd, bs, bd, rs, rd;
        float twist, warp, wave, arm, edge, clumps;
        float star, armMix, tau, knots, pink, gasRegions;
        float bulge, nucleus;
        float jet, clear, lobe, cool, gas;
        final float[] jetColor = new float[3], lobeColor = new float[3], extra = new float[3];
        final float[] d = new float[2];
    }

    private Galaxy() {}

    static void sample(SkyGenerator.Layer layer, float[] dir, float texel, float time, float[] out) {
        out[3] = 0;
        float zz = -dir[2];
        if (zz < 0.2f) return;
        float size = 0.22f * layer.scale;
        float x = dir[0] / zz / size, y = dir[1] / zz / size;
        float rr = (float) Math.sqrt(x * x + y * y);
        if (rr > REACH) return;
        Parts parts = PARTS.get();
        parts.x = x;
        parts.y = y;
        parts.rr = rr;
        parts.fp = texel / (size * zz * zz);
        parts.detail = layer.detail;
        parts.motion = layer.motion;
        parts.time = time;
        float incl = layer.tilt * (float) (Math.PI / 2);
        parts.ci = (float) Math.cos(incl);
        parts.si = (float) Math.sin(incl);
        parts.qs = (float) Math.sqrt(parts.ci * parts.ci + 0.0225f * parts.si * parts.si);
        parts.qd = (float) Math.sqrt(parts.ci * parts.ci + 0.0036f * parts.si * parts.si);
        parts.bs = y / parts.qs;
        parts.bd = y / parts.qd;
        parts.rs = (float) Math.sqrt(x * x + parts.bs * parts.bs);
        parts.rd = (float) Math.sqrt(x * x + parts.bd * parts.bd);
        parts.twist = 1.5f + layer.amount * 4f;
        parts.star = 0;
        parts.armMix = 0;
        parts.tau = 0;
        parts.knots = 0;
        parts.pink = 0;
        parts.gasRegions = 0;
        for (int ch = 0; ch < 3; ch++) parts.extra[ch] = 0;
        if (parts.rs < 1.6f) disc(layer, parts);
        shells(layer, parts);
        nucleus(parts);
        jetsAndLobes(layer, parts);
        if (parts.motion > 0) supernova(layer, parts);
        compose(layer, parts, out);
    }

    private static void disc(SkyGenerator.Layer l, Parts g) {
        float x = g.x, bs = g.bs, rs = g.rs, fp = g.fp, qs = g.qs, detail = g.detail;
        g.warp = Noise.fbmSoft(x * 3f, bs * 3f, 0.37f, l.seed + 1, 7, fp / qs * 3f);
        float theta = rs > 0 ? (float) Math.atan2(bs, x) : 0f;
        g.wave = 0.5f + 0.5f * (float) Math.cos(2 * (theta - g.twist * (float) Math.log(rs + 0.05f)) + 1.4f * g.warp);
        g.arm = g.wave * g.wave * g.wave * smooth(0.2f, 0.6f, rs);
        g.edge = 1 - smooth(1.1f, 1.6f, rs);
        g.clumps = smooth(-0.4f, 0.5f, g.warp);
        g.star = (float) Math.exp(-rs / 0.4f) * (0.08f + 2f * g.arm * (0.2f + 0.8f * g.clumps)) * g.edge;
        g.armMix = clamp01(g.arm * 2.5f);
        if (l.dust > 0 && g.rd < 1.4f) dust(l, g);
        if (fp < 0.5f * KNOT_CELL) knots(l, g);
        if (detail > 0) {
            g.star *= 1 + detail * 0.45f * Noise.noise(x * 46f, bs * 46f, 9.1f, l.seed + 41) * (1 - smooth(0.25f, 0.5f, fp / qs * 46f));
            float ring = gauss((rs - 1.08f) / 0.1f) * (0.25f + g.clumps) * (0.5f + 0.5f * g.wave);
            g.star += detail * 0.09f * ring;
            g.armMix = Math.max(g.armMix, clamp01(detail * ring * 1.5f));
            if (fp < 0.5f * GAS_CELL) gasRegions(l, g);
        }
    }

    private static void dust(SkyGenerator.Layer l, Parts g) {
        float x = g.x, bd = g.bd, rd = g.rd, fp = g.fp, qd = g.qd, twist = g.twist, detail = g.detail;
        float thetaD = rd > 0 ? (float) Math.atan2(bd, x) : 0f;
        float lane = 0.5f + 0.5f * (float) Math.cos(2 * (thetaD - twist * (float) Math.log(rd + 0.05f)) + 1.4f * g.warp + 0.7f);
        lane *= lane;
        float clump = Noise.fbmSoft(x * 6f, bd * 6f, 1.7f, l.seed + 2, 5, fp / qd * 6f) * 0.5f + 0.5f;
        float density = (1 - smooth(0.9f, 1.4f, rd)) * (0.9f * (float) Math.exp(-rd / 0.45f) * (0.5f + clump)
                + (float) Math.exp(-rd / 0.5f) * 2f * lane * lane * Math.max(0f, 2f * clump - 0.8f));
        g.tau = l.dust * 7f * density / (float) Math.sqrt(qd);
        if (detail > 0) {
            float along = (float) Math.log(rd + 0.05f), phi = thetaD - twist * along;
            float threads = Noise.fbmSoft(DUST_THREADS * (float) Math.cos(phi), DUST_THREADS * (float) Math.sin(phi), 1.6f * along,
                    l.seed + 31, 4, fp / qd * 5f * DUST_THREADS / (rd + 0.1f));
            float fine = Noise.fbmSoft(x * 16f, bd * 16f, 5.1f, l.seed + 32, 3, fp / qd * 16f);
            g.tau *= Math.max(0.2f, 1 + detail * (0.8f * threads + 0.3f * fine));
        }
    }

    private static void knots(SkyGenerator.Layer l, Parts g) {
        float fp = g.fp;
        float gx = g.x / KNOT_CELL, gy = g.y / KNOT_CELL;
        int cx = (int) Math.floor(gx), cy = (int) Math.floor(gy);
        float knots = 0, pink = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int hx = cx + i, hy = cy + j;
                if (Noise.unit(Noise.hash(hx, hy, 0, l.seed + 77)) > 0.5f) continue;
                jitter(gx, gy, hx, hy, l.seed + 78, KNOT_CELL, g.d);
                float dx = g.d[0], dy = g.d[1];
                float big = Noise.unit(Noise.hash(hx, hy, 0, l.seed + 80));
                float radius = 0.003f + 0.006f * big;
                float spread = Math.max(radius, 0.8f * fp);
                float v = (0.15f + 2.5f * big * big * big) * radius / spread * (radius / spread)
                        * (float) Math.exp(-(dx * dx + dy * dy) / (spread * spread));
                knots += v;
                if (Noise.unit(Noise.hash(hx, hy, 0, l.seed + 81)) < 0.35f) pink += v;
            }
        }
        float group = smooth(-0.05f, 0.35f, Noise.noise(g.x * 5f, g.bs * 5f, 2.9f, l.seed + 82));
        float k = g.arm * group * (float) Math.exp(-g.rs / 0.5f) * g.edge * 1.5f * (1 - smooth(0.25f * KNOT_CELL, 0.5f * KNOT_CELL, fp));
        g.knots = knots * k;
        g.pink = pink * k;
    }

    private static void gasRegions(SkyGenerator.Layer l, Parts g) {
        float fp = g.fp;
        float gx = g.x / GAS_CELL, gy = g.y / GAS_CELL;
        int cx = (int) Math.floor(gx), cy = (int) Math.floor(gy);
        float gas = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int hx = cx + i, hy = cy + j;
                if (Noise.unit(Noise.hash(hx, hy, 0, l.seed + 90)) > 0.55f) continue;
                jitter(gx, gy, hx, hy, l.seed + 91, GAS_CELL, g.d);
                float dx = g.d[0], dy = g.d[1];
                float big = Noise.unit(Noise.hash(hx, hy, 0, l.seed + 93));
                float radius = 0.006f + 0.014f * big * big, spread = Math.max(radius, 0.8f * fp);
                float d2 = (dx * dx + dy * dy) / (spread * spread);
                gas += (0.3f + 1.2f * big) * radius / spread * (radius / spread) * ((float) Math.exp(-d2) + 0.25f * (float) Math.exp(-d2 / 9));
            }
        }
        gas *= g.detail * smooth(0.2f, 0.7f, g.arm) * (float) Math.exp(-g.rs / 0.75f) * g.edge * 1.3f
                * (1 - smooth(0.25f * GAS_CELL, 0.5f * GAS_CELL, fp));
        g.gasRegions = gas;
    }

    private static void jitter(float gx, float gy, int hx, int hy, int seed, float cell, float[] out) {
        out[0] = (gx - hx - 0.2f - 0.6f * Noise.unit(Noise.hash(hx, hy, 0, seed))) * cell;
        out[1] = (gy - hy - 0.2f - 0.6f * Noise.unit(Noise.hash(hx, hy, 0, seed + 1))) * cell;
    }

    private static void shells(SkyGenerator.Layer l, Parts g) {
        float x = g.x, y = g.y, detail = g.detail;
        float rb = (float) Math.sqrt(x * x + y * y / 0.64f);
        float rh = (float) Math.sqrt(x * x / 0.72f + y * y);
        g.bulge = 1.8f * (float) Math.exp(-5 * Math.sqrt(rb)) + HALO * (float) Math.exp(-3.2f * Math.sqrt(rh)) * (1 - smooth(1.5f, 3f, g.rr));
        if (detail <= 0) return;
        float thH = (float) Math.atan2(y, x);
        for (int k = 0; k < 3; k++) {
            float radius = 1.25f + 0.36f * k;
            float toward = smooth(0.45f, 0.95f, (float) Math.cos(thH - (k % 2) * (float) Math.PI - 0.3f * k));
            float rsh = rh * (1 + 0.07f * Noise.noise(thH * 2f, k, 1f, l.seed + 50));
            float patchy = 0.6f + 0.6f * Noise.noise(x * 5f, y * 5f, k + 3f, l.seed + 51);
            g.bulge += detail * toward * patchy * (float) Math.exp(-Math.max(radius - rsh, 0f) / 0.1f) * (1 - smooth(radius, radius + 0.05f, rsh))
                    * (0.011f - 0.003f * k);
        }
        clusters(l, g);
        stream(l, g);
    }

    private static void nucleus(Parts g) {
        float rr = g.rr, rn = Math.max(0.006f, g.fp);
        float nucleus = 2.5f * (0.006f / rn) * (0.006f / rn) * (float) Math.exp(-rr * rr / (rn * rn)) + 0.12f / (1 + rr * rr / 0.0009f);
        nucleus *= 1 + 0.5f * g.detail;
        if (g.motion > 0) nucleus *= 1 + g.motion * (0.16f * wave(g.time * (1320f / 3600f)) + 0.1f * wave(g.time * (3384f / 3600f)));
        g.nucleus = nucleus;
    }

    private static void jetsAndLobes(SkyGenerator.Layer l, Parts g) {
        float[] jetColor = g.jetColor, lobeColor = g.lobeColor;
        for (int c = 0; c < 3; c++) {
            jetColor[c] = l.color3[c];
            lobeColor[c] = LOBE[c];
        }
        g.jet = 0;
        g.clear = 0;
        g.lobe = 0;
        g.cool = 0;
        g.gas = 0;
        if (l.jets <= 0) return;
        float x = g.x, y = g.y, fp = g.fp, detail = g.detail, motion = g.motion, time = g.time;
        float side = y < 0 ? -1f : 1f;
        float reach = JET_LENGTH * (0.3f + 0.7f * g.si);
        float t = Math.abs(y) / reach;
        float dx = x - side * 0.12f * t * t - 0.03f * t * Noise.noise(t * 5f, side * 3.1f, 0.6f, l.seed + 502);
        float beam = side > 0 ? 1f : 0.3f + 0.15f * detail;
        g.clear = side > 0 ? smooth(0.02f, 0.12f, t) : 0f;
        float width = 0.005f + 0.03f * t;
        float spread = Math.max(width, 0.8f * fp);
        float fade = 1 - smooth(0.25f, 0.5f, 16f / reach * fp);
        float knotNoise = motion > 0 ? loop(t * 16f, turns(130, motion, time), side * 7.3f, l.seed + 501)
                : Noise.noise(t * 16f, side * 7.3f, 1.7f, l.seed + 501);
        float knot = Math.max(0f, 0.55f + 0.7f * fade * knotNoise);
        float tip = 1 - smooth(0.6f, 1.05f, t);
        float core = (float) Math.exp(-dx * dx / (spread * spread));
        float jet = 0;
        if (detail > 0) {
            float sway = loop(t * 9f, turns(73, motion, time), side * 4.7f, l.seed + 505);
            float cross = loop(t * 13f, turns(106, motion, time), side * 2.9f, l.seed + 506);
            float shock = Math.max(0f, loop(t * 11f, turns(89, motion, time), side * 1.9f, l.seed + 507));
            float dm = dx - detail * 1.6f * width * sway * fade, ds = dx + detail * 2.2f * width * cross * fade;
            float thin = Math.max(0.6f * width, 0.8f * fp);
            core = (float) Math.exp(-dm * dm / (spread * spread))
                    + detail * 0.45f * 0.6f * width / thin * (float) Math.exp(-ds * ds / (thin * thin));
            knot *= 1 + detail * 4f * shock * shock * fade * (1 - smooth(0.5f, 0.95f, t));
            jet = detail * 0.12f * beam * (float) Math.exp(-dx * dx / (9 * spread * spread)) / (1 + 3 * t) * tip;
            float start = 1 - smooth(0f, 0.3f, t), end = 0.6f * smooth(0.55f, 1f, t);
            for (int c = 0; c < 3; c++) {
                float hot = l.color3[c] + (1 - l.color3[c]) * 0.7f * start;
                jetColor[c] += detail * (hot + (JET_END[c] - hot) * end - l.color3[c]);
            }
        }
        jet += 1.4f * beam * width / spread * core * knot / (1 + 3 * t) * tip;
        float drift = motion > 0 ? 0.8f * wave(turns(10, motion, time)) : 0f;
        float turb = Noise.fbmSoft(x * 2.4f, y * 2.4f, side * 5.1f + drift, l.seed + 601, 7, fp * 2.4f);
        float thread = 1 - Math.abs(turb);
        thread *= thread;
        thread *= thread;
        float lx = x - side * 0.19f, ly = (y - side * reach * 1.3f) / 1.3f;
        float dl = (float) Math.sqrt(lx * lx + ly * ly) / (0.4f * reach) + 0.4f * turb;
        float sx = x - side * 0.14f, sy = y - side * reach * 0.85f;
        float bend = Noise.noise(x * 3f, y * 3f, side * 1.7f, l.seed + 603);
        float shell = 0.5f + 0.5f * (float) Math.cos((float) Math.sqrt(sx * sx + sy * sy) / (LOBE_RING * reach) * 6.2831853f + 2.5f * bend);
        shell *= shell * smooth(-0.15f, 0.25f, Noise.noise(x * 4f, y * 4f, side * 2.3f, l.seed + 604))
                * (1 - smooth(0.12f, 0.25f, fp / (LOBE_RING * reach)));
        float hx = x - side * 0.12f, hy = y - side * reach;
        float hot = 0.25f * (float) Math.exp(-(hx * hx + hy * hy) / 0.0016f);
        float body = Math.max(0.08f, 0.2f + 0.35f * turb + 0.6f * thread) * (0.5f + 1.6f * shell);
        float lobe = ((float) Math.exp(-2 * dl * dl) * body * 0.35f + hot) * l.jets;
        g.cool = 0.4f * (1 - smooth(0.1f, 0.9f, dl));
        float gas = 0.08f * thread * (float) Math.exp(-Math.abs(dx) / (0.08f + 0.15f * t)) * smooth(0.1f, 0.4f, t) * (1 - smooth(0.9f, 1.3f, t));
        jet *= l.jets;
        gas *= l.jets;
        if (detail > 0) {
            float far = side > 0 ? 1f : 0.6f, strength = detail * l.jets * far;
            float fil = 1 - Math.abs(Noise.fbmSoft(x * 3.2f, y * 3.2f, side * 4.2f + drift, l.seed + 611, 6, fp * 3.2f));
            fil *= fil * fil;
            fil *= fil;
            lobe += detail * l.jets * ((float) Math.exp(-1.6f * dl * dl) * fil * 0.3f + gauss((dl - 0.95f) / 0.2f) * (0.015f + 0.09f * thread));
            float ember = detail * 0.55f * smooth(0.5f, 1.1f, dl);
            for (int c = 0; c < 3; c++) lobeColor[c] += (LOBE_RIM[c] - LOBE[c]) * ember;
            float spot = 0.0005f + fp * fp, h2 = (hx * hx + hy * hy) / spot;
            float hotSpot = strength * (0.9f * 0.0005f / spot * (float) Math.exp(-h2) + 0.1f / (1 + h2 / 8));
            float bx = x - side * 0.12f, by = y - side * (reach - 0.08f), br = (float) Math.sqrt(bx * bx + by * by);
            float ahead = smooth(0.45f, 0.95f, by * side / Math.max(br, 1e-4f));
            float thin = Math.max(0.014f, 0.8f * fp);
            float bow = strength * 0.13f * 0.014f / thin
                    * gauss((br - 0.19f - 0.02f * Noise.noise(bx * 6f, by * 6f, side * 2f, l.seed + 612)) / thin)
                    * ahead * (0.5f + 0.7f * thread);
            float angle = Math.abs(dx) / (Math.abs(y) + 0.03f);
            float cone = strength * 0.2f * (1 - smooth(0.28f, 0.62f, angle)) * (float) Math.exp(-Math.abs(y) / 0.32f)
                    * smooth(0.04f, 0.14f, Math.abs(y)) * (0.35f + 0.9f * thread);
            for (int c = 0; c < 3; c++) g.extra[c] += hotSpot * HOT_SPOT[c] + bow * BOW_SHOCK[c] + cone * ION_CONE[c];
        }
        g.jet = jet;
        g.lobe = lobe;
        g.gas = gas;
    }

    private static void compose(SkyGenerator.Layer l, Parts g, float[] out) {
        float detail = g.detail, tau = g.tau, bulge = g.bulge, gasRegions = g.gasRegions;
        float s = 0.8f - g.y * 6f * g.si / Math.max(g.ci, 0.25f);
        float behind = 0.5f + 0.5f * s / (float) Math.sqrt(1 + s * s);
        float bright = Math.max(l.alpha1, l.alpha2), max = 0;
        float graded = smooth(0.03f, 0.9f, g.rr), back = detail * 0.55f * tau * (float) Math.exp(1 - tau);
        float pale = clamp01(gasRegions);
        for (int c = 0; c < 3; c++) {
            float extinction = tau * DUST_REDDENING[c];
            float through = (float) Math.exp(-extinction), mixed = 1 / (1 + 0.5f * extinction);
            float disc = l.color2[c] + (l.color1[c] - l.color2[c]) * g.armMix;
            float bulgeColor = l.color2[c] * (1 + detail * (BULGE_CORE[c] + (BULGE_EDGE[c] - BULGE_CORE[c]) * graded - 1));
            float taken = bulge * bulgeColor * behind * (1 - through);
            float v = bulge * bulgeColor * (1 - behind * (1 - through)) + 0.9f * g.star * disc * mixed
                    + ((g.knots - g.pink) * l.color1[c] + g.pink * HALPHA[c] + gasRegions * (HALPHA[c] + (GAS_CORE[c] - HALPHA[c]) * pale)) * mixed
                    + g.nucleus * (float) Math.sqrt(through) * NUCLEUS[c]
                    + g.jet * g.jetColor[c] * (through + (1 - through) * g.clear)
                    + g.lobe * (g.lobeColor[c] + (l.color3[c] - g.lobeColor[c]) * g.cool)
                    + g.gas * l.color3[c] + taken * back * DUST_GLOW[c] + g.extra[c];
            out[c] = v * bright;
            max = Math.max(max, out[c]);
        }
        float a = Math.min(1f, max);
        for (int c = 0; c < 3; c++) out[c] /= Math.max(a, 1e-6f);
        out[3] = a;
    }

    private static float turns(float perHour, float motion, float time) {
        return (float) Math.floor(perHour * motion + 0.5f) * time / 3600f;
    }

    private static float loop(float u, float turns, float lane, int seed) {
        double a = u / LOOP - 2 * Math.PI * (turns - Math.floor(turns));
        return Noise.noise(LOOP * (float) Math.cos(a), LOOP * (float) Math.sin(a), lane, seed);
    }

    private static void clusters(SkyGenerator.Layer l, Parts g) {
        float fp = g.fp;
        if (fp >= 0.5f * CLUSTER_CELL) return;
        float gx = g.x / CLUSTER_CELL, gy = g.y / CLUSTER_CELL;
        int cx = (int) Math.floor(gx), cy = (int) Math.floor(gy);
        float sum = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int hx = cx + i, hy = cy + j;
                float rc = (float) Math.sqrt((hx + 0.5f) * (hx + 0.5f) + (hy + 0.5f) * (hy + 0.5f)) * CLUSTER_CELL;
                if (rc < 0.22f || Noise.unit(Noise.hash(hx, hy, 0, l.seed + 941)) > 0.8f * (float) Math.exp(-rc / 0.7f)) continue;
                jitter(gx, gy, hx, hy, l.seed + 942, CLUSTER_CELL, g.d);
                float dx = g.d[0], dy = g.d[1];
                float wide = Math.max(0.0035f, 0.75f * fp), d2 = (dx * dx + dy * dy) / (wide * wide);
                sum += (0.1f + 0.3f * Noise.unit(Noise.hash(hx, hy, 0, l.seed + 944))) * (0.0035f / wide) * (0.0035f / wide)
                        * ((float) Math.exp(-d2) + 0.12f / (1 + d2 / 5) * (float) Math.exp(-d2 / 40));
            }
        }
        sum *= g.detail * (1 - smooth(0.25f * CLUSTER_CELL, 0.5f * CLUSTER_CELL, fp));
        for (int c = 0; c < 3; c++) g.extra[c] += sum * NUCLEUS[c];
    }

    private static void stream(SkyGenerator.Layer l, Parts g) {
        float x = g.x, y = g.y, fp = g.fp, detail = g.detail;
        float cos = (float) Math.cos(STREAM_TURN), sin = (float) Math.sin(STREAM_TURN);
        float ux = (cos * x + sin * y) / STREAM_LONG, uy = -sin * x + cos * y;
        float e = (float) Math.sqrt(ux * ux + uy * uy), th = (float) Math.atan2(uy, ux);
        float a = (th - STREAM_HEAD) / (float) (2 * Math.PI);
        a -= (float) Math.floor(a);
        float wide = 0.03f + 0.1f * a;
        float stream = detail * 0.048f * gauss((e - 1) / wide) * (1 - smooth(0.05f, 0.75f, a)) * 0.03f / wide
                * (0.55f + 0.6f * Noise.noise(th * 5f, e * 6f, 2f, l.seed + 821));
        float dx = (ux - (float) Math.cos(STREAM_HEAD)) * STREAM_LONG, dy = uy - (float) Math.sin(STREAM_HEAD);
        float point = Math.max(0.008f, fp);
        float dwarf = detail * (0.16f * (float) Math.exp(-Math.sqrt(dx * dx + 2.25f * dy * dy) / 0.035f)
                + 0.3f * (0.008f / point) * (0.008f / point) * gauss((float) Math.sqrt(dx * dx + dy * dy) / point));
        for (int c = 0; c < 3; c++) g.extra[c] += stream * STREAM[c] + dwarf * l.color2[c];
    }

    private static void supernova(SkyGenerator.Layer l, Parts g) {
        float motion = g.motion, time = g.time;
        float slots = (float) Math.floor(8 + 72 * motion + 0.5f), period = 3600f / slots;
        float slot = Math.min(slots - 1, (float) Math.floor(time / period)), age = time - slot * period;
        float rise = smooth(0f, 0.4f, age) * (float) Math.exp(-Math.max(age - 0.4f, 0f) / 1.6f);
        if (rise < 1e-4f) return;
        float a = 6.2831853f * Noise.unit(Noise.hash((int) slot, 3, 0, l.seed + 701));
        float r = 0.25f + 0.6f * Noise.unit(Noise.hash((int) slot, 3, 0, l.seed + 702));
        float dx = g.x - r * (float) Math.cos(a), dy = g.y - r * (float) Math.sin(a) * g.qs;
        float wide = Math.max(0.006f, g.fp), d2 = (dx * dx + dy * dy) / (wide * wide);
        float v = 2.5f * rise * (0.006f / wide) * (0.006f / wide) * ((float) Math.exp(-d2) + 0.04f / (1 + d2 / 9));
        for (int c = 0; c < 3; c++) g.extra[c] += v * SUPERNOVA[c];
    }
}
