package dev.albedo.core.sky;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyBakePlanTest {
    @Test
    void clampsToPowerOfTwoAndSkipsWhenNotLargerThanCpu() {
        SkyBakePlan full = SkyBakePlan.forLimit(2048, 16384);
        assertNotNull(full);
        assertEquals(8192, full.width());
        assertEquals(4096, full.height());
        assertEquals(4, full.mipLevels());
        assertEquals(8, full.cols());
        assertEquals(4, full.rows());
        assertEquals(32, full.tileCount());
        assertEquals(full, SkyBakePlan.forLimit(2048, 8192));
        assertTrue(full == SkyBakePlan.forLimit(2048, 8192));

        SkyBakePlan mid = SkyBakePlan.forLimit(2048, 6000);
        assertNotNull(mid);
        assertEquals(4096, mid.width());
        assertEquals(2048, mid.height());
        assertEquals(3, mid.mipLevels());
        assertEquals(4, mid.cols());
        assertEquals(2, mid.rows());
        assertEquals(8, mid.tileCount());
        assertEquals(mid, SkyBakePlan.forLimit(2048, 4096));
        assertNotEquals(full, mid);

        assertNull(SkyBakePlan.forLimit(2048, 2048));
        assertNull(SkyBakePlan.forLimit(2048, 1024));
        assertNull(SkyBakePlan.forLimit(2048, 0));
    }

    @Test
    void tilesCoverUnitSquareWithEvenPixelBoundsAndMatchTileVertices() {
        SkyBakePlan plan = SkyBakePlan.forLimit(2048, 8192);
        assertNotNull(plan);
        float[] all = plan.tileVertices();
        assertEquals(plan.tileCount() * 30, all.length);
        double area = 0;
        for (int t = 0; t < plan.tileCount(); t++) {
            float[] quad = plan.tileQuad(t);
            assertEquals(30, quad.length);
            for (int i = 0; i < 30; i++) assertEquals(quad[i], all[t * 30 + i]);
            float u0 = quad[3], v0 = quad[4], u1 = quad[13], v1 = quad[14];
            assertTrue(u0 >= 0 && u1 <= 1 && u1 > u0);
            assertTrue(v0 >= 0 && v1 <= 1 && v1 > v0);
            int px0 = Math.round(u0 * plan.width()), px1 = Math.round(u1 * plan.width());
            int py0 = Math.round(v0 * plan.height()), py1 = Math.round(v1 * plan.height());
            assertEquals(0, px0 % 2);
            assertEquals(0, px1 % 2);
            assertEquals(0, py0 % 2);
            assertEquals(0, py1 % 2);
            area += (double) (u1 - u0) * (v1 - v0);
        }
        assertEquals(1.0, area, 1e-9);
        assertThrows(IndexOutOfBoundsException.class, () -> plan.tileQuad(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> plan.tileQuad(plan.tileCount()));
    }
}
