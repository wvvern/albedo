package dev.albedo.core.sky;

import dev.albedo.core.shader.ShaderSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SkyScaleTest {
    @Test
    void theSmallTargetIsRoundedAndNeverEmpty() {
        assertEquals(1366, SkyScale.size(1366, SkyScale.FULL));
        assertEquals(137, SkyScale.size(1366, 10));
        assertEquals(71, SkyScale.size(705, 10));
        assertEquals(353, SkyScale.size(705, 50));
        assertEquals(1, SkyScale.size(3, 10));
        assertEquals(15565, SkyScale.size(16384, 95));
        assertArrayEquals(new float[] {137, 71, 1366, 705}, SkyScale.block(137, 71, 1366, 705));
    }

    @Test
    void onlyLessThanFullIsScaled() {
        assertFalse(SkyScale.applies(SkyScale.FULL));
        assertTrue(SkyScale.applies(SkyScale.FULL - SkyScale.STEP));
        assertEquals(SkyScale.MIN, SkyScale.clamp(0));
        assertEquals(SkyScale.FULL, SkyScale.clamp(400));
        assertEquals(35, SkyScale.clamp(35));
    }

    @Test
    void onlyAPercentAboveTwentyNeedsTheMask() {
        assertFalse(SkyScale.masks(SkyScale.MIN));
        assertFalse(SkyScale.masks(20));
        assertTrue(SkyScale.masks(25));
        assertTrue(SkyScale.masks(95));
    }

    @Test
    void theMaskReadsThePixelsOfEachTexelAndMissesNone() throws IOException {
        String glsl = ShaderSource.readInclude("albedo:sky_mask.glsl");
        assertTrue(glsl.contains("max(ceil(vec2(texel) * pixels - 0.51), 0.0)"), glsl);
        assertTrue(glsl.contains("min(ceil(vec2(texel + 1) * pixels - 0.49), SkyScale.zw)"), glsl);
        for (int large : new int[] {1, 2, 3, 7, 480, 705, 1080, 1366, 2560, 16384}) {
            for (int percent = SkyScale.MIN; percent < SkyScale.FULL; percent += SkyScale.STEP) {
                int small = SkyScale.size(large, percent);
                float pixels = (float) large / small;
                for (int i = 0; i < large; i++) {
                    long place = (2L * i + 1) * small, unit = 2L * large;
                    int texel = (int) (place / unit);
                    int first = (int) Math.max(Math.ceil(texel * pixels - 0.51f), 0);
                    int end = (int) Math.min(Math.ceil((texel + 1) * pixels - 0.49f), large);
                    String what = large + " at " + percent + " %, pixel " + i;
                    assertTrue(first <= i && i < end, what);
                    assertTrue(end - first <= Math.ceil(pixels) + 1, what);
                }
            }
        }
    }
}
