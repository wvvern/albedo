package dev.albedo.core.dev;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HarnessImagesTest {
    @Test
    void onlyOpaquePixelsWithTheHueAreTinted() {
        int[] argb = {0xFFFFAB88, 0xFFD02100, 0xFF51DAD9, 0xFF808080, 0x00FFFFFF}; // light red, dark red, cyan, gray, a hole
        assertEquals(0.5, HarnessImages.tinted(argb, 0xFF5555));
        assertEquals(0, HarnessImages.tinted(new int[4], 0xFF5555));
    }
}
