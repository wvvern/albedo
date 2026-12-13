package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.albedo.core.texture.TextureFixtures.PARTICLES;
import static dev.albedo.core.texture.TextureFixtures.WHITE;
import static dev.albedo.core.texture.TextureFixtures.cellColor;
import static dev.albedo.core.texture.TextureFixtures.cells;
import static dev.albedo.core.texture.TextureFixtures.group;
import static dev.albedo.core.texture.TextureFixtures.paint;
import static dev.albedo.core.texture.TextureFixtures.particles;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutTest {
    private static final String PAINTINGS = "minecraft:textures/painting/paintings_kristoffer_zetterstrand.png";
    private static final String EXPLOSION = "minecraft:textures/entity/explosion.png";
    private static final int RED = 0xFFFF0000;

    private static Layout sheet(String location) {
        Layout layout = Layout.of(location);
        assertFalse(layout.tiles().isEmpty(), location + " is a sheet");
        return layout;
    }

    private static Layout.Tile tile(Layout layout, String id) {
        for (Layout.Tile t : layout.tiles()) if (t.key().id().equals("minecraft:" + id)) return t;
        throw new AssertionError("no tile " + id);
    }

    /** The color at the center of a cell of the 16 x 16 grid. */
    private static int at(PixelBuffer img, int col, int row) {
        return img.getArgb((col * 2 + 1) * img.width() / 32, (row * 2 + 1) * img.height() / 32);
    }

    @Test
    void sheetTilesFitTheGridWithoutOverlap() {
        for (String location : new String[]{PARTICLES, PAINTINGS, EXPLOSION}) {
            Layout layout = sheet(location);
            Set<String> ids = new HashSet<String>();
            boolean[][] used = new boolean[16][16];
            for (Layout.Tile t : layout.tiles()) {
                assertTrue(ids.add(t.key().category() + "/" + t.key().id()), "unique id " + t.key());
                int[] b = layout.bounds(t, 16, 16);
                for (int y = b[1]; y < b[3]; y++) {
                    for (int x = b[0]; x < b[2]; x++) {
                        assertFalse(used[y][x], "overlap at " + x + "," + y + " of " + t.key());
                        used[y][x] = true;
                    }
                }
            }
        }
    }

    /** The least alpha of a texture after each look that can make it see-through. */
    private static int[] leastAlphas(String location, PixelBuffer.Heap original) {
        Appearance[] looks = {
            Appearance.of(Appearance.Mode.HIDDEN), Appearance.solid(0x0000FF00), Appearance.solid(0x2000FF00),
            Appearance.of(Appearance.Mode.RECOLOR).withColor(0x2000FF00),
            Appearance.solid(0x0000FF00).withAlpha(Appearance.Alpha.OPAQUE), Appearance.solid(0x2000FF00).withAlpha(Appearance.Alpha.BINARY),
        };
        int[] out = new int[looks.length];
        for (int i = 0; i < looks.length; i++) {
            PixelBuffer.Heap img = original.copy();
            TextureFixtures.paint(Layout.of(location), Collections.singletonList(looks[i]), img);
            out[i] = 255;
            for (int p : img.argb()) out[i] = Math.min(out[i], p >>> 24);
        }
        return out;
    }

    @Test
    void anOpaqueBlockStaysOpaqueInEveryLook() {
        int[] opaque = {255, 255, 255, 255, 255, 255};
        for (String location : new String[]{"minecraft:block/grass_block_top", "minecraft:blocks/grass_top", "mod:block/ore",
            "minecraft:optifine/ctm/grass/0", "pack:custom/meadow"}) {
            assertArrayEquals(opaque, leastAlphas(location, TextureFixtures.filled(16, 16, RED)), location);
        }
        PixelBuffer.Heap strip = TextureFixtures.filled(16, 32, RED);
        for (int i = 256; i < 512; i++) strip.setArgb(i % 16, i / 16, 0);
        Layout.of("minecraft:block/lamp").paint(Collections.singletonList(Appearance.of(Appearance.Mode.HIDDEN)), strip, false);
        assertEquals(0xFF000000, strip.getArgb(3, 3), "a hidden block is black");
        assertEquals(0, strip.getArgb(3, 20), "an empty frame of an animation stays empty");
    }

    @Test
    void aFewHolesDoNotMakeABlockSeeThrough() {
        PixelBuffer.Heap img = TextureFixtures.filled(16, 16, RED);
        for (int i = 0; i < 16; i++) img.setArgb(i, 0, 0);
        Layout layout = Layout.of("minecraft:block/grass_block_top");
        List<Appearance> hidden = Collections.singletonList(Appearance.of(Appearance.Mode.HIDDEN));
        PixelBuffer.Heap painted = img.copy();
        layout.paint(hidden, painted, false);
        assertEquals(0xFF000000, painted.getArgb(0, 1));
        assertEquals(0, painted.getArgb(0, 0), "the hole stays");
        for (int i = 0; i < 16; i++) img.setArgb(i, 1, 0); // 14 of 16, such as leaves
        layout.paint(hidden, img, false);
        assertEquals(0, img.getArgb(5, 5));
    }

    @Test
    void whatIsNoOpaqueBlockCanStillBeHidden() {
        assertArrayEquals(new int[]{0, 0, 0x16, 0x16, 0, 0x20}, leastAlphas("minecraft:block/ice", TextureFixtures.filled(16, 16, 0xB0FFFFFF)));
        for (String location : new String[]{"minecraft:item/diamond", "minecraft:particle/flame", "minecraft:block/lava_still",
            "minecraft:textures/entity/pig/pig.png", "minecraft:gui/sprites/hud/hotbar", "minecraft:textures/gui/widgets.png"}) {
            assertEquals(0, leastAlphas(location, TextureFixtures.filled(16, 16, RED))[0], location);
        }
        PixelBuffer.Heap bit = TextureFixtures.filled(16, 16, RED);
        Layout.of("minecraft:block/stone").asParticle().paint(Collections.singletonList(Appearance.of(Appearance.Mode.HIDDEN)), bit, false);
        assertEquals(0, bit.getArgb(0, 0), "the bits of a block are particles");
    }

    @Test
    void paintingTilesHaveTheNamesOfLaterVersions() {
        Layout layout = sheet(PAINTINGS);
        assertEquals(Category.DECORATIONS, layout.key().category());
        // The file names in textures/painting/ of 1.21.1 that 1.8.9 has.
        List<String> later = Arrays.asList("alban", "aztec", "aztec2", "back", "bomb", "burning_skull", "bust", "courbet", "creebet",
                "donkey_kong", "fighters", "graham", "kebab", "match", "pigscene", "plant", "pointer", "pool", "sea", "skeleton",
                "skull_and_roses", "stage", "sunset", "void", "wanderer", "wasteland", "wither");
        Set<String> ids = new HashSet<String>();
        for (Layout.Tile t : layout.tiles()) {
            assertEquals(Category.DECORATIONS, t.key().category());
            ids.add(t.key().id().substring("minecraft:".length()));
        }
        assertEquals(new HashSet<String>(later), ids);
        assertArrayEquals(new int[]{12, 4, 16, 7}, layout.bounds(tile(layout, "skeleton"), 16, 16));
        assertArrayEquals(new int[]{12, 0, 13, 1}, layout.bounds(tile(layout, "back"), 16, 16));
    }

    @Test
    void explosionFramesAreParticles() {
        Layout layout = sheet(EXPLOSION);
        assertEquals(Category.ENTITIES, layout.key().category());
        assertEquals(16, layout.tiles().size());
        Layout.Tile frame = tile(layout, "explosion_5");
        assertEquals(Category.PARTICLES, frame.key().category(), "later versions have the explosion in the particle atlas");
        assertArrayEquals(new int[]{32, 32, 64, 64}, layout.bounds(frame, 128, 128));
    }

    @Test
    void particleTilesHaveTheCellsOfThe189Classes() {
        Layout layout = sheet(PARTICLES);
        assertEquals(Category.PARTICLES, layout.key().category());
        assertArrayEquals(new int[]{0, 0, 1, 1}, layout.bounds(tile(layout, "generic_0"), 16, 16));
        assertArrayEquals(new int[]{3, 1, 4, 2}, layout.bounds(tile(layout, "splash_0"), 16, 16));
        assertArrayEquals(new int[]{0, 3, 1, 4}, layout.bounds(tile(layout, "flame"), 16, 16));
        assertArrayEquals(new int[]{4, 2, 8, 6}, layout.bounds(tile(layout, "flash"), 16, 16));
        assertArrayEquals(new int[]{1, 7, 2, 8}, layout.bounds(tile(layout, "drip_hang"), 16, 16), "the hanging drop draws cell 113");
        assertArrayEquals(new int[]{0, 7, 1, 8}, layout.bounds(tile(layout, "drip_fall"), 16, 16));
        assertArrayEquals(new int[]{0, 8, 1, 9}, layout.bounds(tile(layout, "effect_0"), 16, 16));
        assertArrayEquals(new int[]{0, 9, 1, 10}, layout.bounds(tile(layout, "spell_0"), 16, 16));
        assertArrayEquals(new int[]{7, 10, 8, 11}, layout.bounds(tile(layout, "spark_7"), 16, 16));
        assertArrayEquals(new int[]{1, 14, 2, 15}, layout.bounds(tile(layout, "sga_a"), 16, 16));
        assertArrayEquals(new int[]{10, 15, 11, 16}, layout.bounds(tile(layout, "sga_z"), 16, 16));
        Layout.Tile hook = tile(layout, "fishing_hook");
        assertEquals(Category.ENTITIES, hook.key().category(), "the fishing hook is an entity texture on later versions");
        assertArrayEquals(new int[]{1, 2, 2, 3}, layout.bounds(hook, 16, 16));
    }

    @Test
    void aGroupChangesOnlyItsTileAtAnyResolution() {
        for (int size : new int[]{128, 256}) {
            Layout layout = sheet(PARTICLES);
            PixelBuffer.Heap img = cells(size, size);
            Policy policy = particles(Appearance.solid(WHITE), group("flame", Appearance.solid(RED)));
            assertTrue(paint(layout, layout.looks(policy), img));
            assertEquals(RED, at(img, 0, 3), "flame");
            assertEquals(WHITE, at(img, 1, 3), "lava takes the category look");
            assertEquals(WHITE, at(img, 0, 1), "a cell outside the tiles takes the look of the sheet");
        }
    }

    @Test
    void aTileWithTheOriginalLookKeepsItsPixels() {
        Layout layout = sheet(PARTICLES);
        PixelBuffer.Heap img = cells(128, 128);
        Policy policy = particles(Appearance.of(Appearance.Mode.HIDDEN), group("heart", Appearance.ORIGINAL));
        paint(layout, layout.looks(policy), img);
        assertEquals(cellColor(0, 5), at(img, 0, 5));
        assertEquals(0, at(img, 1, 5) >>> 24, "the angry villager is hidden");
    }

    @Test
    void eachTileGetsItsOwnAverage() {
        Layout layout = sheet(PARTICLES);
        PixelBuffer.Heap img = cells(128, 128);
        Policy policy = particles(Appearance.of(Appearance.Mode.AVERAGE), group("note", Appearance.solid(0xFF0000FF)));
        paint(layout, layout.looks(policy), img);
        assertEquals(cellColor(0, 3), at(img, 0, 3), "the average of one uniform cell is its color");
        assertEquals(0xFF0000FF, at(img, 0, 4), "the group of the note tile gives its own look");
        Map<TextureKey, Integer> averages = layout.averages(cells(128, 128));
        assertEquals(layout.tiles().size(), averages.size());
        assertEquals(Integer.valueOf(cellColor(0, 3)), averages.get(tile(layout, "flame").key()));
    }

    @Test
    void anyImageSizeWorks() {
        Layout layout = sheet(PARTICLES);
        Policy policy = particles(Appearance.solid(WHITE), group("flame", Appearance.solid(RED)));
        for (int[] size : new int[][]{{1, 1}, {8, 8}, {100, 60}, {128, 256}}) {
            PixelBuffer.Heap img = cells(size[0], size[1]);
            paint(layout, layout.looks(policy), img);
            assertNotNull(layout.averages(img));
        }
        PixelBuffer.Heap tall = cells(128, 256);
        paint(layout, layout.looks(policy), tall);
        assertEquals(RED, at(tall, 0, 3), "a sheet that is not square keeps the same grid");
    }

    @Test
    void aGroupForTheWholeSheetCoversTheTilesThatNoGroupNames() {
        Layout layout = sheet(PARTICLES);
        PixelBuffer.Heap img = cells(128, 128);
        Policy policy = particles(Appearance.solid(WHITE), group("flame", Appearance.solid(0xFF00FF00)), group("particles", Appearance.solid(RED)));
        paint(layout, layout.looks(policy), img);
        assertEquals(0xFF00FF00, at(img, 0, 3), "the group of the tile wins");
        assertEquals(RED, at(img, 1, 3), "lava takes the group of the sheet");
        assertEquals(RED, at(img, 0, 1), "so do the cells outside the tiles");
        assertEquals(cellColor(1, 2), at(img, 1, 2), "the fishing hook is in another category");
        assertEquals(Appearance.solid(RED), policy.appearanceFor(tile(layout, "lava").key()), "the settings screen sees the same look");
    }

    @Test
    void aSheetThatItsTilesCoverHasNoLookOfItsOwn() {
        Layout layout = sheet(EXPLOSION);
        Policy mobs = TextureFixtures.policy(Category.ENTITIES, Appearance.solid(RED));
        assertEquals(Appearance.ORIGINAL, layout.looks(mobs).get(0));
        assertFalse(paint(layout, layout.looks(mobs), cells(128, 128)), "the Entities look does not reach the explosion");
    }

    @Test
    void withTheModOffNothingChanges() {
        Layout layout = sheet(PARTICLES);
        PixelBuffer.Heap img = cells(128, 128);
        assertFalse(paint(layout, layout.looks(Policy.DISABLED), img));
        assertArrayEquals(cells(128, 128).argb(), img.argb());
    }

    @Test
    void aPlainTexturePaintsAsOneImage() {
        Layout layout = Layout.of("minecraft:block/stone");
        assertTrue(layout.tiles().isEmpty());
        PixelBuffer.Heap img = cells(16, 16), expected = cells(16, 16);
        assertEquals(Collections.singleton(layout.key()), layout.averages(img).keySet());
        Appearance white = Appearance.solid(WHITE);
        List<Appearance> looks = Collections.singletonList(white);
        paint(layout, looks, img);
        PixelTransformer.apply(white, expected);
        assertArrayEquals(expected.argb(), img.argb());
    }
}
