package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyRender;
import dev.albedo.core.config.SkyTurning;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyGpuBakeTest {
    private static SkyImage fast8k(SkyDesign design) {
        return SkyGenerator.bake(design, 64, 32).with(design, SkyRender.FAST_8K);
    }

    @Test
    void stepsAcrossFramesToReadyAndPreservesAcrossNonBakeEdits() {
        SkyGpuBake bake = new SkyGpuBake();
        SkyImage img = fast8k(SkyPresets.DUSK);
        assertTrue(bake.pendingFor(img));
        assertFalse(bake.readyFor(img));

        int frames = 0;
        SkyGpuBake.Step step = bake.sync(img, 4096);
        assertEquals(SkyGpuBake.Step.Kind.BAKE, step.kind);
        assertTrue(step.first);
        assertEquals(0, step.startTile);
        assertEquals(2, step.endTile);
        while (step.kind == SkyGpuBake.Step.Kind.BAKE) {
            assertFalse(bake.readyFor(img));
            assertTrue(bake.pendingFor(img));
            bake.advance(step.endTile);
            frames++;
            step = bake.sync(img, 4096);
        }
        assertEquals(4, frames);
        assertEquals(SkyGpuBake.Step.Kind.NONE, step.kind);
        assertTrue(bake.readyFor(img));
        assertFalse(bake.pendingFor(img));

        SkyImage turned = img.withDesign(img.design().withTurning(SkyTurning.STILL.withAmount(50)));
        assertEquals(img.bakedSerial(), turned.bakedSerial());
        assertEquals(SkyGpuBake.Step.Kind.NONE, bake.sync(turned, 4096).kind);
        assertTrue(bake.readyFor(turned));
        assertFalse(bake.pendingFor(turned));
    }

    @Test
    void releasesImmediatelyOnModeSwitchOrNullOrUnsupportedGpu() {
        SkyGpuBake bake = new SkyGpuBake();
        SkyImage img = fast8k(SkyPresets.DUSK);
        SkyGpuBake.Step step = bake.sync(img, 4096);
        bake.advance(step.endTile);
        assertTrue(bake.releaseIfInactive(img.with(img.design(), SkyRender.SHARP)));
        assertFalse(bake.releaseIfInactive(null));
        assertFalse(bake.readyFor(img));

        SkyImage baked2k = SkyGenerator.bake(SkyPresets.DUSK, 2048, 1024).with(SkyPresets.DUSK, SkyRender.FAST_8K);
        assertEquals(SkyGpuBake.Step.Kind.NONE, bake.sync(baked2k, 2048).kind);
        assertFalse(bake.pendingFor(baked2k));
        assertFalse(bake.readyFor(baked2k));

        SkyGpuBake.Step active = bake.sync(img, 8192);
        assertEquals(SkyGpuBake.Step.Kind.BAKE, active.kind);
        assertEquals(0, active.firstVertex());
        assertEquals(12, active.vertexCount());
        assertEquals(SkyGpuBake.Step.Kind.RELEASE, bake.sync(null, 8192).kind);
        assertEquals(SkyGpuBake.Step.Kind.NONE, bake.sync(null, 8192).kind);

        assertEquals(SkyGpuBake.Step.Kind.BAKE, bake.sync(img, 8192).kind);
        assertEquals(SkyGpuBake.Step.Kind.RELEASE, bake.sync(baked2k, 2048).kind);

        SkyGpuBake.Step planA = bake.sync(img, 8192);
        bake.advance(planA.endTile);
        SkyGpuBake.Step planB = bake.sync(img, 4096);
        assertEquals(SkyGpuBake.Step.Kind.BAKE, planB.kind);
        assertTrue(planB.first);
        assertEquals(4096, planB.plan.width());
    }

    @Test
    void latchesFailurePerBakedSerialAndRetriesOnNewDesign() {
        SkyGpuBake bake = new SkyGpuBake();
        SkyImage first = fast8k(SkyPresets.DUSK);
        assertEquals(SkyGpuBake.Step.Kind.BAKE, bake.sync(first, 4096).kind);
        bake.fail();
        assertEquals(SkyGpuBake.Step.Kind.NONE, bake.sync(first, 4096).kind);
        assertFalse(bake.readyFor(first));
        assertFalse(bake.pendingFor(first));

        SkyImage second = fast8k(SkyPresets.NEBULA);
        assertFalse(bake.readyFor(second));
        assertTrue(bake.pendingFor(second));
        SkyGpuBake.Step retry = bake.sync(second, 4096);
        assertEquals(SkyGpuBake.Step.Kind.BAKE, retry.kind);
        assertTrue(retry.first);
    }

    @Test
    void skipsWhenDesignExceedsMaxTerms() {
        SkyDesign many = SkyDesign.NONE.withAdded(SkyLayer.Kind.GRADIENT);
        for (int i = 0; i < SkyProgram.MAX_TERMS + 1; i++) many = many.withAdded(SkyLayer.Kind.BLUR);
        SkyImage img = fast8k(many);
        assertFalse(img.drawsFast8k());
        SkyGpuBake bake = new SkyGpuBake();
        assertEquals(SkyGpuBake.Step.Kind.NONE, bake.sync(img, 8192).kind);
        assertFalse(bake.pendingFor(img));
    }
}
