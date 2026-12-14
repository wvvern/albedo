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
    /** The cracks over it, or null. */
    private final Thumbnail cracks;

    Thumbnail(PixelBuffer.Heap painted, int[] texels, int tint) { this(painted, texels, tint, null); }

    private Thumbnail(PixelBuffer.Heap painted, int[] texels, int tint, Thumbnail cracks) {
        this.painted = painted;
        this.texels = texels;
        this.tint = tint;
        this.cracks = cracks;
    }

    public int height() { return painted.height(); }

    /** How many pixels there are to see. */
    public int filled() {
        int filled = 0;
        for (int argb : painted.argb()) if (Colors.alpha(argb) > 0) filled++;
        return filled;
    }

    /** With cracks over it, where both can move. */
    Thumbnail under(Thumbnail cracks) {
        Thumbnail both = new Thumbnail(painted, texels, tint, cracks);
        return both.speed() > 0 ? both : new Thumbnail(both.at(new float[Chroma.MAX_SPEED + 1]), null, 0);
    }

    /** One picture over the other, which the game mixes as twice the one color times the other. */
    private static PixelBuffer.Heap cracked(PixelBuffer.Heap below, PixelBuffer.Heap cracks) {
        PixelBuffer.Heap out = below.copy();
        int[] px = out.argb(), over = cracks.argb();
        for (int i = 0; i < px.length; i++) {
            int a = px[i], b = over[i];
            if (Colors.alpha(b) < CUT) continue;
            px[i] = Colors.argb(Colors.alpha(a), mixed(Colors.red(a), Colors.red(b)), mixed(Colors.green(a), Colors.green(b)),
                    mixed(Colors.blue(a), Colors.blue(b)));
        }
        return out;
    }

    private static int mixed(int below, int crack) { return 2 * below * crack / 255; }

    /** The speed of its rainbow, or 0 for a picture that stands still. */
    public int speed() {
        int speed = cracks == null ? 0 : cracks.speed();
        for (int i = 0; texels != null && i < texels.length; i++) speed = Math.max(speed, ChromaTexels.speed(texels[i]));
        return speed;
    }

    /**
     * The pixels at a moment, which are the same object for a picture that stands still.
     *
     * @param turns the part of a turn for each speed, from {@link Chroma#turns}
     */
    public PixelBuffer.Heap at(float[] turns) {
        return cracks == null ? own(turns) : cracked(own(turns), cracks.at(turns));
    }

    private PixelBuffer.Heap own(float[] turns) {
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
