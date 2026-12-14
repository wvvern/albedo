// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.testing;

import dev.albedo.settingsui.internal.port.Blur;
import dev.albedo.settingsui.internal.port.Surface;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** Draws into an array as the graphics card does with the nearest pixel, so a page can be looked at without a game. */
public final class PixelSurface implements Surface {
    private static final class Texture {
        public final int width, height;
        final int[] argb;

        Texture(int width, int height) {
            this.width = width;
            this.height = height;
            this.argb = new int[width * height];
        }
    }

    public final int width, height, scale;
    public boolean failsToFree, canBlur = true;
    private final Blur<Texture> blur = new Blur<Texture>() {
        @Override protected Texture make(int wide, int high) { return new Texture(wide, high); }

        @Override protected void free(Texture picture) { }

        @Override
        protected void copy(Texture from, Texture to) {
            int wide = from == null ? width : from.width, high = from == null ? height : from.height;
            for (int i = 0; i < to.argb.length; i++) {
                float u = (i % to.width + 0.5f) / to.width, v = (i / to.width + 0.5f) / to.height;
                to.argb[i] = soft(from == null ? pixels : from.argb, wide, high, u, v);
            }
        }
    };
    private final int[] pixels;
    private final List<Runnable> drawn = new ArrayList<>();
    public final List<String> calls = new ArrayList<>();
    /** The rectangles of one color in the last frame: left, top, right, bottom. */
    public final List<int[]> fills = new ArrayList<>();
    private final Map<String, Texture> textures = new HashMap<>();

    public PixelSurface(int width, int height, int scale) {
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.pixels = new int[width * height];
    }

    @Override public int width() { return width; }
    @Override public int height() { return height; }
    @Override public int scale() { return scale; }

    @Override
    public void upload(String name, int w, int h, int[] argb, int left, int top, int right, int bottom) {
        Texture known = textures.get(name);
        if (known == null || known.width != w || known.height != h) textures.put(name, known = new Texture(w, h));
        for (int y = top; y < bottom; y++) System.arraycopy(argb, y * w + left, known.argb, y * w + left, right - left);
        calls.add("upload " + name);
    }

    @Override
    public void free(String name) {
        if (failsToFree) throw new IllegalStateException("the graphics card is gone");
        if (textures.remove(name) == null) throw new IllegalStateException("no texture " + name);
        if (name.equals(GAME)) {
            blur.free();
            textures.remove(SHARP);
        }
        calls.add("free " + name);
    }

    @Override
    public boolean blur(float deviation, boolean isSharp) {
        if (!canBlur) return false;
        if (blur.use(width, height, deviation)) textures.put(GAME, blur.result());
        blur.keep(isSharp);
        if (isSharp) textures.put(SHARP, blur.sharp());
        else textures.remove(SHARP);
        drawn.add(blur::run);
        return true;
    }

    /** Between the four nearest pixels, as the graphics card does it where it is told to. */
    private static int soft(int[] argb, int wide, int high, float u, float v) {
        float x = Math.max(0, Math.min(wide - 1, u * wide - 0.5f)), y = Math.max(0, Math.min(high - 1, v * high - 0.5f));
        int left = (int) x, top = (int) y, right = Math.min(wide - 1, left + 1), bottom = Math.min(high - 1, top + 1), out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            float above = between(argb[top * wide + left] >>> shift & 255, argb[top * wide + right] >>> shift & 255, x - left);
            float below = between(argb[bottom * wide + left] >>> shift & 255, argb[bottom * wide + right] >>> shift & 255, x - left);
            out |= Math.round(between(above, below, y - top)) << shift;
        }
        return out;
    }

    private static float between(float from, float to, float part) { return from + (to - from) * part; }

    /** The names of the textures that nobody freed. */
    public Set<String> textures() { return textures.keySet(); }

    @Override
    public void quads(String name, float[] at, int[] argb, int count) {
        calls.add("quads " + name + " " + count);
        for (int i = 0; i < count * 8; i += 8) {
            if (at[i + 4] != at[i + 6] || at[i + 5] != at[i + 7]) continue;
            fills.add(new int[] {(int) at[i], (int) at[i + 1], (int) at[i + 2], (int) at[i + 3]});
        }
        drawn.add(() -> paint(textures.get(name), name.equals(GAME) || name.equals(SHARP), at, argb, count));
    }

    /** A frame begins, over the picture of the game. */
    public void start(int[] game) {
        calls.clear();
        fills.clear();
        drawn.clear();
        drawn.add(() -> System.arraycopy(game, 0, pixels, 0, pixels.length));
    }

    /** Only a frame that somebody looks at is painted, because that takes long. */
    public int[] pixels() {
        drawn.forEach(Runnable::run);
        drawn.clear();
        return pixels;
    }

    private void paint(Texture texture, boolean isSoft, float[] at, int[] argb, int count) {
        for (int i = 0; i < count; i++) {
            int o = i * 8;
            for (int y = (int) at[o + 1]; y < at[o + 3]; y++) {
                for (int x = (int) at[o]; x < at[o + 2]; x++) {
                    float u = at[o + 4] + (at[o + 6] - at[o + 4]) * (x + 0.5f - at[o]) / (at[o + 2] - at[o]);
                    float v = at[o + 5] + (at[o + 7] - at[o + 5]) * (y + 0.5f - at[o + 1]) / (at[o + 3] - at[o + 1]);
                    int texel = isSoft ? soft(texture.argb, texture.width, texture.height, u, v)
                        : texture.argb[(int) (v * texture.height) * texture.width + (int) (u * texture.width)];
                    if (texel >>> 24 > 0) pixels[y * width + x] = blend(pixels[y * width + x], multiply(texel, argb[i]));
                }
            }
        }
    }

    /** The pixels as a file, without their alpha. */
    public byte[] png() throws IOException {
        pixels();
        ByteArrayOutputStream rows = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(rows))) {
            for (int i = 0; i < pixels.length; i++) {
                if (i % width == 0) out.writeByte(0);
                out.writeByte(pixels[i] >> 16);
                out.writeShort(pixels[i]);
            }
        }
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(file);
        out.writeLong(0x89504E470D0A1A0AL);
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        DataOutputStream headOut = new DataOutputStream(head);
        headOut.writeInt(width);
        headOut.writeInt(height);
        // Eight bits for each of three colors.
        headOut.write(new byte[] {8, 2, 0, 0, 0});
        chunk(out, "IHDR", head.toByteArray());
        chunk(out, "IDAT", rows.toByteArray());
        chunk(out, "IEND", new byte[0]);
        return file.toByteArray();
    }

    private static void chunk(DataOutputStream out, String name, byte[] data) throws IOException {
        CRC32 sum = new CRC32();
        sum.update(name.getBytes(StandardCharsets.US_ASCII));
        sum.update(data);
        out.writeInt(data.length);
        out.writeBytes(name);
        out.write(data);
        out.writeInt((int) sum.getValue());
    }

    private static int multiply(int a, int b) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) out |= (a >>> shift & 255) * (b >>> shift & 255) / 255 << shift;
        return out;
    }

    public static int blend(int below, int above) {
        int alpha = above >>> 24, out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= ((above >> shift & 255) * alpha + (below >> shift & 255) * (255 - alpha) + 127) / 255 << shift;
        }
        return out;
    }

    @Override
    public void text(String text, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom) {
        calls.add("text " + text + " " + x + " " + y);
    }

    @Override
    public int textWidth(String text) {
        return 8 * text.length();
    }
}
