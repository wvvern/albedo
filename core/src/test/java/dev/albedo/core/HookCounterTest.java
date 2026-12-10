package dev.albedo.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HookCounterTest {
    @Test
    void aCounterDoesNotCountWithoutTheHarness() {
        HookCounter counter = new HookCounter("tint");
        counter.run();
        assertEquals(0, counter.runs());
    }
}
