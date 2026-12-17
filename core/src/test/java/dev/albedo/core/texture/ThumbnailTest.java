package dev.albedo.core.texture;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Chroma;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThumbnailTest {
    @Test
    void everyPixelTurnsAsInTheGameWithFewAndWithManyColors() {
        float[] turns = new float[Chroma.MAX_SPEED + 1];
        for (int i = 0; i < turns.length; i++) turns[i] = i * 0.07f % 1;
        Random random = new Random(1);
        for (int colors : new int[]{3, 5000}) {
            PixelBuffer.Heap painted = new PixelBuffer.Heap(64, 64);
            int[] px = painted.argb(), texels = new int[px.length], palette = new int[colors];
            for (int i = 0; i < colors; i++) palette[i] = random.nextInt();
            for (int i = 0; i < px.length; i++) {
                px[i] = i == 0 ? 0 : palette[random.nextInt(colors)];
                texels[i] = i == 0 ? 0 : ChromaTexels.pack(random.nextInt(3), 0.25, 0.1);
            }
            int[] moved = new Thumbnail(painted, texels, 0).at(turns).argb();
            for (int i = 0; i < px.length; i++) assertEquals(ChromaTexels.turned(px[i], texels[i], turns), moved[i]);
        }
    }
}
