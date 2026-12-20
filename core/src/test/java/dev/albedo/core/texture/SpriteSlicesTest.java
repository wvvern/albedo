package dev.albedo.core.texture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpriteSlicesTest {
    @Test
    void basePixelsHandlesOneXThreeXAndInvalidFrames() {
        int[] oneX = {1, 2, 3, 4};
        assertArrayEquals(oneX, SpriteSlices.basePixels(new int[][]{oneX}, 2, 2));

        int[] threeX = {10, 20, 30, 40, 100, 101, 102, 103, 200, 201, 202, 203};
        assertArrayEquals(new int[]{10, 20, 30, 40}, SpriteSlices.basePixels(new int[][]{threeX}, 2, 2));

        assertNull(SpriteSlices.basePixels(null, 2, 2));
        assertNull(SpriteSlices.basePixels(new int[0][], 2, 2));
        assertNull(SpriteSlices.basePixels(new int[][]{null}, 2, 2));
        assertNull(SpriteSlices.basePixels(new int[][]{new int[6]}, 2, 2));
    }

    @Test
    void spliceBaseMipsPreservesNormalAndSpecularSlicesInThreeXLayout() {
        int[][] target = {
            {1, 2, 3, 4, 11, 12, 13, 14, 21, 22, 23, 24},
            {5, 15, 25},
        };
        assertTrue(SpriteSlices.isTripleLayout(target, 2, 2, 1));
        int[][] updated = {{91, 92, 93, 94}, {99}};
        SpriteSlices.spliceBaseMips(updated, target, 2, 2, 1);
        assertArrayEquals(new int[]{91, 92, 93, 94, 11, 12, 13, 14, 21, 22, 23, 24}, target[0]);
        assertArrayEquals(new int[]{99, 15, 25}, target[1]);
    }

    @Test
    void spliceBaseMipsHandlesOneXLayoutAndRejectsCorruptLayouts() {
        int[][] oneX = {{1, 2, 3, 4}, {5}};
        assertFalse(SpriteSlices.isTripleLayout(oneX, 2, 2, 1));
        SpriteSlices.spliceBaseMips(new int[][]{{7, 8, 9, 10}, {11}}, oneX, 2, 2, 1);
        assertArrayEquals(new int[]{7, 8, 9, 10}, oneX[0]);
        assertArrayEquals(new int[]{11}, oneX[1]);

        int[][] mismatch = {{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12}, {5}};
        assertThrows(IllegalStateException.class, () -> SpriteSlices.isTripleLayout(mismatch, 2, 2, 1));
        assertThrows(IllegalStateException.class, () -> SpriteSlices.isTripleLayout(oneX, 0, 2, 0));
        assertThrows(IllegalStateException.class, () -> SpriteSlices.isTripleLayout(oneX, 2, -1, 0));
        assertThrows(IllegalStateException.class, () -> SpriteSlices.isTripleLayout(oneX, 2, 2, -1));
        assertThrows(IllegalStateException.class, () -> SpriteSlices.frameFromStrip(new int[4], 2, 2, 1));
    }
}
