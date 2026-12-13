package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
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
    void aSignThatIsABlockHasTheLookOfTheSigns() {
        texture("block/oak_sign", 32, 32, GRAY);
        texture("block/oak_planks", 16, 16, BROWN);
        Profile p = with(with(VANILLA, Category.BLOCKS, Appearance.solid(BROWN)), Category.DECORATIONS, Appearance.solid(RED));
        assertNull(picture(p, Category.BLOCKS, "oak_sign"));
        assertEquals(RED, picture(p, Category.DECORATIONS, "oak_sign").getArgb(3, 3));
        pictures.wall(Category.DECORATIONS).of(p, 32, 16);
        finish();
        assertEquals(RED, pictures.wall(Category.DECORATIONS).of(p, 32, 16).getArgb(8, 8));
        Profile hidden = with(VANILLA, Category.DECORATIONS, Appearance.of(Appearance.Mode.HIDDEN));
        assertEquals(0, picture(hidden, Category.DECORATIONS, "oak_sign").getArgb(3, 3), "no full block, so nothing is behind it");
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

    /** The sky of the player with another seed, as a slider makes it. */
    private static Profile sky(int seed) {
        SkyLayer galaxy = SkyLayer.of(1, SkyLayer.Kind.GALAXY).withParam(SkyLayer.Param.SEED, seed);
        return VANILLA.with(Category.SKY, VANILLA.get(Category.SKY).withStyle(Appearance.Mode.LAYERS).withSky(SkyDesign.NONE.withAdded(
                SkyLayer.Kind.GALAXY).withLayer(0, galaxy)));
    }

    @Test
    void aPictureThatBeganIsShownAlsoWhenASliderMovesOn() {
        List<Profile> painted = new ArrayList<Profile>();
        Picture[] self = new Picture[1];
        Profile first = VANILLA.renamed("1"), second = VANILLA.renamed("2");
        PixelBuffer.Heap one = plain(1, 1, RED), two = plain(1, 1, GRAY);
        self[0] = new Picture(pictures, work::add, (p, size, time) -> {
            painted.add(p);
            if (painted.size() == 1) assertNull(self[0].of(second, 1, 1));
            return p.equals(first) ? one : two;
        });
        self[0].of(first, 1, 1);
        work.remove().run();
        assertSame(one, self[0].of(second, 1, 1));
        finish();
        assertSame(two, self[0].of(second, 1, 1));
        assertEquals(Arrays.asList(first, second), painted);
    }

    @Test
    void theColorOfASkyMakesOneJobAtATime() {
        for (int i = 1; i <= 100; i++) pictures.skyColor(sky(i));
        assertEquals(1, work.size());
        finish();
        assertEquals(1, pictures.skyColor(sky(100)).width());
        assertEquals(255, pictures.skyColor(sky(100)).argb()[0] >>> 24);
        assertTrue(work.isEmpty());
        PixelBuffer.Heap before = pictures.skyColor(sky(100));
        Profile other = with(sky(100), Category.BLOCKS, Appearance.solid(RED));
        pictures.skyColor(other);
        finish();
        assertSame(before, pictures.skyColor(other), "only another sky needs a bake");
    }

    @Test
    void anErrorOfAPictureDoesNotStopTheNextOne() {
        List<Throwable> errors = new ArrayList<Throwable>();
        Pictures of = new Pictures(textures, in -> null, work::add, errors::add);
        Picture picture = new Picture(of, work::add, (p, size, time) -> {
            if (size.w == 1) throw new NoClassDefFoundError("x");
            return plain(size.w, size.h, RED);
        });
        picture.of(VANILLA, 1, 1);
        finish();
        assertEquals(1, errors.size());
        picture.of(VANILLA, 2, 2);
        finish();
        assertEquals(2, picture.of(VANILLA, 2, 2).width());
    }

    @Test
    void aPhotoThatCannotBeReadIsNone() {
        List<Throwable> errors = new ArrayList<Throwable>();
        Pictures of = new Pictures(textures, in -> {
            throw new NoClassDefFoundError("no reader");
        }, work::add, errors::add);
        Profile p = Presets.all().get("bedwars");
        assertTrue(of.photos().has(p));
        assertNull(of.photos().of(p));
        finish();
        assertFalse(of.photos().has(p));
        assertNull(of.photos().of(p));
        assertTrue(work.isEmpty());
        assertEquals(1, errors.size());
    }

    @Test
    void aSkinFromTheServerChangesNoPicture() {
        texture("block/stone", 16, 16, GRAY);
        int stamp = textures.stamp();
        String skin = "minecraft:skins/0123456789abcdef";
        store.record(skin, Layout.of(skin), plain(64, 64, RED), TextureStore.RELOAD_ONLY, null);
        assertTrue(store.downloadedBytes() > 0);
        assertEquals(stamp, textures.stamp());
        store.forget(skin);
        assertEquals(stamp, textures.stamp());
        texture("block/dirt", 16, 16, BROWN);
        assertNotEquals(stamp, textures.stamp());
        store.forget("minecraft:textures/block/dirt.png");
        assertEquals(stamp + 2, textures.stamp());
    }

    @Test
    void aFileOfALargePackIsKeptSmall() {
        PixelBuffer.Heap skin = plain(1024, 1024, BROWN);
        for (int y = 128; y < 256; y++) {
            for (int x = 128; x < 256; x++) skin.setArgb(x, y, RED);
            for (int x = 640; x < 768; x++) skin.setArgb(x, y, 0); // no hat
        }
        files.put("minecraft:textures/entity/player/wide/steve.png", skin);
        files.put("minecraft:textures/entity/creeper/creeper.png", plain(64, 32, GRAY));
        assertEquals(256, textures.texture(Policy.of(VANILLA), Category.PLAYERS, "minecraft:player/wide/steve").width());
        assertEquals(64, textures.texture(Policy.of(VANILLA), Category.ENTITIES, "minecraft:creeper/creeper").width());
        assertEquals(RED, picture(VANILLA, Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
        assertEquals(BROWN, picture(VANILLA, Category.PLAYERS, "player/wide/steve").getArgb(8, 12));
    }

    @Test
    void aSheetSmallerThanItsGridHasNoPictures() {
        int[][] sizes = {{1, 1}, {7, 13}, {3, 2}, {2, 2048}};
        for (int[] size : sizes) {
            texture("painting/paintings_kristoffer_zetterstrand", size[0], size[1], RED);
            assertNull(picture(VANILLA, Category.DECORATIONS, "kebab"));
            pictures.wall(Category.DECORATIONS).of(VANILLA, 32, 16);
            finish();
        }
    }
}
