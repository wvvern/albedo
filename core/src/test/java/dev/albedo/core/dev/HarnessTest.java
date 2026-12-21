package dev.albedo.core.dev;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.SkyRender;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Test
    void withSkyRenderUpdatesGlobalConfigWithoutForkingBuiltIn() {
        Config c = HarnessConfigCommands.withSkyRender(Config.defaults(), "fast_8k");
        assertEquals(SkyRender.FAST_8K, c.skyRender());
        assertEquals("blue-hour", c.activeProfileName());
        assertTrue(c.customProfiles().isEmpty());
        assertEquals(SkyRender.FAST, HarnessConfigCommands.withSkyRender(c, "FAST").skyRender());
        assertEquals(SkyRender.SHARP, HarnessConfigCommands.withSkyRender(c, "sharp").skyRender());
        assertThrows(IllegalArgumentException.class, () -> HarnessConfigCommands.withSkyRender(c, "ultra"));
    }
}
