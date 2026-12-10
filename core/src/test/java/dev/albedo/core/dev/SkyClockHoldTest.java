package dev.albedo.core.dev;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkyClockHoldTest {
    @Test
    void theClockRunsOnFromTheHeldTime() {
        SkyClockHold clock = new SkyClockHold();
        assertEquals(50.0, clock.seconds(50.0), "a clock that was never held has its own time");
        clock.hold(1234.5f);
        assertEquals(1234.5, clock.seconds(60.0));
        clock.run(70.0);
        assertEquals(1234.5, clock.seconds(70.0), 1e-9, "the clock does not jump when it runs again");
        assertEquals(1244.5, clock.seconds(80.0), 1e-9);
        clock.run(90.0);
        assertEquals(1254.5, clock.seconds(90.0), 1e-9, "a second run does not move the clock");
    }
}
