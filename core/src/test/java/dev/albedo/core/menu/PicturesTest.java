package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.core.texture.Layout;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.core.texture.Thumbnails;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PicturesTest {
    private static final Profile VANILLA = new Profile("x", new EnumMap<>(Category.class), Profile.defaultToggles());
    private static final int RED = 0xFFCC2020, BROWN = 0xFF806040, GRAY = 0xFF808080;

    private final TextureStore store = new TextureStore();
    private final Deque<Runnable> work = new ArrayDeque<Runnable>();
    /** The textures of the resource packs that the game did not load. */
    private final Map<String, PixelBuffer.Heap> files = new HashMap<String, PixelBuffer.Heap>();
    private final List<String> reads = new ArrayList<String>();
    private final Thumbnails textures = new Thumbnails(store, location -> {
        reads.add(location);
        return files.get(location);
    }, e -> {
        throw new AssertionError(e);
    });
    private final Pictures pictures = new Pictures(textures, in -> new PixelBuffer.Heap(in.read() == 0xFF ? 1 : 0, 1), work::add, e -> {
        throw new AssertionError(e);
    });

    /** Records a texture with stripes of the colors from the top. */
    private void texture(String name, int w, int h, int... colors) {
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        for (int i = 0; i < w * h; i++) img.setArgb(i % w, i / w, colors[i / w * colors.length / h]);
        String location = "minecraft:textures/" + name + ".png";
        store.record(location, Layout.of(location), img, TextureStore.RELOAD_ONLY, null);
    }

    private void finish() { while (!work.isEmpty()) work.remove().run(); }

    private static Profile with(Profile p, Category c, Appearance a) { return p.with(c, p.get(c).withAppearance(a)); }

    private PixelBuffer.Heap picture(Profile p, Category c, String id) { return textures.picture(Policy.of(p), c, "minecraft:" + id); }

    @Test
    void aPictureIsKeptUntilSomethingChanges() {
        texture("block/stone", 16, 16, GRAY);
        assertNull(pictures.blocks().of(VANILLA, 64, 64));
        finish();
        PixelBuffer.Heap first = pictures.blocks().of(VANILLA, 64, 64);
        assertNotNull(first);
        assertSame(first, pictures.blocks().of(VANILLA.renamed("x"), 64, 64));
        assertTrue(work.isEmpty());
        Profile flat = with(VANILLA, Category.BLOCKS, Appearance.solid(RED));
        assertSame(first, pictures.blocks().of(flat, 64, 64), "the one before shows until the next one is ready");
        finish();
        assertNotSame(first, pictures.blocks().of(flat, 64, 64));
        texture("block/dirt", 16, 16, BROWN);
        pictures.blocks().of(flat, 64, 64);
        assertEquals(1, work.size(), "a resource reload changes it too");
    }

    @Test
    void onlyTheNewestWishIsPainted() {
        texture("block/stone", 16, 16, GRAY);
        for (int w = 60; w < 70; w++) pictures.blocks().of(VANILLA, w, 64);
        assertEquals(1, work.size());
        finish();
        assertEquals(69, pictures.blocks().of(VANILLA, 69, 64).width());
    }

    private static PixelBuffer.Heap plain(int w, int h, int color) {
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        Arrays.fill(img.argb(), color);
        return img;
    }

    @Test
    void aPictureReadsWhatTheGameDidNotLoadOnce() {
        files.put("minecraft:textures/entity/player/wide/steve.png", plain(64, 64, BROWN));
        files.put("minecraft:textures/models/armor/iron_layer_1.png", plain(64, 32, GRAY));
        files.put("minecraft:textures/models/armor/iron_layer_2.png", plain(64, 32, GRAY));
        files.put("minecraft:textures/painting/paintings_kristoffer_zetterstrand.png", plain(256, 256, RED));
        Policy policy = Policy.of(with(VANILLA, Category.PLAYERS, Appearance.solid(RED)));
        assertEquals(RED, picture(with(VANILLA, Category.PLAYERS, Appearance.solid(RED)), Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
        assertEquals(BROWN, picture(VANILLA, Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
        assertNotNull(textures.armor(policy, "iron"));
        assertEquals(RED, picture(VANILLA, Category.DECORATIONS, "kebab").getArgb(8, 8));
        assertNull(picture(VANILLA, Category.ENTITIES, "creeper/creeper"));
        int read = reads.size();
        assertNull(picture(VANILLA, Category.ENTITIES, "creeper/creeper"));
        assertEquals(read, reads.size());
        assertNull(picture(VANILLA, Category.BLOCKS, "stone"), "the game loads all blocks at the start");
        assertEquals(read, reads.size());
        texture("entity/player/wide/steve", 64, 64, GRAY);
        assertEquals(GRAY, picture(VANILLA, Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
        picture(VANILLA, Category.ENTITIES, "creeper/creeper");
        assertTrue(reads.size() > read, "a resource reload can bring the file");
    }

    @Test
    void aTextureShowsItsLookAndItsFirstFrame() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/lava_still", 16, 64, RED, GRAY, GRAY, GRAY);
        assertEquals(GRAY, picture(VANILLA, Category.BLOCKS, "stone").getArgb(3, 3));
        assertEquals(RED, picture(with(VANILLA, Category.BLOCKS, Appearance.solid(RED)), Category.BLOCKS, "stone").getArgb(3, 3));
        assertEquals(RED, picture(VANILLA, Category.FLUIDS, "lava_still").getArgb(3, 15));
        assertNull(picture(VANILLA, Category.BLOCKS, "missing"));
        Profile hidden = with(VANILLA, Category.BLOCKS, Appearance.of(Appearance.Mode.HIDDEN));
        assertEquals(0xFF000000, picture(hidden, Category.BLOCKS, "stone").getArgb(3, 3), "an opaque block is never a hole");
    }

    @Test
    void grayPlantsHaveTheColorOfTheBiomeUnlessThatIsOff() {
        texture("block/oak_leaves", 16, 16, GRAY);
        assertNotEquals(GRAY, picture(VANILLA, Category.BLOCKS, "oak_leaves").getArgb(3, 3));
        Profile off = VANILLA.with(Category.BLOCKS, VANILLA.get(Category.BLOCKS).withRemoveTint(true));
        assertEquals(GRAY, picture(off, Category.BLOCKS, "oak_leaves").getArgb(3, 3));
    }

    @Test
    void theSheetsOfOldVersionsHaveTheSamePictures() {
        texture("particle/particles", 128, 128, GRAY);
        assertEquals(GRAY, picture(VANILLA, Category.PARTICLES, "flame").getArgb(8, 8));
        Profile red = with(VANILLA, Category.PARTICLES, Appearance.solid(RED));
        assertEquals(RED, picture(red, Category.PARTICLES, "flame").getArgb(8, 8));
    }

    @Test
    void seeThroughMattersOnlyWhereItCanChangeSomething() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/glass", 16, 16, 0x40FFFFFF, GRAY);
        texture("entity/creeper/creeper", 64, 32, GRAY);
        assertFalse(textures.seeThrough(Category.BLOCKS, Arrays.asList("minecraft:stone", "minecraft:missing")));
        assertTrue(textures.seeThrough(Category.BLOCKS, Arrays.asList("minecraft:stone", "minecraft:glass")));
        assertFalse(textures.seeThrough(Category.ENTITIES, Collections.singleton("minecraft:creeper/creeper")));
    }

    @Test
    void theTeamsHaveTheirColors() {
        texture("entity/steve", 64, 32, GRAY);
        Teams teams = Teams.OFF.withOn(true).withLook(Appearance.solid(0xFFFFFFFF));
        Profile p = VANILLA.with(Category.PLAYERS, VANILLA.get(Category.PLAYERS).withTeams(teams));
        pictures.teams().of(p, 64, 32);
        finish();
        PixelBuffer.Heap wall = pictures.teams().of(p, 64, 32);
        assertEquals(teams.color(TeamColor.values()[0]), wall.getArgb(8, 4));
        assertEquals(teams.color(TeamColor.values()[1]), wall.getArgb(24, 4));
    }

    @Test
    void aWallLeavesOutTheTexturesWithALookOfTheirOwn() {
        texture("item/bow", 16, 16, GRAY);
        texture("item/stick", 16, 16, BROWN);
        CategorySettings items = VANILLA.get(Category.ITEMS).withRuleAt(0, ExceptionsTest.rule("Bow", "bow"));
        Profile p = VANILLA.with(Category.ITEMS, items);
        pictures.wall(Category.ITEMS).of(p, 32, 16);
        finish();
        assertEquals(BROWN, pictures.wall(Category.ITEMS).of(p, 32, 16).getArgb(8, 8));
    }

    @Test
    void theSkyBehindAWorldIsTheOneOfTheProfile() {
        Profile flat = with(VANILLA, Category.SKY, Appearance.solid(RED));
        pictures.world().of(flat, 320, 64, 2);
        finish();
        assertEquals(RED, pictures.world().of(flat, 320, 64, 2).getArgb(319, 0));
    }

    @Test
    void aStillSkyAndACardAreMadeOnce() {
        CategorySettings dusk = VANILLA.get(Category.SKY).withStyle(Appearance.Mode.LAYERS).withSky(SkyPresets.DUSK);
        Profile p = VANILLA.with(Category.SKY, dusk);
        pictures.sky(p, 64, 32);
        finish();
        assertNotNull(pictures.sky(p, 64, 32));
        assertTrue(work.isEmpty());
        assertNull(pictures.card(SkyPresets.DUSK));
        assertNull(pictures.card(SkyPresets.DUSK));
        assertEquals(1, work.size());
        finish();
        assertNotNull(pictures.card(SkyPresets.DUSK));
        assertSame(pictures.card(SkyPresets.DUSK), pictures.card(SkyPresets.DUSK));
    }

    @Test
    void onlyAProfileAsItCameHasAPhoto() {
        for (String name : new String[]{"blue-hour", "bedwars", "october", "woodblock", "quake-white"}) {
            Profile p = Presets.all().get(name), copy = p.renamed(name + "-custom");
            assertTrue(pictures.photos().has(p), name);
            assertTrue(pictures.photos().has(copy));
            assertNull(pictures.photos().of(p));
            finish();
            assertEquals(1, pictures.photos().of(p).width());
            assertSame(pictures.photos().of(p), pictures.photos().of(copy));
            assertFalse(pictures.photos().has(copy.with(Toggle.TITLES, false)));
        }
        assertFalse(pictures.photos().has(Presets.all().get("prismatic")));
        assertNull(pictures.photos().of(VANILLA));
    }

    @Test
    void aPictureHasWholePixelsAtEachScale() {
        int[] fine = {1, 2, 3, 2, 5, 2};
        for (int scale = 1; scale <= fine.length; scale++) assertEquals(fine[scale - 1], Drawings.fine(scale));
        pictures.blocks().of(VANILLA, 96, 96, 2);
        finish();
        PixelBuffer.Heap before = pictures.blocks().of(VANILLA, 96, 96, 3);
        finish();
        assertNotSame(before, pictures.blocks().of(VANILLA, 96, 96, 3), "another scale with as many pixels");
    }
}
