package dev.albedo.core.dev;

import dev.albedo.core.sky.Oklab;

import java.util.Arrays;

final class HarnessImages {
    static final int FAR_STEP = 48;

    private static final double GRAY_CHROMA = 0.02;

    private HarnessImages() {}

    static int[] middle(int[] argb, int width, int height) {
        int w = Math.max(1, width / 5), h = Math.max(1, height / 5), x0 = (width - w) / 2, y0 = (height - h) / 2;
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) System.arraycopy(argb, (y0 + y) * width + x0, out, y * w, w);
        return out;
    }

    static int near(int[] argb, int rgb, int step) {
        int n = 0;
        for (int p : argb) {
            boolean near = true;
            for (int shift = 0; shift <= 16; shift += 8) near &= Math.abs(((p >> shift) & 0xFF) - ((rgb >> shift) & 0xFF)) <= step;
            if (near) n++;
        }
        return n;
    }

    static double tinted(int[] argb, int rgb) {
        float[] want = new float[3], lab = new float[3];
        lab(rgb, want);
        double chroma = Math.hypot(want[1], want[2]);
        int opaque = 0, in = 0;
        for (int p : argb) {
            if (p >>> 24 < 128) continue;
            opaque++;
            lab(p, lab);
            double own = Math.hypot(lab[1], lab[2]), along = (lab[1] * want[1] + lab[2] * want[2]) / chroma;
            if (chroma < GRAY_CHROMA ? own < GRAY_CHROMA : own >= 0.4 * chroma && along >= own * Math.cos(Math.toRadians(20))) in++;
        }
        return opaque == 0 ? 0 : in / (double) opaque;
    }

    static double[] frameDifference(int[] a, int[] b, int farStep) {
        if (a.length != b.length || a.length == 0) return new double[]{Double.POSITIVE_INFINITY, 1};
        long sum = 0;
        int far = 0;
        for (int i = 0; i < a.length; i++) {
            int largest = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int d = Math.abs(((a[i] >> shift) & 0xFF) - ((b[i] >> shift) & 0xFF));
                sum += d;
                largest = Math.max(largest, d);
            }
            if (largest > farStep) far++;
        }
        return new double[]{sum / (3.0 * a.length), far / (double) a.length};
    }

    static double[] oklabDifference(int[] a, int[] b) {
        if (a.length != b.length || a.length == 0) throw new IllegalArgumentException("the images have different sizes");
        double[] d = new double[a.length];
        float[] la = new float[3], lb = new float[3];
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            lab(a[i], la);
            lab(b[i], lb);
            d[i] = Math.sqrt((la[0] - lb[0]) * (la[0] - lb[0]) + (la[1] - lb[1]) * (la[1] - lb[1]) + (la[2] - lb[2]) * (la[2] - lb[2]));
            sum += d[i];
        }
        Arrays.sort(d);
        return new double[]{sum / d.length, d[floorRank(d.length, 0.99)], d[d.length - 1]};
    }

    private static void lab(int argb, float[] out) {
        Oklab.fromLinear(Oklab.toLinear(argb >> 16), Oklab.toLinear(argb >> 8), Oklab.toLinear(argb), out);
    }

    static double percentileMs(long[] nanos, int p) {
        if (nanos.length == 0) return Double.NaN;
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        return sorted[nearestRank(sorted.length, p)] / 1e6;
    }

    static int nearestRank(int n, int p) {
        return Math.min(n - 1, Math.max(0, (int) Math.ceil(p / 100.0 * n) - 1));
    }

    static int floorRank(int n, double fraction) {
        return Math.min(n - 1, (int) (n * fraction));
    }

    static float[] viewCorners(float yaw, float pitch, float fov, float aspect) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        double[] forward = {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
        double[] right = {-Math.cos(y), 0, -Math.sin(y)};
        double[] up = {right[1] * forward[2] - right[2] * forward[1], right[2] * forward[0] - right[0] * forward[2],
            right[0] * forward[1] - right[1] * forward[0]};
        double ty = Math.tan(Math.toRadians(fov) / 2), tx = ty * aspect;
        double[][] corners = {{-1, 1}, {-1, -1}, {1, -1}, {1, 1}};
        float[] out = new float[12];
        for (int c = 0; c < 4; c++) {
            for (int k = 0; k < 3; k++) out[c * 3 + k] = (float) (forward[k] + corners[c][0] * tx * right[k] + corners[c][1] * ty * up[k]);
        }
        return out;
    }
}
