package dev.albedo.core.menu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GridTest {
    @ParameterizedTest
    @CsvSource({"24,16,640,150,1", "24,16,1280,180,2", "24,16,300,90,1", "24,16,1600,700,2", "9,32,640,150,1", "9,32,900,600,1.5",
        "16,32,2000,900,2.5", "1,16,640,150,1", "200,16,640,150,1", "5,16,500,400,1"})
    void allTexturesAreInsideAndDoNotTouch(int count, int tile, int width, int height, float scale) {
        Grid g = new Grid(count, tile, width, height, scale);
        assertTrue(g.shown > 0 && g.shown <= count);
        for (int i = 0; i < g.shown; i++) {
            assertTrue(g.x(i) >= 0 && g.x(i) + 16 * g.step <= width, "x of " + i);
            assertTrue(g.y(i) >= 0 && g.y(i) + tile * g.step <= height, "y of " + i);
            if (i % g.columns > 0) assertTrue(g.x(i) > g.x(i - 1) + 16 * g.step);
        }
        assertEquals(g.x(0), width - g.x(Math.min(g.shown, g.columns) - 1) - 16 * g.step, 1, "in the middle");
    }

    @Test
    void aHighPreviewShowsAllOfThemAsLargeAsItCan() {
        assertEquals(24, new Grid(24, 16, 1200, 500, 1).shown);
        assertTrue(new Grid(24, 16, 1200, 500, 1).step > new Grid(24, 16, 700, 300, 1).step);
        assertTrue(new Grid(9, 32, 900, 600, 1).step > new Grid(9, 32, 900, 150, 1).step);
    }

    @ParameterizedTest
    @CsvSource({"2,16,6", "5,16,6", "4,16,6", "9,32,3"})
    void aFewTexturesAreLarge(int count, int tile, int step) {
        Grid g = new Grid(count, tile, 780, 126, 1);
        assertEquals(step, g.step);
        assertEquals(count, g.shown);
    }

    @Test
    void aLowPreviewFillsItsRowsWhereNotAllFit() {
        Grid g = new Grid(200, 16, 780, 126, 1);
        assertEquals(3, g.step);
        assertEquals(2 * g.columns, g.shown);
        assertTrue(new Grid(16, 32, 500, 126, 1).shown < 16, "no player gets smaller than the preview is high");
    }

    @Test
    void aHighPreviewLeavesOutWhatWouldBeTooSmall() {
        Grid g = new Grid(25, 16, 438, 250, 1);
        assertEquals(3, g.step);
        assertEquals(6, g.columns);
        assertEquals(24, g.shown);
    }

    @Test
    void aPreviewWithoutRoomOrTexturesIsNoError() {
        assertEquals(0, new Grid(0, 16, 600, 150, 1).shown);
        assertTrue(new Grid(24, 16, 10, 5, 1).step >= 1);
    }
}
