package dev.albedo.core.sky;

import static dev.albedo.core.sky.SkyMath.smooth;

/**
 * Java twin of {@code albedoAurora}: a near and a far folded curtain toward the layer center, with a soft lower edge and rays
 * that fade from COLOR_1 up to COLOR_2.
 */
final class Aurora {
    static final float EARTH = 6371f;
    static final float BASE = 100f;
    static final float[] DISTANCE = {160f, 430f};
    static final float[] SKEW = {0.45f, -0.35f};
    static final float FAR_TOP = 0.72f;
    static final float[] GAIN = {1f, 0.2f};
    static final float THICK = 9f;
    // Period in seconds where all waves, ray drifts, and noise rows complete integer cycles (seamless wrap).
    static final float PERIOD = 7200f;
    static final float TURN = (float) (2 * Math.PI / PERIOD);
    static final float[] FOLD_K = {8f, 21f, 43f}, FOLD_AMP = {0.08f, 0.04f, 0.019f}, FOLD_RATE = {23 * TURN, -57 * TURN, 126 * TURN};
    static final float FOLD_REACH = FOLD_AMP[0] + FOLD_AMP[1] + FOLD_AMP[2];
    static final float[] NEAR_K = {5f, 17f}, NEAR_AMP = {22f, 5f}, NEAR_RATE = {-17 * TURN, 46 * TURN};
    static final float LOOP = 0.3f;
    static final int STEPS = 10;
    static final float MAX_AZIMUTH = 1.35f;
    static final float DRIFT = 0.6f;
    static final float EDGE_K1 = 30 * TURN / DRIFT, EDGE_K2 = 76 * TURN / DRIFT;
    // Cell widths (km) chosen so DRIFT * PERIOD is an exact integer number of cells for each ray octave.
    static final float[] RAY_CELL = {40f, 3f, 1.08f, 0.5f, 24f};
    static final int[] RAY_CELLS = {108, 1440, 4000, 8640, 180}, RAY_ROWS = {216, 480, 900, 1800, 144};
    static final int PART_ROWS = 29, LIGHT_ROWS = 72;
    private static final ThreadLocal<Ribbon> VIEW = ThreadLocal.withInitial(Ribbon::new);
    static final float SHORT = 0.15f;
    static final float SOFT = 9f;
    static final float SKIRT = 8f;
    static final float TOP = 3.4f;
    static final float BAND = 8f;
    static final float GAP = 0.6f;
    static final float EDGE_ON = 2.5f;
    /** The largest swing of the drift to both sides and the largest rise, in radians. */
    static final double SWAY = Math.toRadians(12), RISE = Math.toRadians(14);

    private Aurora() {}

    /** The seconds of the curtains for each second, where a speed of 50 percent is 1 and the double of it is four times as fast. */
    static double rate(float speed) { return 4.0 * speed * speed; }

    static float clock(double seconds) { return (float) (seconds - PERIOD * Math.floor(seconds / PERIOD)); }

    /** How far the curtains went around the sky and up at a time of their clock, in radians. Both are 0 at 0 and after a period. */
    static double[] path(int seed, float t) {
        boolean east = Noise.unit(Noise.hash(0, 0, 3, seed + 801)) < 0.5f;
        double turns = 3 + pick(1, seed, 2), sway = pick(2, seed, 5) + 5, rise = pick(3, seed, 5) + 6, phase = 2 * Math.PI * pick(4, seed, 64) / 64;
        double around = turns * t * TURN + SWAY * (Math.sin(sway * t * TURN + phase) - Math.sin(phase));
        return new double[]{east ? around : -around, RISE * (1 - Math.cos(rise * t * TURN)) / 2};
    }

    private static int pick(int i, int seed, int count) { return (int) (Noise.unit(Noise.hash(i, 0, 3, seed + 801)) * count); }

    /** Turns the frame of a layer along its path, so that the curtains drift and the shader has nothing more to compute. */
    static void drift(float[] block, int layer, float t) {
        double[] path = path((int) block[SkyProgram.index(layer, SkyProgram.SEED)], t);
        double ca = Math.cos(path[0]), sa = Math.sin(path[0]), cu = Math.cos(path[1]), su = Math.sin(path[1]);
        int x = SkyProgram.index(layer, SkyProgram.LOCAL), y = x + 4, z = x + 8;
        for (int row = x; row <= z; row += 4) {
            double east = block[row], south = block[row + 2];
            block[row] = (float) (east * ca - south * sa);
            block[row + 2] = (float) (east * sa + south * ca);
        }
        for (int c = 0; c < 3; c++) {
            double up = block[y + c], back = block[z + c];
            block[y + c] = (float) (up * cu + back * su);
            block[z + c] = (float) (back * cu - up * su);
        }
    }

    static void sample(float[] block, int layer, float[] p, float footprint, float[] out) {
        sample(block, layer, p, footprint, 2, out);
    }

    static void sample(float[] block, int layer, float[] p, float footprint, int curtains, float[] out) {
        out[0] = 0;
        out[1] = 0;
        out[2] = 0;
        out[3] = 0;
        float el = (float) Math.asin(Math.max(-1, Math.min(1, p[1])));
        float cosEl = (float) Math.sqrt(Math.max(0, 1 - p[1] * p[1]));
        // The ribbons are never below 3 degrees under the horizon, and the pole of the layer has no azimuth.
        if (el < -0.05f || el > 1.4f || cosEl < 1e-4f) return;
        float a = (float) Math.atan2(p[0], -p[2]);
        if (Math.abs(a) > MAX_AZIMUTH) return;
        Ribbon view = VIEW.get();
        view.set(block, layer, a, el, footprint / Math.max(cosEl, 0.05f), footprint);
        float[] light = view.light, e = view.color;
        light[0] = 0;
        light[1] = 0;
        view.add(0, light);
        // The far ribbon with its shorter rays is never more than about 40 degrees high.
        if (curtains > 1 && el < FAR_TOP) view.add(1, light);
        // The thick air near the horizon dims the light, so that no bright edge lies along it, and the light fades out before the search stops.
        float bright = block[SkyProgram.index(layer, SkyProgram.AMOUNT)] * 2 * smooth(-0.02f, 0.22f, el)
                * (1 - smooth(MAX_AZIMUTH - 0.2f, MAX_AZIMUTH, Math.abs(a)));
        float alpha1 = block[SkyProgram.index(layer, SkyProgram.ALPHA_1)], alpha2 = block[SkyProgram.index(layer, SkyProgram.ALPHA_2)];
        float m = 0;
        for (int c = 0; c < 3; c++) {
            e[c] = bright * (block[SkyProgram.index(layer, SkyProgram.COLOR_1) + c] * alpha1 * light[0]
                    + block[SkyProgram.index(layer, SkyProgram.COLOR_2) + c] * alpha2 * light[1]);
            m = Math.max(m, e[c]);
        }
        if (m <= 0) return;
        // A light brighter than the screen goes to white, as in a photograph.
        float hot = Math.max(0, m - 1) * 0.25f;
        float alpha = Math.min(1, m + hot);
        for (int c = 0; c < 3; c++) out[c] = (e[c] + hot) / alpha;
        out[3] = alpha;
    }

    private static final class Ribbon {
        float a, el, wide, footprint, t, scale, height;
        int seed;
        final float[] light = new float[2], color = new float[3];
        private final float[] d = new float[3];
        private final float[] phases = new float[7];
        private float pixelUp;
        private float h, up, soft, tallest;
        private float lit, band, beam, crown;
        private float aimed, seen;

        void set(float[] block, int layer, float a, float el, float wide, float footprint) {
            this.a = a;
            this.el = el;
            this.wide = wide;
            this.footprint = footprint;
            t = block[SkyProgram.index(layer, SkyProgram.CLOCK)];
            scale = block[SkyProgram.index(layer, SkyProgram.SCALE)];
            height = 70 + 260 * block[SkyProgram.index(layer, SkyProgram.HEIGHT)];
            seed = (int) block[SkyProgram.index(layer, SkyProgram.SEED)];
        }

        /**
         * The azimuth of the ribbon {@code c} at {@code theta} minus the azimuth of the view, where {@code d} gets the slope of
         * the azimuth, and the move of the folds toward the viewer in km and its slope.
         */
        float offset(int c, float theta) {
            float f = far(c);
            float phi = theta;
            d[0] = 1;
            d[1] = 0;
            d[2] = 0;
            for (int i = 0; i < FOLD_K.length; i++) {
                float k = FOLD_K[i] * f / scale, amp = FOLD_AMP[i] * scale / f;
                float arg = k * theta + phases[i] + FOLD_RATE[i] * t;
                float sin = (float) Math.sin(arg), cos = (float) Math.cos(arg);
                phi += amp * sin;
                d[0] += amp * k * cos;
                // Each fold also moves the ribbon toward the viewer, so that the lower edge goes up and down with the folds.
                float loop = LOOP * DISTANCE[c] * amp;
                d[1] -= loop * cos;
                d[2] += loop * k * sin;
            }
            return phi - a;
        }

        /**
         * Adds the light of the near ({@code c} 0) or the far curtain: one lower edge, one height and one brightness for the
         * azimuth of the view, so that they are smooth across the sky, times the rays of the straight pieces of the folded
         * ribbon between the steps near the view.
         */
        void add(int c, float[] light) {
            // The phases of the three fold waves, of the two waves toward the viewer and of the two waves of the lower edge.
            for (int i = 0; i < 3; i++) phases[i] = 6.2831853f * Noise.unit(Noise.hash(i, c, 0, seed + 601));
            for (int i = 0; i < 2; i++) {
                phases[3 + i] = 6.2831853f * Noise.unit(Noise.hash(i, c, 1, seed + 602));
                phases[5 + i] = 6.2831853f * Noise.unit(Noise.hash(i, c, 2, seed + 603));
            }
            float th = angle(c, a), along = DISTANCE[c] * (float) Math.tan(th) / scale, present = presence(c, th);
            if (present <= 0) return;
            h = rise(c, th, along);
            // A curtain gets shorter as it gets fainter toward its end, so that it does not end at a wall, and the far one is a lower arc.
            tallest = height * (SHORT + (1 - SHORT) * present) / far(c);
            soft = Math.max(SOFT * far(c), 0.7f * pixelUp);
            if (h < -Math.max(4 * SKIRT, 2 * soft) || h > TOP * tallest) return;
            up = Math.max(h, 0);
            lit = 0;
            band = 0;
            beam = 0;
            crown = 0;
            float w = Math.max(3 * wide, THICK / DISTANCE[c]);
            // The search reaches past the light of each sheet, so that a fold comes into the search with no light to change.
            float reach = FOLD_REACH * scale / far(c) * 1.02f + w;
            float step = 2 * reach / STEPS;
            float ta = a - reach, ga = offset(c, ta), da = d[0], sa = speed(c, ta);
            for (int i = 1; i <= STEPS; i++) {
                float tb = a - reach + i * step, gb = offset(c, tb), db = d[0], sb = speed(c, tb);
                if ((da < 0) != (db < 0)) {
                    // The tip of a fold is in this step, which gets a corner there, found in two steps toward the zero of the slope.
                    float tm = ta + step * da / (da - db);
                    offset(c, tm);
                    float dm = d[0];
                    tm = (da < 0) != (dm < 0) ? ta + (tm - ta) * da / (da - dm) : tm + (tb - tm) * dm / (dm - db);
                    float gm = offset(c, tm), sm = speed(c, tm);
                    piece(c, ta, ga, sa, tm, gm, sm, w);
                    piece(c, tm, gm, sm, tb, gb, sb, w);
                } else {
                    piece(c, ta, ga, sa, tb, gb, sb, w);
                }
                ta = tb;
                ga = gb;
                da = db;
                sa = sb;
            }
            // A faint glow around the lower edge that also reaches under it, so that the sky under a curtain does not look like
            // a dark hill, with no crease at the edge.
            float glow = 0.1f * lit * (float) Math.exp(-(h / SKIRT) * (h / SKIRT)), gain = GAIN[c] * present;
            // The brightest light is a band just above the lower edge, wider in km on the far curtain so that it is no thin line
            // there, and above it the rays dissolve into the open sky.
            light[0] += gain * (glow + band * (float) Math.exp(-up / (BAND * far(c))) + beam);
            light[1] += gain * crown;
        }

        /** Adds the light of the straight piece of ribbon {@code c} from {@code ta} to {@code tb} with its rays. */
        private void piece(int c, float ta, float ga, float sa, float tb, float gb, float sb, float w) {
            aim(ta, ga, sa, tb, gb, sb, w);
            if (aimed > 0) rays(c, seen, aimed, (gb - ga) / (tb - ta));
        }

        /**
         * How much of a curtain is there at the azimuth {@code th} of {@link #angle} of the view: parts of a curtain are
         * there, fade out or are gaps of open sky, with wider gaps in the far curtain and none at the center.
         */
        float presence(int c, float th) {
            float part = Noise.value(th / GAP, t * (PART_ROWS / PERIOD), 0, PART_ROWS, seed + 31 + c)
                    + (c == 0 ? 0.35f * (float) Math.exp(-th * th / 0.25f) : 0);
            return smooth(0.25f + 0.15f * c, 0.7f + 0.15f * c, part);
        }

        /**
         * The length of the ribbon {@code c} at {@code theta} for each radian of {@code theta}, over its distance, from the
         * values of the last {@link #offset} there.
         */
        float speed(int c, float theta) {
            float th = angle(c, theta);
            float cos = (float) Math.cos(th);
            float out = (DISTANCE[c] * (float) Math.tan(th) / cos + d[2]) / (DISTANCE[c] / cos + d[1]);
            return (float) Math.sqrt(d[0] * d[0] + out * out);
        }

        /**
         * Sets {@link #aimed} to the light of the straight piece from {@code ta} to {@code tb}, with the azimuths {@code ga}
         * and {@code gb} from the view and the speeds {@code sa} and {@code sb}, for a sheet whose light reaches {@code w}
         * radians to each side, and {@link #seen} to the place where the piece is seen.
         */
        void aim(float ta, float ga, float sa, float tb, float gb, float sb, float w) {
            float xa = ga / w, xb = gb / w, dx = xb - xa;
            aimed = 0;
            if (Math.min(Math.abs(xa), Math.abs(xb)) >= 1 && (xa < 0) == (xb < 0)) return;
            // The light along the view is the length of the piece near it, so a piece seen edge-on is brighter.
            float part = cumulative(xb) - cumulative(xa), mid = 0.5f;
            float k = (Math.abs(dx) < 1e-3f ? Math.max(0, 1 - Math.abs(xa)) : part / dx) * Math.abs(tb - ta) / w * 0.5f * (sa + sb);
            if (k <= 0) return;
            // The middle of the light of the piece, which moves smoothly with the view.
            if (Math.abs(dx) >= 1e-3f && part != 0) mid = Math.max(0, Math.min(1, (moment(xb) - moment(xa) - xa * part) / (dx * part)));
            // The piece is seen where its line meets the view, so that the pieces around one crossing show one sharp sheet,
            // and a piece that runs along the view is seen where its light is.
            float xm = xa + dx * mid;
            // A piece that does not cross the view gives light only from the width of its sheet, which fades out faster as
            // it gets farther, so that the side of a part that runs along the view does not look like a straight cut.
            k *= 1 - smooth(0, 1, Math.max(0, Math.max(Math.min(xa, xb), -Math.max(xa, xb))));
            // A piece seen edge-on is brighter, but not as a pillar of light at the tip of each fold.
            aimed = k / (1 + k / EDGE_ON);
            seen = ta + (tb - ta) * (mid - xm * dx / (dx * dx + 0.25f));
        }

        /**
         * Adds the light of a piece of ribbon {@code c} seen at {@code theta} with the light {@code k}, whose azimuth changes
         * by {@code slope} for each radian of {@code theta}, where each piece has its own brightness and rays.
         */
        void rays(int c, float theta, float k, float slope) {
            float th = angle(c, theta), along = DISTANCE[c] * (float) Math.tan(th) / scale, cos = (float) Math.cos(th);
            float bright = k * (0.4f + 0.9f * Noise.value(along / 70, t * (LIGHT_ROWS / PERIOD), 0, LIGHT_ROWS, seed + 33 + c));
            lit += bright;
            if (h <= -2 * soft) return;
            // The km of the rays in one pixel, which is more where the view runs along the sheet, as near the tip of a fold.
            float pixelAlong = wide * DISTANCE[c] / (cos * cos * Math.max(Math.abs(slope), 0.02f)) / scale;
            float sd = along + DRIFT * t;
            float r0 = ray(0, sd, 0, seed + 21 + c, pixelAlong), r1 = ray(1, sd, 0, seed + 22 + c, pixelAlong);
            float r2 = ray(2, sd, 0, seed + 23 + c, pixelAlong), r3 = ray(3, sd, 0, seed + 24 + c, pixelAlong);
            float tall = ray(4, sd, 31.7f, seed + 25 + c, pixelAlong);
            // Wide bundles of thin rays, which are brighter lines in one sheet of light and have soft sides.
            float bundle = 0.35f + 0.65f * smooth(0.2f, 0.8f, r0);
            float hard = Math.max(0.2f, Math.min(0.3f, pixelAlong / 0.5f * 0.5f));
            float rays = bundle * smooth(0.55f - hard, 0.55f + hard, 0.3f * r1 + 0.38f * r2 + 0.32f * r3);
            // The height of the rays changes slowly along the curtain, so that their tops are one soft line, and each thin ray is
            // a little taller or shorter than the rays next to it.
            float rise = up / (tallest * (0.3f + 0.5f * tall) * (0.85f + 0.3f * r2));
            // The light comes in over the soft km at the lower edge, which each bundle starts a little higher or lower, so
            // that the edge is neither a hard line nor a level one; it is 0 for a view more than 1.2 soft km under the edge,
            // so that the stop at 2 soft km above changes no light.
            float foot = smooth(-soft, soft, h + 0.4f * soft * (r0 - 0.5f));
            foot *= bright * foot;
            // The light of each bundle between its rays, so that a curtain is a sheet of light and not a row of needles.
            float sheet = 0.45f * bundle + 0.75f * rays;
            band += foot * (0.12f + 0.3f * bundle + 0.6f * rays);
            beam += foot * 0.65f * sheet * (float) Math.exp(-rise * (0.5f + 0.5f * rise));
            // The tops of the rays turn to COLOR_2 over a wide part of the curtain, so that the color changes slowly upward.
            crown += foot * 0.3f * sheet * (0.5f + tall) * (float) Math.exp(-(rise - 1.1f) * (rise - 1.1f) * 1.2f);
        }

        /**
         * The km of the view above the lower edge of curtain {@code c}, with the azimuth {@code th} of {@link #angle} of the
         * view and the place {@code along} there, which also sets {@link #pixelUp}.
         */
        float rise(int c, float th, float along) {
            offset(c, a);
            // The distance of a straight east-west line, moved toward and away from the viewer by the folds and by slow waves.
            float r = DISTANCE[c] / (float) Math.cos(th) + d[1];
            for (int i = 0; i < NEAR_K.length; i++) {
                float kk = NEAR_K[i] * far(c) / scale;
                r += NEAR_AMP[i] * (float) Math.sin(kk * a + phases[3 + i] + NEAR_RATE[i] * t);
            }
            // The altitude of the view above the ground at the distance of the curtain, with the curve of the earth.
            float tilt = Math.min(el + r / (2 * EARTH), 1.45f), cosT = (float) Math.cos(tilt);
            pixelUp = footprint * r / (cosT * cosT);
            float sd = along + DRIFT * t;
            // The lower edge is nearly level, with gentle waves that move along it.
            float edge = 1.3f * (float) Math.sin(sd * EDGE_K1 + phases[5] + 23 * TURN * t)
                    + 0.8f * (float) Math.sin(sd * EDGE_K2 + phases[6] - 57 * TURN * t);
            return r * (float) Math.tan(tilt) - BASE - edge;
        }

        private float ray(int i, float sd, float shift, int raySeed, float pixelAlong) {
            return octave(sd / RAY_CELL[i] + shift, t * (RAY_ROWS[i] / PERIOD), RAY_CELLS[i], RAY_ROWS[i], raySeed, pixelAlong / RAY_CELL[i]);
        }

        private static float angle(int c, float theta) { return Math.max(-1.5f, Math.min(1.5f, theta - SKEW[c])); }

        private static float far(int c) { return DISTANCE[c] / DISTANCE[0]; }
    }

    private static float cumulative(float x) {
        float y = Math.max(-1, Math.min(1, x));
        return y < 0 ? 0.5f * (1 + y) * (1 + y) : 1 - 0.5f * (1 - y) * (1 - y);
    }

    private static float moment(float x) {
        float y = Math.max(-1, Math.min(1, x));
        return y < 0 ? y * y * (0.5f + y / 3) - 1 / 6f : y * y * (0.5f - y / 3) - 1 / 6f;
    }

    private static float octave(float x, float y, int periodX, int periodY, int seed, float width) {
        float k = 1 - smooth(0.18f, 0.45f, width);
        return k <= 0 ? 0.5f : 0.5f + (Noise.value(x, y, periodX, periodY, seed) - 0.5f) * k;
    }
}
