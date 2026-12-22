package dev.albedo.core.sky;

import java.util.Arrays;

import static dev.albedo.core.sky.SkyMath.TAU;
import static dev.albedo.core.sky.SkyMath.exp;
import static dev.albedo.core.sky.SkyMath.fract;
import static dev.albedo.core.sky.SkyMath.length;
import static dev.albedo.core.sky.SkyMath.smooth;
import static dev.albedo.core.sky.SkyMath.wave;

final class EclipseCorona {
    static final float REACH = 4.8f;
    static final float BEND_SOFT = 0.3f;
    private static final int SHEETS = 14;
    static final int ARCADE = 10, OCTAVES = 10, LOOP = 32;
    static final float PLEATS = 3.4f;
    static final int KNOTS = 50;
    static final float KNOT_LONG = 0.3f;
    static final float[] GILD = {0.3f, -0.95f}, SHADE = {0.88f, 0.93f, 1.06f};
    // Foot angle, half width, bend, convergence. Sheet 0: short straight rays all around; from ARCADE on: arcades of closed loops.
    static final float[][] PLACE = {
        {0.35f, 9f, 0.1f, 0f},
        {0.62f, 0.85f, 0.6f, 0.5f},
        {2.62f, 0.42f, 0.85f, 0.1f},
        {3.3f, 0.75f, 0.9f, 0.3f},
        {2.92f, 0.3f, 1.4f, 0.12f},
        {3.52f, 0.34f, 1f, 0.15f},
        {3.92f, 0.15f, 0.8f, 0.4f},
        {0.27f, 0.5f, 0.84f, 0.38f},
        {0.76f, 0.3f, 0.35f, 0.2f},
        {1.27f, 0.46f, 0.16f, 0.12f},
        {2.02f, 0.21f, 0.05f, 1.2f},
        {5.62f, 0.17f, -0.08f, 1.2f},
        {0.02f, 0.15f, 0.1f, 1.2f},
        {4.36f, 0.13f, 0.1f, 1.2f}};
    // Reach (arcades: height over half width), gain, warmth, curl at the far end.
    static final float[][] LOOK = {
        {1f, 0f, 0.05f, 0f},
        {1.5f, 0.4f, 0.12f, 0f},
        {3.4f, 0.2f, 0.12f, 0f},
        {1.3f, 0.55f, 0.05f, 0f},
        {4f, 0.78f, 0.1f, 0.06f},
        {2.8f, 0.68f, 0.1f, 0f},
        {1f, 0.7f, 0.1f, 0.9f},
        {4.4f, 0.84f, 0.14f, -0.035f},
        {1.8f, 0.45f, 0.1f, 0f},
        {3.9f, 0.84f, 0.05f, 0f},
        {1.6f, 0.75f, 0.1f, 0f},
        {1.6f, 0.75f, 0.1f, 0f},
        {1.6f, 0.75f, 0.1f, 0f},
        {1.6f, 0.75f, 0.1f, 0f}};
    // Cells around the limb, cells per unit of log radius, loops per hour, how far it bends the lines of the finer ones.
    static final float[][] OCTAVE = {
        {15f, 1.5f, 0f, 0.2f},
        {25f, 1f, 7f, 0f},
        {41f, 3f, 18f, 0.06f},
        {69f, 1.5f, 10f, 0f},
        {97f, 7f, 38f, 0.018f},
        {190f, 1.6f, 13f, 0f},
        {410f, 1.8f, 15f, 0f},
        {830f, 2.2f, 17f, 0f},
        {1477f, 3.2f, 20f, 0f},
        {3079f, 3.6f, 22f, 0f}};
    // What the octaves of the gas do.
    private static final int OPEN = 0, BROAD = 1, CLOUD = 2, STRAND = 3, PUFF = 4, HAIR = 5;
    private static final ThreadLocal<Parts> PARTS = ThreadLocal.withInitial(Parts::new);

    private static final class Parts {
        float r, rr, x0, theta, gild, fp, tall;
        float detail, motion, time;
        int seed;
        float bend, bendSlope;
        float[] silver;
        final float[] amber = new float[3], light = new float[3];
        final float[] jitter = new float[4], wave = new float[3];
        // The sheet that is drawn now.
        boolean rays, arcade;
        int key;
        float x, near, wide, reach, phase, level, foot, lay, line, base;
        float tilt, wisp, fine, edge, h, shape;
        float body, warm, shade, knot;
        final float[] gas = new float[OCTAVES];
    }

    private EclipseCorona() {}

    // tall: how much longer the footprint is along the radius than across it.
    static void light(float x, float y, float fp, float tall, float detail, float motion, float time, int seed, float[] inner,
            float[] outer, float[] out) {
        Arrays.fill(out, 0f);
        float r = length(x, y);
        if (r > REACH || r < 0.96f - 2 * fp) return;
        Parts g = PARTS.get();
        float rr = Math.max(r, 1f), x0 = (float) Math.log(rr);
        g.r = r;
        g.rr = rr;
        g.x0 = x0;
        g.gild = (x * GILD[0] + y * GILD[1]) / rr;
        g.fp = fp;
        g.tall = tall;
        g.detail = detail;
        g.motion = motion;
        g.time = time;
        g.seed = seed;
        g.silver = inner;
        // A seed may turn the corona a little or by half a turn, but never lays a plume along the row of phases.
        float[] pose = g.jitter;
        jitter(seed, 90, pose);
        g.theta = (float) Math.atan2(y, x) - ((pose[0] > 0 ? 0.32f : 0.1f) * pose[0] + (Math.abs(pose[1]) > 0.3f ? 0.5f * TAU : 0f));
        float soft = x0 + BEND_SOFT;
        g.bend = x0 * x0 / soft;
        g.bendSlope = x0 * (soft + BEND_SOFT) / (soft * soft);
        float brightest = Math.max(outer[0], Math.max(outer[1], Math.max(outer[2], 1e-3f)));
        for (int c = 0; c < 3; c++) {
            g.amber[c] = (float) Math.log(Math.max(outer[c] / brightest, 1e-3f));
            g.light[c] = 0;
        }
        // A little rosier than the gold itself, because dim yellow reads as olive.
        g.amber[2] *= 0.84f;
        // Back to front.
        for (int s = 0; s < SHEETS; s++) sheet(g, s);
        float shoulder = 1 + 0.16f * g.light[1];
        float r2 = rr * rr, out2 = 1 - smooth(1f, REACH, r), gilded = smooth(-0.2f, 1f, g.gild) * 0.7f;
        float glow = 0.6f / (r2 * r2 * r2 * r2) + 0.02f * out2 * out2 / r2, end = 1 - smooth(2.4f, REACH, r);
        for (int c = 0; c < 3; c++) out[c] = (g.light[c] / shoulder + inner[c] * exp(gilded * g.amber[c]) * glow) * end;
    }

    private static void sheet(Parts g, int s) {
        float[] place = PLACE[s], look = LOOK[s], jitter = g.jitter;
        jitter(g.seed, s, jitter);
        g.key = g.seed * 101 + s * 1009;
        g.rays = s == 0;
        g.arcade = s >= ARCADE;
        float x = g.x0, wide = place[1] * (1 + 0.35f * jitter[1]), curve = place[2] * (1 + 0.3f * jitter[2]);
        float d = g.theta - place[0] - 0.14f * jitter[0] - curve * g.bend - look[3] * x * x * x * x;
        d -= TAU * (float) Math.floor(d / TAU + 0.5f);
        float reach = look[0] * (1 + 0.3f * jitter[3]);
        if (g.rays) {
            float up = 0.5f + 0.5f * (float) Math.cos(d - 1.85f), down = 0.5f + 0.5f * (float) Math.cos(d - 4.6f);
            reach = 0.4f + 1.5f * up * up * up + 1.1f * down * down * down;
        }
        float squeeze = exp(place[3] * g.bend), foot = d * squeeze;
        if (Math.abs(foot) > (g.arcade ? wide : 1.5f * wide) || g.r > 1 + 1.8f * reach) return;
        float slope = (place[3] * d - curve) * g.bendSlope - 4 * look[3] * x * x * x;
        float line = g.fp * squeeze / g.rr * (float) Math.sqrt(1 + g.tall * g.tall * slope * slope) / TAU;
        float phase = Noise.unit(Noise.hash(s, 9, 0, g.seed));
        if (g.arcade) {
            // Field lines over a dipole: level is 0 at the middle of the base and 1 on the open lines at the sides.
            float u = 0.25f * TAU * foot / wide, fall = exp(-0.25f * TAU * x / (wide * reach));
            g.level = 1 - (float) Math.cos(u) * fall;
            foot = 2.5f * wide * g.level;
            line *= 0.625f * TAU;
            x = 0.16f * u;
        } else {
            // Slow transverse waves that run outward along the lines.
            float sway = g.rays ? 0.006f * (float) Math.sin(TAU * (turns(g, 180) - 0.8f * x) + 5 * d)
                    : 0.028f * wave(turns(g, 140) + phase - 0.55f * x + 0.25f * foot)
                            + 0.017f * wave(turns(g, 231) + 0.37f - phase - 1.1f * x - 0.6f * foot);
            foot += sway * x * squeeze;
        }
        g.x = x;
        g.near = Math.min(x, 1f);
        g.wide = wide;
        g.reach = reach;
        g.phase = phase;
        g.foot = foot;
        g.lay = foot;
        g.line = line;
        g.base = line;
        lines(g);
        if (g.shape > 0) paint(g, look);
    }

    // The gas along the field lines in ever finer octaves. The coarse ones bend the lines for those after them.
    private static void lines(Parts g) {
        float phase = g.phase, x = g.x, base = g.base, foot = g.foot;
        float lane = 1.3f * (float) Math.sin(5 * foot + 9 * phase) + 0.9f * (float) Math.sin(11 * foot + 23 * phase) + 16;
        float laneSlope = 6.5f * (float) Math.cos(5 * foot + 9 * phase) + 9.9f * (float) Math.cos(11 * foot + 23 * phase);
        // How the lines are stretched by the bends: slopes of foot across and along the lines, for the footprint.
        float along = g.fp * g.tall / (g.rr * TAU), slopeA = 1, slopeB = 0, fine = 0;
        // The bend levels off, or the far lines would fold back over themselves like marble.
        float give = g.rays || g.arcade ? 0.25f * (g.rays ? x : 1f) : 0.55f * x / (0.55f + x);
        float[] wave = g.wave, gas = g.gas;
        Arrays.fill(gas, 0f);
        g.tilt = 0;
        g.wisp = 0;
        g.shape = 0;
        for (int o = 0; o < OCTAVES; o++) {
            float[] k = OCTAVE[o];
            // The finer octaves cannot bring this point back into the sheet.
            if (o == 3 && !g.arcade && !g.rays && Math.abs(across(g)) > 1 + 0.2f * g.near) return;
            if (o == 6) {
                outline(g);
                if (g.shape <= 0) return;
            }
            float clear = 1 - smooth(0.25f, 0.6f, (o > 5 ? 1.5f : 1f) * g.line * k[0]);
            if (clear <= 0) {
                if (o < 6) continue;
                break;
            }
            noise(g.foot * k[0] / TAU, k[1] * x + lane - LOOP * turns(g, k[2]), (int) k[0], g.key + o, wave);
            float n = clear * wave[0], waveA = clear * wave[1] * k[0] / TAU, waveB = clear * wave[2], push = k[3] * give;
            float rise = waveA * slopeA + waveB * laneSlope;
            gas[o] = n;
            if (push > 0) {
                g.foot += push * n;
                slopeA += push * rise;
                slopeB += push * (waveA * slopeB + waveB * k[1]);
                g.line = Math.max(base, (float) Math.sqrt(base * base * slopeA * slopeA + along * along * slopeB * slopeB));
            }
            if (o == 1 || o == 2) g.tilt += (o == 1 ? 0.35f : 0.12f) * rise;
            if (o > 4 || o == 3 && !g.rays) {
                // Thin bright lines where the noise crosses zero, in place of an even wave.
                float thread = (exp(-6 * (float) Math.sqrt(n * n + g.line * g.line * k[0] * k[0])) - 0.36f)
                        * clear * (o == 3 ? 0.6f : 0.85f);
                if (o == 3) g.wisp = thread;
                else fine += o < (g.rays ? 7 : 5) ? n : thread;
            }
        }
        g.tilt = base * Math.abs(PLEATS * (0.45f + 0.55f * slopeA) + g.tilt);
        slopeA *= slopeA;
        // Where the gas turns across the flow the threads dissolve, else they would show as the grain of wood.
        g.fine = fine * (1.05f * slopeA / (slopeA + 0.35f * slopeB * slopeB + 0.05f));
    }

    // Place across the sheet: -1 and 1 at its edges.
    private static float across(Parts g) {
        return (0.6f * g.lay + 0.4f * g.foot) / g.wide + 0.2f * g.gas[BROAD] + 0.08f * g.gas[CLOUD];
    }

    // How dense the sheet is here, from its edges and its height.
    private static void outline(Parts g) {
        float[] gas = g.gas;
        float broad = gas[BROAD], cloud = gas[CLOUD], strand = gas[STRAND], hair = gas[HAIR];
        g.edge = across(g) + (0.04f + 0.1f * g.near) * (strand + hair);
        g.h = (exp(g.x) - 1) / (g.reach * Math.max(g.rays ? 1 + 0.7f * strand + 0.5f * hair + 0.6f * broad
                : 1 + 0.35f * gas[OPEN] + 0.5f * broad + 0.12f * strand + 0.15f * cloud + 0.14f * hair, 0.1f));
        if (g.arcade) {
            g.shape = smooth(0f, 0.25f, g.level) * exp(-3 * g.x0 / (g.wide * g.reach))
                    * (1 - smooth(0.5f, 0.92f, g.level + 0.12f * strand));
            return;
        }
        float fade = 1 - smooth(g.rays ? -0.5f : -0.1f, 1f, g.h);
        float hemEnd = -0.62f + 0.42f * g.near + 6 * (g.line / g.wide + 0.5f * g.base * Math.abs(g.tilt));
        g.shape = fade * fade * (g.rays ? fade : smooth(-0.98f, hemEnd, g.edge) * (1 - smooth(0f, 1f, g.edge)));
    }

    // Lays the light of the sheet over that of the sheets behind it.
    private static void paint(Parts g, float[] look) {
        float[] gas = g.gas;
        g.knot = knot(g);
        g.shade = 0;
        if (g.rays) {
            g.body = g.shape * exp(1.5f * gas[STRAND] + 2.2f * g.detail * g.fine + 1.2f * gas[BROAD]);
            // The beads at the lower right gild the rays above them.
            g.warm = 0.05f + 0.35f * g.h + 0.6f * smooth(0.2f, 1f, g.gild);
        } else if (g.arcade) {
            g.body = g.shape * look[1] * exp(1.2f * gas[STRAND] + 1.5f * gas[CLOUD] + 1.3f * gas[PUFF] + 2.8f * g.detail * g.fine);
            g.warm = look[2];
        } else {
            silk(g, look);
        }
        float body = g.body + 4 * g.knot * g.shape * (g.rays ? 0.5f : look[1]), warm = g.warm + 0.08f * Math.min(g.knot, 1f);
        // Dim gold would read as brown.
        warm = Math.max(warm * (0.35f + 0.65f * smooth(0.05f, 0.65f, body)), 0f);
        float behind = 1 - 0.3f * Math.min(body, 1f);
        for (int c = 0; c < 3; c++) {
            g.light[c] = g.light[c] * behind + body * g.silver[c] * exp(warm * g.amber[c]) * (1 + g.shade * (SHADE[c] - 1));
        }
    }

    // Pleats of the sheet: a hard bright hem on one side, a long soft fall on the other.
    private static void silk(Parts g, float[] look) {
        float[] gas = g.gas;
        float open = gas[OPEN], broad = gas[BROAD], cloud = gas[CLOUD], strand = gas[STRAND], x = g.x;
        float u = PLEATS * (0.45f * g.lay + 0.55f * g.foot) + 0.35f * broad + 0.12f * cloud + 0.04f * strand + 40 + 7 * g.phase;
        float pleat = (float) Math.floor(u), hem = Math.max(0.16f, 12 * g.tilt);
        float one = Noise.unit(Noise.hash((int) pleat, 3, 0, g.key));
        u -= pleat;
        float smoke = 0.65f * cloud + 0.7f * gas[PUFF];
        float drape = (0.35f + 0.9f * one) * (1 - u) * (0.62f + 0.08f / (float) Math.sqrt(u + 0.03f)) * smooth(0f, hem, u);
        // Pleats squeezed below a pixel blend into their mean.
        drape += (0.35f - drape) * smooth(0.2f, 0.6f, TAU * g.tilt);
        float silk = 0.3f + 0.75f * smooth(-0.3f, 0.4f, open + 0.3f * cloud) + 0.8f * smooth(0.4f, 0.9f, g.h);
        float gap = 0.75f * smooth(0.08f, 0.4f, -open - 0.25f * broad + 0.25f * (x - 0.9f)) * smooth(0.1f, 0.5f, x)
                * smooth(-0.8f, -0.4f, g.edge);
        float rim = exp(-2.5f * Math.max(g.edge + 0.9f, 0f));
        // The thinner the gas, the more it falls apart into threads.
        float threads = silk * (0.2f * strand + 1.8f * g.wisp * (1 + 1.5f * broad) + 0.2f * gas[HAIR] + 3 * g.detail * g.fine)
                * (1 + 0.3f * (1 - g.shape));
        float body = 1.05f * exp(0.8f * broad + 1.8f * smoke + 0.65f * threads);
        float lit = (0.4f * drape + 0.22f * rim) * exp(0.9f * smoke + threads), share = lit / (lit + body);
        g.body = (body + lit) * g.shape * look[1] * (1.25f + 0.75f * smooth(0.2f, 1.3f, x)) * (1 - gap);
        g.knot *= (1 - gap) * (0.5f + drape);
        g.shade = (1 - smooth(0.15f, 0.6f, share)) * smooth(0.05f, 0.4f, x);
        g.warm = look[2] + 0.62f * smooth(0.1f, 2f, g.rr - 1) * (0.8f + 0.45f * share) + 0.12f * cloud;
    }

    // Knots of plasma on the lines, a blunt head and a soft tail.
    private static float knot(Parts g) {
        float cell = TAU / KNOTS, knotX = g.foot / cell, knotY = g.x / KNOT_LONG + LOOP * (1 - turns(g, 19)) + 9 * g.phase;
        float column = (float) Math.floor(knotX), row = (float) Math.floor(knotY);
        int spot = Noise.hash(Noise.repeat((int) column, KNOTS), Noise.repeat((int) row, LOOP), 2, g.key);
        if (spot >>> 24 >= 110) return 0;
        float grain = ((spot >>> 16) & 255) / 255f, thin = 0.005f + 0.01f * grain * grain;
        float blur = 0.8f * g.line * TAU;
        float across = (knotX - column - 0.35f - 0.3f * (spot & 255) / 255f) * cell;
        float ahead = (knotY - row - 0.6f - 0.2f * ((spot >>> 8) & 255) / 255f) * KNOT_LONG;
        float wider = length(thin, blur);
        float far = ahead > 0 ? 1.6f * wider : 0.012f + 0.02f * grain + 1.6f * wider;
        return (0.4f + grain) * thin / wider
                * exp(1.4f * g.fine - across * across / (wider * wider) - ahead * ahead / (far * far))
                * g.detail * smooth(0.06f, 0.25f, g.x);
    }

    // Gradient noise that repeats after nx cells across and LOOP cells along, so a whole number of loops per hour closes.
    // out: value, then its slopes across and along.
    private static void noise(float x, float y, int nx, int seed, float[] out) {
        float ix = (float) Math.floor(x), iy = (float) Math.floor(y), fx = x - ix, fy = y - iy;
        int x0 = Noise.repeat((int) ix, nx), y0 = Noise.repeat((int) iy, LOOP);
        int x1 = Noise.repeat(x0 + 1, nx), y1 = Noise.repeat(y0 + 1, LOOP);
        float ux = Noise.fade(fx), uy = Noise.fade(fy);
        int h00 = Noise.hash(x0, y0, 0, seed), h10 = Noise.hash(x1, y0, 0, seed);
        int h01 = Noise.hash(x0, y1, 0, seed), h11 = Noise.hash(x1, y1, 0, seed);
        float x00 = cornerX(h00), x10 = cornerX(h10), x01 = cornerX(h01), x11 = cornerX(h11);
        float y00 = cornerY(h00), y10 = cornerY(h10), y01 = cornerY(h01), y11 = cornerY(h11);
        float a = x00 * fx + y00 * fy, b = x10 * (fx - 1) + y10 * fy;
        float c = x01 * fx + y01 * (fy - 1), d = x11 * (fx - 1) + y11 * (fy - 1);
        float twist = a - b - c + d, both = ux * uy;
        float dx = 30 * fx * fx * (fx - 1) * (fx - 1) * (b - a + uy * twist);
        float dy = 30 * fy * fy * (fy - 1) * (fy - 1) * (c - a + ux * twist);
        out[0] = 1.25f * (a + (b - a) * ux + (c - a) * uy + twist * both);
        out[1] = 1.25f * (x00 + (x10 - x00) * ux + (x01 - x00) * uy + (x00 - x10 - x01 + x11) * both + dx);
        out[2] = 1.25f * (y00 + (y10 - y00) * ux + (y01 - y00) * uy + (y00 - y10 - y01 + y11) * both + dy);
    }

    private static float cornerX(int hash) {
        return (hash >>> 21) / 1023.5f - 1;
    }

    private static float cornerY(int hash) {
        return ((hash >>> 10) & 2047) / 1023.5f - 1;
    }

    // Zero for seed 1, so that seed 1 keeps the hand-made composition.
    private static void jitter(int seed, int slot, float[] out) {
        int a = Noise.hash(slot, 5, 0, seed + 1301), b = Noise.hash(slot, 5, 0, 1302);
        for (int i = 0; i < 4; i++) out[i] = (((a >>> 24 - 8 * i) & 255) - ((b >>> 24 - 8 * i) & 255)) / 256f;
    }

    private static float turns(Parts g, float perHour) {
        return fract(Galaxy.turns(perHour, g.motion, g.time));
    }
}
