package dev.albedo.core.texture;

import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.sky.Oklab;

import java.util.Arrays;

/**
 * Moves the colors of an image to a target color in OKLab, a space where equal steps look equal, so that the result
 * keeps the image's light and dark pattern and has the target as its average.
 */
final class Recolor {
    /** Pixels further than this from the mean color, such as the specks of an ore, are accents: they stay distinct at any Colors setting. */
    private static final double ACCENT_FROM = 0.03, ACCENT_TO = 0.08;
    /**
     * Accents keep their own color where they are a small part of the image (at most 0.3 in the ores of the game). Where
     * most of the image is accents, as in a player skin (0.57 and more), they only keep their distance from the mean, so
     * that the target color still shows.
     */
    private static final double SPECKS_TO = 0.35, PATCHWORK_FROM = 0.5;
    /** The lightness range near black and near white where a soft shoulder replaces a hard clip. */
    private static final double SHOULDER = 0.05;
    /** The least part of the light and dark spread that stays when the target is near black or white. */
    private static final double MIN_GAIN = 0.5;
    /** The most that an accent turns the hue of a team, as the sine of 12 degrees, because pink, aqua, and white are other teams. */
    private static final double TEAM_TURN = 0.2079;
    /** The least part of the chroma of a team that its light and dark pixels keep, which else end near white and black. */
    private static final double TEAM_CHROMA = 0.75;
    /** How much lighter and darker than the target a team copy gets at most, because dark white is the gray team. */
    private static final double TEAM_LIGHT = 0.15, TEAM_MIN_GAIN = 0.3;
    /** The least lightness of a team copy, because darker steps of the pattern do not show. */
    private static final double TEAM_BLACK = 0.15;
    private static final double[] LINEAR = new double[256];

    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            LINEAR[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
    }

    private Recolor() {}

    static void apply(Appearance a, PixelBuffer img) {
        apply(a, img, false);
    }

    /**
     * The same for a copy that shows the team of a player: every pixel has the hue of the target and most of its chroma, also
     * specks, so that no part of a skin or of armor looks like another team. Only the Colors setting brings other hues back.
     */
    static void applyTeam(Appearance a, PixelBuffer img) {
        apply(a, img, true);
    }

    private static void apply(Appearance a, PixelBuffer img, boolean team) {
        Stats s = Stats.of(img);
        if (s == null) {
            PixelTransformer.fillShape(img, a.color(), a.alpha());
            return;
        }
        double[] target = lab(a.color());
        double detail = a.detail() / 100.0, keepColors = a.keepColors() / 100.0;
        double centerL = target[0] + (s.mean[0] - target[0]) * a.keepLight() / 100.0;
        double lo = 0, hi = 1, minGain = MIN_GAIN;
        if (team) {
            lo = vividLimit(target, Math.max(TEAM_BLACK, target[0] - TEAM_LIGHT));
            hi = vividLimit(target, clamp(target[0] + TEAM_LIGHT, TEAM_BLACK + TEAM_LIGHT, 1));
            centerL = clamp(centerL, lo, hi);
            minGain = TEAM_MIN_GAIN;
        }
        double turn = TEAM_TURN * Math.hypot(target[1], target[2]);
        // Near black or white the full spread would clip, so the spread shrinks, and at its limit the center moves.
        double up = detail * s.spreadUp, down = detail * s.spreadDown, gain = 1;
        if (up > 0) gain = Math.min(gain, (hi - centerL) / up);
        if (down > 0) gain = Math.min(gain, (centerL - lo) / down);
        if (gain < minGain) {
            gain = minGain;
            centerL = clamp(centerL, lo + minGain * down, hi - minGain * up);
        }
        double ownColor = team ? 0 : 1 - smoothstep(SPECKS_TO, PATCHWORK_FROM, s.accents);
        ColorCache cache = new ColorCache(img.width() * img.height());
        for (int y = 0; y < img.height(); y++) {
            for (int x = 0; x < img.width(); x++) {
                int p = img.getArgb(x, y);
                int slot = cache.slot(p);
                if (!cache.has(slot)) {
                    double w = Colors.alpha(p) / 255.0; // a hole gets the target, a soft edge a part of its offset
                    double[] q = lab(p);
                    double da = q[1] - s.mean[1], db = q[2] - s.mean[2];
                    double accent = accent(da, db) * w;
                    double shift = accent * (1 - ownColor), own = accent * ownColor;
                    if (team && shift > 0) shift = Math.min(shift, turn / Math.hypot(da, db));
                    double colors = Math.max(keepColors * w, shift);
                    double ca = target[1] + colors * da, cb = target[2] + colors * db;
                    double offset = gain * detail * w * (q[0] - s.mean[0]);
                    double l = offset == 0 ? clamp(centerL, lo, hi) : shoulder(centerL + offset, lo, hi);
                    int rgb = srgb(l, ca + own * (q[1] - ca), cb + own * (q[2] - cb));
                    cache.store(slot, p, Colors.withAlpha(rgb, PixelTransformer.shapedAlpha(Colors.alpha(p), a)));
                }
                img.setArgb(x, y, cache.value(slot, p));
            }
        }
    }

    /** The lightness nearest to {@code end} that can show {@link #TEAM_CHROMA} of the chroma of the target. */
    private static double vividLimit(double[] target, double end) {
        double a = TEAM_CHROMA * target[1], b = TEAM_CHROMA * target[2], vivid = target[0], pale = end;
        if (inGamut(linear(end, a, b))) return end;
        for (int i = 0; i < 12; i++) {
            double mid = (vivid + pale) / 2;
            if (inGamut(linear(mid, a, b))) vivid = mid;
            else pale = mid;
        }
        return vivid;
    }

    private static double accent(double da, double db) {
        return smoothstep(ACCENT_FROM, ACCENT_TO, Math.hypot(da, db));
    }

    /**
     * The alpha-weighted OKLab mean of the visible pixels, the robust spreads of lightness above and below it, and the part
     * of the image that is accents.
     */
    private static final class Stats {
        final double[] mean;
        final double spreadUp, spreadDown, accents;

        private Stats(double[] mean, double spreadUp, double spreadDown, double accents) {
            this.mean = mean;
            this.spreadUp = spreadUp;
            this.spreadDown = spreadDown;
            this.accents = accents;
        }

        /** One mean for the whole image, so that the frames of an animation strip keep their differences. */
        static Stats of(PixelBuffer img) {
            int step = PixelTransformer.sampleStep(img);
            double[] sum = new double[3];
            double weight = 0;
            int n = 0, visible = 0;
            double[] lightness = new double[(img.width() / step + 1) * (img.height() / step + 1)];
            double[] chroma = new double[3 * lightness.length]; // a, b, and the alpha of each visible pixel
            for (int y = 0; y < img.height(); y += step) {
                for (int x = 0; x < img.width(); x += step) {
                    int p = img.getArgb(x, y);
                    int alpha = Colors.alpha(p);
                    if (alpha == 0) continue;
                    double[] q = lab(p);
                    for (int i = 0; i < 3; i++) sum[i] += q[i] * alpha;
                    weight += alpha;
                    chroma[visible++] = q[1];
                    chroma[visible++] = q[2];
                    chroma[visible++] = alpha;
                    if (alpha >= 128) lightness[n++] = q[0]; // faint pixels barely show, so they do not set the spread
                }
            }
            if (weight == 0) return null;
            double[] mean = {sum[0] / weight, sum[1] / weight, sum[2] / weight};
            double accents = 0;
            for (int i = 0; i < visible; i += 3) accents += chroma[i + 2] * accent(chroma[i] - mean[1], chroma[i + 1] - mean[2]);
            double[] up = new double[n], down = new double[n];
            int ups = 0, downs = 0;
            for (int i = 0; i < n; i++) {
                double d = lightness[i] - mean[0];
                if (d > 0) up[ups++] = d;
                else if (d < 0) down[downs++] = -d;
            }
            return new Stats(mean, percentile95(up, ups), percentile95(down, downs), accents / weight);
        }

        private static double percentile95(double[] values, int count) {
            if (count == 0) return 0;
            Arrays.sort(values, 0, count);
            return values[Math.min(count - 1, (int) (count * 0.95))];
        }
    }

    /** OKLab {L, a, b} of an sRGB color. */
    static double[] lab(int argb) {
        double[] lab = new double[3];
        Oklab.lab(LINEAR[Colors.red(argb)], LINEAR[Colors.green(argb)], LINEAR[Colors.blue(argb)], lab);
        return lab;
    }

    /** The opaque sRGB color of an OKLab color, with less chroma at the same lightness and hue when it is out of gamut. */
    static int srgb(double lightness, double a, double b) {
        double[] rgb = linear(lightness, a, b);
        if (!inGamut(rgb)) {
            double lo = 0, hi = 1;
            for (int i = 0; i < 8; i++) {
                double mid = (lo + hi) / 2;
                if (inGamut(linear(lightness, a * mid, b * mid))) lo = mid;
                else hi = mid;
            }
            rgb = linear(lightness, a * lo, b * lo);
        }
        return Colors.argb(255, encode(rgb[0]), encode(rgb[1]), encode(rgb[2]));
    }

    private static double[] linear(double lightness, double a, double b) {
        double[] rgb = new double[3];
        Oklab.linear(lightness, a, b, rgb);
        return rgb;
    }

    private static boolean inGamut(double[] rgb) {
        for (double c : rgb) if (c < -1e-6 || c > 1 + 1e-6) return false;
        return true;
    }

    private static int encode(double linear) {
        double c = clamp(linear, 0, 1);
        double v = c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055;
        return (int) Math.round(v * 255);
    }

    /** Lightness from {@code lo} to {@code hi}, where values past the shoulder near them bend instead of clipping. */
    private static double shoulder(double l, double lo, double hi) {
        if (l > hi - SHOULDER) return hi - SHOULDER * Math.exp((hi - SHOULDER - l) / SHOULDER);
        if (l < lo + SHOULDER) return lo + SHOULDER * Math.exp((l - lo - SHOULDER) / SHOULDER);
        return l;
    }

    private static double smoothstep(double from, double to, double x) {
        double t = clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
