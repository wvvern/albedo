package dev.albedo.core.dev;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HarnessTest {
    @Test
    void theCloudsCommandMarksCloudsInTheWrongState() {
        assertEquals("clouds hidden", Harness.cloudsLine(false, "hidden"));
        assertEquals("clouds shown", Harness.cloudsLine(true, "shown"));
        assertEquals("! clouds shown, expected hidden", Harness.cloudsLine(true, "hidden"));
        assertEquals("! clouds hidden, expected shown", Harness.cloudsLine(false, "shown"));
        assertThrows(IllegalArgumentException.class, () -> Harness.cloudsLine(true, "off"));
    }

    @Test
    void theFrameChangedLineFailsBelowItsLimit() {
        assertEquals("framechanged water: mean 20.0 steps (limit 8.0)", Harness.frameChangedLine("water", 20));
        assertEquals("! framechanged water: mean 0.3 steps (limit 8.0): the frame did not change", Harness.frameChangedLine("water", 0.3));
    }

    @Test
    void theHooksLineShowsTheRunsOfEachHook() {
        LongAdder ran = new LongAdder();
        ran.add(2);
        String line = HookRuns.line(Arrays.asList("afterSolid", "tint"), Collections.singletonMap("afterSolid", ran));
        assertEquals("hooks: afterSolid=2 tint=0", line);
    }

    @Test
    void theQuadOfASkyDrawCoversTheImageWithTheDirectionsOfTheViewCorners() {
        float[] whole = new Harness.SkyDraw(null, null, 1, 1, 1, null).quad();
        assertEquals(6 * 5, whole.length);
        assertArrayEquals(new float[] {0, 0, 0, 1, 1}, Arrays.copyOfRange(whole, 10, 15), "the third vertex is the bottom right");
        float[] view = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
        float[] quad = new Harness.SkyDraw(null, null, 1, 1, 1, view).quad();
        assertArrayEquals(new float[] {7, 8, 9, 1, 1}, Arrays.copyOfRange(quad, 10, 15), "the bottom right takes the third corner");
        assertArrayEquals(new float[] {10, 11, 12, 1, 0}, Arrays.copyOfRange(quad, 25, 30), "the top right takes the fourth corner");
    }
}
