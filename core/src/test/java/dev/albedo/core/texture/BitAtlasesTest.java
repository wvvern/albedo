package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.ConfigFixtures;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.Toggle;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.albedo.core.texture.TextureFixtures.GRAY;
import static dev.albedo.core.texture.TextureFixtures.WHITE;
import static dev.albedo.core.texture.TextureFixtures.filled;
import static dev.albedo.core.texture.TextureFixtures.group;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BitAtlasesTest {
    private static final int RED = 0xFFFF0000, GREEN = 0xFF00FF00, BLUE = 0xFF0000FF;
    private static final String STONE = "minecraft:block/stone", SNOWBALL = "minecraft:item/snowball", MODDED = "mod:thing/gear";

    /** An atlas of 4 x 1 pixels: stone, snowball, a sprite that the store does not keep, and an empty pixel. */
    private static class FakeBackend implements BitAtlases.Backend<String> {
        final List<int[]> uploads = new ArrayList<int[]>();
        ChromaFrames.Size size = new ChromaFrames.Size(4, 1, 1);
        Object layout = "first";
        int copies;
        boolean fails;

        @Override public ChromaFrames.Size size(String atlas) { return size; }

        @Override public Object layout(String atlas) { return layout; }

        @Override
        public void sprites(Object id, String atlas, BitAtlases.Sprites out) {
            int x = 0;
            for (String name : new String[]{STONE, SNOWBALL, MODDED}) out.sprite(name, () -> filled(1, 1, GRAY), x++, 0, 1, 1, 0);
        }

        @Override
        public void upload(Object id, int width, int height, int[] argb) {
            copies = 1;
            if (fails) throw new IllegalStateException("broken");
            uploads.add(argb);
        }

        @Override public void drop(Object id) { copies = 0; }

        int[] last() { return uploads.get(uploads.size() - 1); }
    }

    private final TextureStore store = new TextureStore();
    private final FakeBackend backend = new FakeBackend();
    private final BitAtlases<String> bits = new BitAtlases<String>(backend);
    private final List<String> warnings = new ArrayList<String>();
    private Map<Object, String> atlases = Collections.<Object, String>singletonMap("blocks", "atlas");

    BitAtlasesTest() {
        for (String name : new String[]{STONE, SNOWBALL}) {
            store.record(name, Layout.of(name), filled(1, 1, GREEN), pixels -> true, null);
        }
    }

    /** White blocks and the given particles. */
    private static Profile profile(Appearance look, boolean on, Rule... groups) {
        CategorySettings particles = new CategorySettings(look, false, Arrays.asList(groups)).withItemBits(on);
        return new Profile("test", Collections.<Category, CategorySettings>emptyMap(), Collections.<Toggle>singleton(Toggle.FOLIAGE))
                .with(Category.BLOCKS, new CategorySettings(Appearance.solid(WHITE), false, Collections.<Rule>emptyList()))
                .with(Category.PARTICLES, particles);
    }

    private static Policy policy(Appearance look, Rule... groups) {
        return Policy.of(profile(look, true, groups));
    }

    private void update(Policy policy) {
        bits.update(policy, store, () -> atlases, (message, error) -> warnings.add(message));
    }

    @Test
    void theBitsTakeTheLookOfTheParticles() {
        update(policy(Appearance.solid(RED)));
        assertArrayEquals(new int[]{RED, RED, RED, 0}, backend.last());
        assertArrayEquals(new int[]{GREEN}, store.original(SNOWBALL).argb(), "the originals stay");
    }

    @Test
    void aGroupOfTheParticlesNamesAnItemAndTheRestKeepTheirOwnLook() {
        update(policy(Appearance.ORIGINAL, group("snowball", Appearance.solid(RED))));
        assertArrayEquals(new int[]{WHITE, RED, GRAY, 0}, backend.last(), "stone is white as the blocks, and the modded sprite as it is");
    }

    @Test
    void aSpriteOverTheBudgetGetsItsOwnLookOnlyOnce() {
        // The sprites have the pixels that the load gave them, so their own look must not paint them again.
        bits.update(policy(Appearance.ORIGINAL, group("snowball", Appearance.solid(RED))), new TextureStore(0), () -> atlases,
                (message, error) -> warnings.add(message));
        assertArrayEquals(new int[]{GRAY, RED, GRAY, 0}, backend.last());
    }

    @Test
    void theSwitchOffOrVanillaParticlesNeedNoCopy() {
        update(Policy.of(profile(Appearance.solid(RED), false)));
        update(policy(Appearance.ORIGINAL));
        update(policy(Appearance.ORIGINAL, group("snowball", Appearance.ORIGINAL)));
        update(Policy.DISABLED);
        assertEquals(0, backend.uploads.size());

        update(policy(Appearance.solid(RED)));
        assertEquals(1, backend.copies);
        update(Policy.DISABLED);
        assertEquals(0, backend.copies, "off frees the copy");
        update(policy(Appearance.solid(RED)));
        assertEquals(2, backend.uploads.size(), "on makes it again");
    }

    @Test
    void onlyAChangeOfTheLooksOrOfTheAtlasMakesANewCopy() {
        Profile red = profile(Appearance.solid(RED), true);
        Policy now = Policy.of(red);
        update(now);
        update(now);
        update(Policy.of(red.with(Toggle.FULLBRIGHT, true)));
        assertEquals(1, backend.uploads.size());
        update(policy(Appearance.solid(BLUE)));
        assertEquals(2, backend.uploads.size());
        assertEquals(BLUE, backend.last()[1]);
        backend.layout = "reloaded";
        update(policy(Appearance.solid(BLUE)));
        assertEquals(3, backend.uploads.size());
    }

    @Test
    void anAtlasThatIsNotUploadedYetIsTakenLater() {
        ChromaFrames.Size size = backend.size;
        backend.size = null;
        update(policy(Appearance.solid(RED)));
        assertEquals(0, backend.uploads.size());
        backend.size = size;
        update(policy(Appearance.solid(RED)));
        assertEquals(1, backend.uploads.size());
        atlases = new HashMap<Object, String>();
        update(policy(Appearance.solid(RED)));
        assertEquals(0, backend.copies, "an atlas that is gone has no copy");
    }

    @Test
    void aFailureFreesTheCopyAndWarnsOnce() {
        backend.fails = true;
        update(policy(Appearance.solid(RED)));
        update(policy(Appearance.solid(BLUE)));
        assertEquals(1, warnings.size());
        assertEquals(0, backend.copies);
    }

    @Test
    void switchingOffAndOnAgainTriesAgainAfterAFailure() {
        backend.fails = true;
        update(policy(Appearance.solid(RED)));
        assertEquals(1, warnings.size());
        update(Policy.of(profile(Appearance.solid(RED), false)));
        backend.fails = false;
        update(policy(Appearance.solid(RED)));
        assertEquals(1, backend.copies, "the copy is made again");
        assertArrayEquals(new int[]{RED, RED, RED, 0}, backend.last());
        assertEquals(1, warnings.size());
    }

    @Test
    void aFullHeapKeepsTheLookOfTheGameAndWarns() {
        FakeBackend full = new FakeBackend() {
            @Override
            public void upload(Object id, int width, int height, int[] argb) {
                throw new OutOfMemoryError("test");
            }
        };
        new BitAtlases<String>(full).update(policy(Appearance.solid(RED)), store, () -> atlases, (message, error) -> warnings.add(message));
        assertEquals(1, warnings.size());
        assertEquals(0, full.copies);
    }

    @Test
    void anAtlasThatIsTooLargeWarnsOnceAndHasNoCopy() {
        backend.size = new ChromaFrames.Size(16384, 16384, 1);
        Policy now = policy(Appearance.solid(RED));
        update(now);
        update(now);
        assertEquals(1, warnings.size());
        assertEquals(0, backend.uploads.size());
    }

    @Test
    void movingChromaStandsStillInItsColor() {
        Appearance solid = Appearance.solid(GRAY);
        PixelBuffer.Heap moving = filled(1, 1, GREEN), still = filled(1, 1, GREEN);
        BitAtlases.paint(SNOWBALL, policy(solid.withEffects(0, 0, Chroma.of(100))), moving);
        BitAtlases.paint(SNOWBALL, policy(solid.withEffects(0, 0, ConfigFixtures.still(Chroma.of(100)))), still);
        assertNotEquals(GRAY, moving.getArgb(0, 0), "the bits have a Chroma color");
        assertArrayEquals(still.argb(), moving.argb());
    }

    @Test
    void theFirstFrameOfAStripGoesIntoTheAtlasWithItsBorder() {
        TextureStore strips = new TextureStore();
        int[] strip = {RED, GREEN, BLUE, WHITE, GRAY, GRAY, GRAY, GRAY}; // two frames of 2 x 2
        strips.record(SNOWBALL, Layout.of(SNOWBALL), new PixelBuffer.Heap(2, 4, strip), pixels -> true, null);
        FakeBackend one = new FakeBackend() {
            @Override
            public void sprites(Object id, String atlas, BitAtlases.Sprites out) {
                out.sprite(SNOWBALL, () -> filled(1, 1, 0), 0, 0, 2, 2, 1);
            }
        };
        one.size = new ChromaFrames.Size(4, 4, 1);
        // Only stone changes, so the snowball keeps its pixels.
        new BitAtlases<String>(one).update(policy(Appearance.ORIGINAL, group("stone", Appearance.solid(RED))), strips, () -> atlases,
                (message, error) -> warnings.add(message));
        assertArrayEquals(new int[]{RED, RED, GREEN, GREEN, RED, RED, GREEN, GREEN, BLUE, BLUE, WHITE, WHITE, BLUE, BLUE, WHITE, WHITE}, one.last());
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void theSwitchChangesNoTextureOfTheGame() {
        Policy off = Policy.of(ConfigFixtures.with(Category.PARTICLES, CategorySettings.UNTOUCHED));
        Policy on = Policy.of(ConfigFixtures.with(Category.PARTICLES, CategorySettings.UNTOUCHED.withItemBits(true)));
        assertTrue(off.sameTextures(on) && off.sameMeshes(on), "a pack over the texture budget needs no reload for it");
    }
}
