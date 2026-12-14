package dev.albedo.core.texture;

import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Chroma;

/** A small picture of a texture in its look, where a rainbow moves as in the game. */
public final class Thumbnail {
    /** The game draws no pixel of a crack with less opacity than a tenth. */
    private static final int CUT = 26;

    private final PixelBuffer.Heap painted;
    /** The {@link ChromaTexels} of each pixel, or null for a picture that stands still, whose pixels have the tint already. */
    private final int[] texels;
    /** The color of the biome over all of it, which the game adds after the rainbow. */
    private final int tint;

    Thumbnail(PixelBuffer.Heap painted, int[] texels, int tint) {
        this.painted = painted;
        this.texels = texels;
        this.tint = tint;
    }

    public int height() { return painted.height(); }

    /** How many pixels there are to see. */
    public int filled() {
        int filled = 0;
        for (int argb : painted.argb()) if (Colors.alpha(argb) > 0) filled++;
        return filled;
    }

    /** Standing still, with cracks over it, which the game mixes as twice the one color times the other. */
    Thumbnail under(Thumbnail cracks) {
        PixelBuffer.Heap out = at(new float[Chroma.MAX_SPEED + 1]).copy();
        int[] px = out.argb(), over = cracks.painted.argb();
        for (int i = 0; i < px.length; i++) {
            int a = px[i], b = over[i];
            if (Colors.alpha(b) < CUT) continue;
            px[i] = Colors.argb(Colors.alpha(a), mixed(Colors.red(a), Colors.red(b)), mixed(Colors.green(a), Colors.green(b)),
                    mixed(Colors.blue(a), Colors.blue(b)));
        }
        return new Thumbnail(out, null, 0);
    }

    private static int mixed(int below, int crack) { return 2 * below * crack / 255; }

    /** The speed of its rainbow, or 0 for a picture that stands still. */
    public int speed() {
        int speed = 0;
        for (int i = 0; texels != null && i < texels.length; i++) speed = Math.max(speed, ChromaTexels.speed(texels[i]));
        return speed;
    }

    /**
     * The pixels at a moment, which are the same object for a picture that stands still.
     *
     * @param turns the part of a turn for each speed, from {@link Chroma#turns}
     */
    public PixelBuffer.Heap at(float[] turns) {
        if (texels == null) return painted;
        PixelBuffer.Heap out = painted.copy();
        int[] px = out.argb();
        for (int i = 0; i < px.length; i++) {
            px[i] = ChromaTexels.turned(px[i], texels[i], turns);
            if (tint != 0) px[i] = Thumbnails.times(px[i], tint);
        }
        return out;
    }
}
