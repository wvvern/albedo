package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.texture.TextureFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class ParticleTintsTest {
    private static final String SMOKE = "minecraft:particle/generic_3", STONE = "minecraft:block/stone";
    /** The color of a smoke particle in the game, which is almost black. */
    private static final float[] DARK = {0.25f, 0.2f, 0.1f};

    private static final class Fake implements ParticleTints.Particle {
        float[] color = DARK;

        @Override
        public void albedoColor(float r, float g, float b) {
            color = new float[]{r, g, b};
        }
    }

    private boolean bits, chroma = true;
    private int lookups;
    private final ParticleTints<String> tints = new ParticleTints<String>(location -> {
        lookups++;
        return ParticleTints.key(location, bits);
    }, location -> chroma);

    private float[] drawn(Policy policy, String location) {
        Fake p = new Fake();
        tints.begin(policy, p, location, p.color[0], p.color[1], p.color[2]);
        float[] color = p.color;
        tints.end();
        assertArrayEquals(DARK, p.color, "the particle has its own color again");
        return color;
    }

    private static void assertGray(float l, float[] color) {
        assertArrayEquals(new float[]{l, l, l}, color, 1e-5f);
    }

    @Test
    void aPickedColorLosesTheColorOfTheParticle() {
        assertGray(1, drawn(particles(Appearance.solid(0xFFFF0000)), SMOKE));
        assertGray(1, drawn(particles(Appearance.of(Appearance.Mode.RECOLOR)), SMOKE));
    }

    @Test
    void grayscaleKeepsOnlyTheBrightness() {
        assertGray(0.25f * 0.299f + 0.2f * 0.587f + 0.1f * 0.114f, drawn(particles(Appearance.of(Appearance.Mode.GRAYSCALE)), SMOKE));
    }

    @Test
    void theOtherLooksKeepTheColorUnlessChromaColorsTheTexture() {
        assertSame(DARK, drawn(Policy.DISABLED, SMOKE));
        assertSame(DARK, drawn(particles(Appearance.ORIGINAL), SMOKE));
        Appearance average = Appearance.of(Appearance.Mode.AVERAGE);
        assertSame(DARK, drawn(particles(average), SMOKE));
        assertGray(1, drawn(particles(average.withEffects(0, 0, Chroma.of(50))), SMOKE));
    }

    @Test
    void chromaCountsOnlyWhereTheTextureHasIt() {
        Policy policy = particles(Appearance.of(Appearance.Mode.AVERAGE).withEffects(0, 0, Chroma.of(50)));
        chroma = false;
        assertSame(DARK, drawn(policy, SMOKE), "a sheet gets the average color and no Chroma");
        Appearance gray = Appearance.of(Appearance.Mode.GRAYSCALE).withEffects(0, 0, Chroma.of(50));
        assertGray(PixelTransformer.luma(DARK[0], DARK[1], DARK[2]), drawn(particles(gray), SMOKE));
        assertGray(1, drawn(particles(Appearance.solid(0xFFFF0000).withEffects(0, 0, Chroma.of(50))), SMOKE));
    }

    @Test
    void theStartOfTheGpuPassLooksUpTheTexturesAgain() {
        Policy policy = particles(Appearance.of(Appearance.Mode.AVERAGE).withEffects(0, 0, Chroma.of(50)));
        chroma = false;
        assertSame(DARK, drawn(policy, SMOKE));
        chroma = true;
        tints.gpuHue(true);
        assertGray(1, drawn(policy, SMOKE));
        tints.gpuHue(true);
        drawn(policy, SMOKE);
        assertEquals(2, lookups, "kept while the pass runs");
    }

    @Test
    void aParticleThatDrawsTwiceInARowKeepsItsOwnColor() {
        for (Appearance look : new Appearance[]{Appearance.solid(0xFFFF0000), Appearance.of(Appearance.Mode.GRAYSCALE)}) {
            Policy policy = particles(look);
            Fake p = new Fake();
            for (int i = 0; i < 3; i++) tints.begin(policy, p, SMOKE, p.color[0], p.color[1], p.color[2]);
            float[] again = p.color;
            tints.end();
            assertArrayEquals(DARK, p.color);
            assertArrayEquals(drawn(policy, SMOKE), again, 1e-5f, "as dark as when it draws once");
        }
    }

    @Test
    void aColorThatTheParticleSetBetweenTwoDrawsCounts() {
        float[] fresh = {0.5f, 0.1f, 0.3f};
        Policy policy = particles(Appearance.of(Appearance.Mode.GRAYSCALE));
        for (Policy second : new Policy[]{policy, Policy.DISABLED}) {
            Fake p = new Fake();
            tints.begin(policy, p, SMOKE, DARK[0], DARK[1], DARK[2]);
            p.color = fresh; // as DustColorTransitionParticle does in its render
            tints.begin(second, p, SMOKE, fresh[0], fresh[1], fresh[2]);
            if (second == policy) assertGray(PixelTransformer.luma(0.5f, 0.1f, 0.3f), p.color);
            else assertArrayEquals(fresh, p.color, "a look that keeps the color keeps the new one");
            tints.end();
            assertArrayEquals(fresh, p.color);
        }
    }

    @Test
    void theGroupOfTheTextureDecides() {
        Policy policy = particles(Appearance.solid(0xFFFF0000), group("generic_*", Appearance.ORIGINAL));
        assertSame(DARK, drawn(policy, SMOKE));
        assertGray(1, drawn(policy, "minecraft:particle/flame"));
    }

    @Test
    void bitsOfItemsAndBlocksChangeOnlyWhileTheyHaveTheLookOfTheParticles() {
        Policy policy = particles(Appearance.solid(0xFFFF0000));
        assertSame(DARK, drawn(policy, STONE));
        bits = true;
        tints.clear();
        assertGray(1, drawn(policy, STONE));
    }

    @Test
    void theNextParticleGivesTheOneBeforeItsColorBack() {
        Policy policy = particles(Appearance.solid(0xFFFF0000));
        Fake first = new Fake(), second = new Fake();
        tints.begin(policy, first, SMOKE, DARK[0], DARK[1], DARK[2]);
        tints.begin(policy, second, SMOKE, DARK[0], DARK[1], DARK[2]);
        assertArrayEquals(DARK, first.color);
        assertGray(1, second.color);
        assertEquals(1, lookups, "one lookup for one texture");
        tints.end();
        assertArrayEquals(DARK, second.color);
    }

    @Test
    void theCellsOfASheetAreItsTiles() {
        List<TextureKey> cells = Arrays.asList(ParticleTints.cells("minecraft:textures/particle/particles.png"));
        assertEquals(256, cells.size());
        assertEquals("minecraft:generic_7", cells.get(7).id());
        assertEquals("minecraft:flash", cells.get(2 * 16 + 4).id());
        assertEquals("minecraft:flash", cells.get(5 * 16 + 7).id());
        assertEquals("minecraft:damage", cells.get(67).id());
        assertEquals("minecraft:glitter_7", cells.get(183).id());
        assertEquals("minecraft:particles", cells.get(255).id(), "a cell without a tile is the sheet");
        assertEquals(new TextureKey(Category.PARTICLES, "minecraft:sweep_5"), ParticleTints.cells("minecraft:textures/entity/sweep.png")[5]);
    }
}
