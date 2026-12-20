package dev.albedo.core.dev;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarnessTest {
    @Test
    void cloudsLineDistinguishesShaderPackDisableFromAlbedoHiding() {
        assertEquals("clouds shown", Harness.cloudsLine(true, false, false, "shown"));
        assertEquals("clouds hidden", Harness.cloudsLine(false, false, true, "hidden"));
        assertTrue(Harness.cloudsLine(false, false, false, "shown").startsWith(HarnessLog.FAIL_PREFIX));
        assertEquals("clouds hidden (shader pack)", Harness.cloudsLine(false, true, false, "shown"));
        assertTrue(Harness.cloudsLine(false, true, true, "shown").startsWith(HarnessLog.FAIL_PREFIX));
    }
}
