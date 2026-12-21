package dev.albedo.core.sky;

public final class SkyMesh {
    private SkyMesh() {}

    public static float[] sphere(float radius) {
        int columns = 64, bands = 56;
        // Rows of equal height, so that v is linear in elevation across each triangle.
        float[] elevations = new float[bands + 1];
        for (int i = 0; i <= bands; i++) elevations[i] = SkyImage.TOP - (SkyImage.TOP - SkyImage.BOTTOM) * i / bands;
        float[] out = new float[(elevations.length - 1) * columns * 6 * 5];
        int k = 0;
        for (int r = 0; r < elevations.length - 1; r++) {
            for (int c = 0; c < columns; c++) {
                float u0 = c / (float) columns, u1 = (c + 1) / (float) columns;
                float e0 = elevations[r], e1 = elevations[r + 1];
                k = vertex(out, k, radius, u0, e0);
                k = vertex(out, k, radius, u0, e1);
                k = vertex(out, k, radius, u1, e1);
                k = vertex(out, k, radius, u0, e0);
                k = vertex(out, k, radius, u1, e1);
                k = vertex(out, k, radius, u1, e0);
            }
        }
        return out;
    }

    private static int vertex(float[] out, int k, float radius, float u, float elevation) {
        double lon = u * 2 * Math.PI, el = Math.toRadians(elevation);
        out[k] = (float) (Math.cos(el) * Math.sin(lon) * radius);
        out[k + 1] = (float) (Math.sin(el) * radius);
        out[k + 2] = (float) (-Math.cos(el) * Math.cos(lon) * radius);
        out[k + 3] = u;
        out[k + 4] = v(elevation);
        return k + 5;
    }

    public static float[] quad(float u0, float v0, float u1, float v1) {
        return new float[]{
            0, 0, 0, u0, v0, 0, 0, 0, u1, v0, 0, 0, 0, u1, v1,
            0, 0, 0, u0, v0, 0, 0, 0, u1, v1, 0, 0, 0, u0, v1,
        };
    }

    private static float v(double elevation) {
        return (float) Math.max(0, Math.min(1, (SkyImage.TOP - elevation) / (SkyImage.TOP - SkyImage.BOTTOM)));
    }
}
