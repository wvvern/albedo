package dev.albedo.core.texture;

import dev.albedo.core.PixelBuffer;

/** A small picture of a texture in its look, where a rainbow moves as in the game. */
public final class Thumbnail {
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

    /** The speed of its rainbow, or 0 for a picture that stands still. */
    public int speed() {
        int speed = 0;
        for (int i = 0; texels != null && i < texels.length; i++) speed = Math.max(speed, ChromaTexels.speed(texels[i]));
        return speed;
    }

    /**
     * The pixels at a moment, which are the same object for a picture that stands still.
     *
     * @param turns the part of a turn for each speed, from {@link dev.albedo.core.config.Chroma#turns}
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
