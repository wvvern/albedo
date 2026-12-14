package dev.albedo.core.sky;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyLightTest {
    @Test
    void daylightFollowsTheVanillaSky() {
        assertEquals(1f, SkyLight.brightness(6000, 0, 0), 1e-4f);
        assertEquals(SkyLight.NIGHT, SkyLight.brightness(18000, 0, 0), 1e-4f);
        assertEquals(0.7f, SkyLight.brightness(6000, 1, 0), 1e-4f);
        assertEquals(1f, SkyLight.of(SkyPresets.NEBULA, 18000, 0, 0));
    }

    @Test
    void noTimeAndNoWeatherIsNearBlack() {
        for (int time = 0; time < SkyLight.DAY_TICKS; time += 100) {
            for (float weather : new float[] {0, 0.5f, 1}) {
                assertTrue(SkyLight.brightness(time, weather, 0) >= SkyLight.NIGHT);
                assertTrue(SkyLight.brightness(time, weather, weather) >= SkyLight.NIGHT);
            }
        }
        assertTrue(SkyLight.NIGHT >= 0.5f && SkyLight.NIGHT <= 0.7f, "dim, and clearly to see");
    }

    @Test
    void theLightChangesSmoothlyAtDuskAndDawn() {
        float last = SkyLight.brightness(0, 0, 0), lastStep = last - SkyLight.brightness(-1, 0, 0);
        for (int time = 1; time <= SkyLight.DAY_TICKS; time++) {
            float now = SkyLight.brightness(time, 0, 0), step = now - last;
            assertTrue(Math.abs(step) < 0.001f, "a step of " + step + " at " + time);
            assertTrue(Math.abs(step - lastStep) < 0.00005f, "a bend at " + time);
            last = now;
            lastStep = step;
        }
    }
}
