package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacesTest {
    private static final int WOOD = 0xFF9F844D;

    private static Faces of(Category c, String id) { return Faces.of(new TextureKey(c, "minecraft:" + id)); }

    /** The texels of a rainbow that runs only along the edges of a texture. */
    private static int[] edges(String location, int w, int h) {
        Layout layout = Layout.of("minecraft:textures/" + location + ".png");
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        Arrays.fill(img.argb(), WOOD);
        Appearance look = Appearance.solid(WOOD).withEffects(0, 0, new Chroma(100, 50, 50, 50, true));
        int[] out = new int[w * h];
        assertTrue(layout.chromaTexels(Arrays.asList(look), img, w, h, out));
        return out;
    }

    /** The middle and the corners of the front of the board, in the texture of each version. */
    @ParameterizedTest
    @CsvSource({"entity/sign, 64, 32, 2, 2, 24, 12", "entity/signs/oak, 64, 32, 2, 2, 24, 12", "entity/signs/oak, 128, 64, 4, 4, 48, 24",
        "entity/signs/hanging/oak, 64, 32, 2, 14, 14, 10", "block/oak_sign, 32, 32, 0, 2, 24, 12", "block/oak_hanging_sign, 32, 32, 2, 16, 14, 10",
        "entity/banner_base, 64, 64, 1, 1, 20, 40"})
    void theLineGoesAroundTheBoard(String location, int w, int h, int x, int y, int bw, int bh) {
        int[] texels = edges(location, w, h);
        assertEquals(0, texels[(y + bh / 2) * w + x + bw / 2], "the middle keeps its color");
        for (int[] c : new int[][]{{x, y}, {x + bw - 1, y}, {x, y + bh - 1}, {x + bw - 1, y + bh - 1}, {x + bw / 2, y}, {x, y + bh / 2}}) {
            assertEquals(50, ChromaTexels.speed(texels[c[1] * w + c[0]]), location + " " + c[0] + " " + c[1]);
        }
        assertEquals(0, texels[w * h - 1], "nothing is there");
    }

    @Test
    void theHueGoesOnAroundACornerOfTheBoard() {
        for (int[] pair : new int[][]{{25, 5, 26, 5}, {2, 5, 1, 5}, {10, 2, 10, 1}, {51, 5, 0, 5}, {28, 5, 27, 5}}) {
            double a = of(Category.DECORATIONS, "signs/oak").turns(pair[0], pair[1], 64, 32);
            double b = of(Category.DECORATIONS, "signs/oak").turns(pair[2], pair[3], 64, 32);
            double apart = Math.abs(a - b);
            assertTrue(Math.min(apart, 1 - apart) < 0.02, Arrays.toString(pair) + ": " + a + " " + b);
        }
    }

    @Test
    void aHighPaintingHasOneLineAroundIt() {
        int[] texels = edges("painting/wanderer", 16, 32);
        assertEquals(0, texels[15 * 16 + 8], "no line between two halves");
        assertEquals(50, ChromaTexels.speed(texels[31 * 16 + 8]));
    }

    @Test
    void onlyThingsWithAShapeHaveALine() {
        assertNull(of(Category.ENTITIES, "creeper/creeper"));
        assertNull(of(Category.PARTICLES, "flame"));
        assertSame(Faces.WHOLE, of(Category.BLOCKS, "stone"));
        assertSame(Faces.WHOLE, of(Category.ITEMS, "oak_sign"), "the item is a flat picture of a sign");
        assertSame(Faces.OVERLAY, of(Category.BLOCKS, "grass_block_side_overlay"));
    }
}
