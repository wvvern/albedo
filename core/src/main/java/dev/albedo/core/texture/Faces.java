package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;

import java.util.ArrayList;
import java.util.List;

final class Faces {
    static final Faces WHOLE = new Faces(16, true, true);
    static final Faces OVERLAY = new Faces(16, false, true);
    private static final Faces PICTURE = new Faces(16, true, false);
    private static final Faces SIGN = new Faces(64, false, false).box(0, 0, 24, 12, 2);
    private static final Faces HANGING_SIGN = new Faces(64, false, false).box(0, 12, 14, 10, 2).box(0, 0, 16, 2, 4);
    private static final Faces BANNER = new Faces(64, false, false).box(0, 0, 20, 40, 1);
    private static final Faces BLOCK_SIGN = new Faces(32, false, false)
            .face(0, 2, 24, 12, 24, 12, 0, 24, 0, 12).face(0, 16, 24, 12, 24, 12, 24, 0, 0, 12)
            .face(24, 2, 2, 12, 24, 12, 24, 24, 0, 12).face(24, 16, 2, 12, 24, 12, 0, 0, 0, 12)
            .face(0, 0, 24, 2, 24, 12, 0, 24, 0, 0).face(0, 28, 24, 2, 24, 12, 0, 24, 12, 12);
    private static final Faces HANGING_BLOCK_SIGN = new Faces(32, false, false)
            .face(2, 16, 14, 10, 14, 10, 0, 14, 0, 10).face(18, 16, 14, 10, 14, 10, 14, 0, 0, 10)
            .face(16, 16, 2, 10, 14, 10, 14, 14, 0, 10).face(0, 16, 2, 10, 14, 10, 0, 0, 0, 10)
            .face(2, 14, 14, 2, 14, 10, 0, 14, 0, 0).face(2, 26, 14, 2, 14, 10, 0, 14, 10, 10)
            .face(0, 4, 16, 2, 16, 2, 0, 16, 0, 2).face(0, 7, 16, 2, 16, 2, 16, 0, 0, 2)
            .face(16, 4, 4, 2, 16, 2, 16, 16, 0, 2).face(16, 7, 4, 2, 16, 2, 0, 0, 0, 2)
            .face(0, 0, 16, 4, 16, 2, 0, 16, 0, 0).face(16, 9, 16, 4, 16, 2, 16, 0, 2, 2);

    private static final class Face {
        final int x, y, w, h;
        final double left, right, top, bottom;

        Face(int x, int y, int w, int h, double left, double right, double top, double bottom) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.left = left;
            this.right = right;
            this.top = top;
            this.bottom = bottom;
        }
    }

    private final int base;
    final boolean cutout;
    private final boolean animated;
    private final List<Face> faces = new ArrayList<Face>();

    private Faces(int base, boolean cutout, boolean animated) {
        this.base = base;
        this.cutout = cutout;
        this.animated = animated;
    }

    static Faces of(TextureKey key) {
        if (!key.category().hasOutline()) return null;
        String name = key.id().substring(key.id().indexOf(':') + 1);
        if (key.category() != Category.DECORATIONS) return name.endsWith("_overlay") ? OVERLAY : WHOLE;
        if (name.endsWith("_sign")) return name.endsWith("_hanging_sign") ? HANGING_BLOCK_SIGN : BLOCK_SIGN;
        if (name.startsWith("signs/hanging/")) return HANGING_SIGN;
        if (name.equals("sign") || name.startsWith("signs/")) return SIGN;
        return name.startsWith("banner") ? BANNER : PICTURE;
    }

    private Faces box(int x, int y, int w, int h, int d) {
        return face(x + d, y + d, w, h, w, h, 0, w, 0, h).face(x + 2 * d + w, y + d, w, h, w, h, w, 0, 0, h)
                .face(x, y + d, d, h, w, h, 0, 0, 0, h).face(x + d + w, y + d, d, h, w, h, w, w, 0, h)
                .face(x + d, y, w, d, w, h, 0, w, 0, 0).face(x + d + w, y, w, d, w, h, 0, w, h, h);
    }

    private Faces face(int x, int y, int w, int h, int bw, int bh, int left, int right, int top, int bottom) {
        faces.add(new Face(x, y, w, h, left - bw / 2.0, right - bw / 2.0, top - bh / 2.0, bottom - bh / 2.0));
        return this;
    }

    int frameHeight(PixelBuffer img) { return animated ? Effects.frameHeight(img) : img.height(); }

    int lineWidth(int width) { return Math.max(1, Math.round(width / (float) base)); }

    List<int[]> in(int width, int height) {
        List<int[]> out = new ArrayList<int[]>();
        if (faces.isEmpty()) out.add(new int[]{0, 0, width, height});
        for (Face face : faces) {
            int x0 = Math.min(width, face.x * width / base), y0 = Math.min(height, face.y * width / base);
            int x1 = Math.min(width, (face.x + face.w) * width / base), y1 = Math.min(height, (face.y + face.h) * width / base);
            if (x1 > x0 && y1 > y0) out.add(new int[]{x0, y0, x1 - x0, y1 - y0});
        }
        return out;
    }

    double turns(int px, int py, int width, int height) {
        double x = (px + 0.5) * base / width, y = (py + 0.5) * base / width;
        for (Face face : faces) {
            if (x < face.x || y < face.y || x >= face.x + face.w || y >= face.y + face.h) continue;
            return turns(face.left + (face.right - face.left) * (x - face.x) / face.w,
                    face.top + (face.bottom - face.top) * (y - face.y) / face.h);
        }
        return turns(px + 0.5 - width / 2.0, py + 0.5 - height / 2.0);
    }

    private static double turns(double x, double y) { return Math.atan2(y, x) / (2 * Math.PI); }
}
