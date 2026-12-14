package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Profile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThumbnailsTest {
    private static final Profile VANILLA = new Profile("x", new EnumMap<>(Category.class), Profile.defaultToggles());
    private static final int RED = 0xFFCC2020, BROWN = 0xFF806040, GRAY = 0xFF808080;
    private static final float[] START = new float[Chroma.MAX_SPEED + 1];

    private final TextureStore store = new TextureStore();
    /** The textures of the resource packs that the game did not load. */
    private final Map<String, PixelBuffer.Heap> files = new HashMap<String, PixelBuffer.Heap>();
    private final List<String> reads = new ArrayList<String>();
    private final Thumbnails textures = new Thumbnails(store, location -> {
        reads.add(location);
        return files.get(location);
    }, e -> {
        throw new AssertionError(e);
    });

    private void texture(String name, int w, int h, int... colors) { texture(TextureStore.RELOAD_ONLY, name, w, h, colors); }

    /** Records a texture with stripes of the colors from the top. */
    private void texture(TextureStore.Upload upload, String name, int w, int h, int... colors) {
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        for (int i = 0; i < w * h; i++) img.setArgb(i % w, i / w, colors[i / w * colors.length / h]);
        String location = "minecraft:textures/" + name + ".png";
        store.record(location, Layout.of(location), img, upload, null);
    }

    private static Profile with(Profile p, Category c, Appearance a) { return p.with(c, p.get(c).withAppearance(a)); }

    private Thumbnail thumbnail(Profile p, Category c, String id) { return textures.picture(Policy.of(p), c, "minecraft:" + id); }

    private PixelBuffer.Heap picture(Profile p, Category c, String id) {
        Thumbnail t = thumbnail(p, c, id);
        return t == null ? null : t.at(START);
    }

    private static PixelBuffer.Heap plain(int w, int h, int color) {
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        Arrays.fill(img.argb(), color);
        return img;
    }

    @Test
    void aPictureReadsWhatTheGameDidNotLoadOnce() {
        files.put("minecraft:textures/entity/player/wide/steve.png", plain(64, 64, BROWN));
        files.put("minecraft:textures/painting/paintings_kristoffer_zetterstrand.png", plain(256, 256, RED));
        assertEquals(RED, picture(with(VANILLA, Category.PLAYERS, Appearance.solid(RED)), Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
        assertEquals(BROWN, picture(VANILLA, Category.PLAYERS, "player/wide/steve").getArgb(8, 4));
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
    void aSignThatIsABlockHasTheLookOfTheSigns() {
        texture("block/oak_sign", 32, 32, GRAY);
        texture("block/oak_planks", 16, 16, BROWN);
        Profile p = with(with(VANILLA, Category.BLOCKS, Appearance.solid(BROWN)), Category.DECORATIONS, Appearance.solid(RED));
        assertNull(picture(p, Category.BLOCKS, "oak_sign"));
        assertEquals(RED, picture(p, Category.DECORATIONS, "oak_sign").getArgb(3, 3));
        Profile hidden = with(VANILLA, Category.DECORATIONS, Appearance.of(Appearance.Mode.HIDDEN));
        assertEquals(0, picture(hidden, Category.DECORATIONS, "oak_sign").getArgb(3, 3), "no full block, so nothing is behind it");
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
        }
    }

    @Test
    void cracksAreOnStone() {
        texture("block/destroy_stage_5", 16, 16, 0xFF404040, 0x01FFFFFF);
        assertEquals(0xFF404040, textures.cracked(Policy.of(VANILLA), "minecraft:destroy_stage_5").at(START).getArgb(3, 3));
        texture("block/stone", 16, 16, GRAY);
        PixelBuffer.Heap img = textures.cracked(Policy.of(VANILLA), "minecraft:destroy_stage_5").at(START);
        assertEquals(0xFF404040, img.getArgb(3, 3));
        assertEquals(GRAY, img.getArgb(3, 12));
    }

    @Test
    void theRainbowOfCracksMovesOnStone() {
        TextureStore.Upload moving = new TextureFixtures.GpuUpload();
        texture(moving, "block/destroy_stage_5", 16, 16, 0xFF404040, 0x01FFFFFF);
        texture("block/stone", 16, 16, GRAY);
        Appearance rainbow = Appearance.solid(GRAY).withEffects(0, 0, Chroma.of(100));
        Thumbnail cracks = textures.cracked(Policy.of(with(VANILLA, Category.BLOCK_BREAKING, rainbow)), "minecraft:destroy_stage_5");
        assertEquals(rainbow.chroma().speed(), cracks.speed());
        float[] later = new float[Chroma.MAX_SPEED + 1];
        Arrays.fill(later, 0.5f);
        assertNotEquals(cracks.at(START).getArgb(3, 3), cracks.at(later).getArgb(3, 3));
        assertEquals(GRAY, cracks.at(later).getArgb(3, 12));
    }

    @Test
    void aMobThatStandsLikeAPlayerIsThereAsAWhole() {
        texture("entity/zombie/zombie", 64, 64, GRAY);
        texture("entity/skeleton/skeleton", 64, 32, GRAY);
        texture("entity/creeper/creeper", 64, 32, GRAY);
        texture("entity/blaze", 64, 32, GRAY);
        assertEquals(GRAY, picture(VANILLA, Category.ENTITIES, "zombie/zombie").getArgb(1, 10));
        assertEquals(0, picture(VANILLA, Category.ENTITIES, "skeleton/skeleton").getArgb(1, 10), "its arms are thin");
        assertEquals(GRAY, picture(VANILLA, Category.ENTITIES, "creeper/creeper").getArgb(8, 31));
        assertEquals(32, thumbnail(VANILLA, Category.ENTITIES, "zombie/zombie").height());
        assertEquals(16, thumbnail(VANILLA, Category.ENTITIES, "blaze").height());
    }

    @Test
    void aRainbowMovesOnlyWhereTheGameCanMoveIt() {
        TextureStore.Upload atlas = new TextureStore.Upload() {
            @Override public boolean upload(PixelBuffer pixels) { return true; }

            @Override public boolean gpuHue() { return true; }
        };
        texture(atlas, "block/stone", 16, 16, GRAY);
        texture(atlas, "block/oak_leaves", 16, 16, GRAY);
        texture("entity/zombie/zombie", 64, 64, GRAY);
        Appearance rainbow = Appearance.solid(RED).withEffects(0, 0, Chroma.of(100));
        Thumbnail stone = thumbnail(with(VANILLA, Category.BLOCKS, rainbow), Category.BLOCKS, "stone");
        assertEquals(rainbow.chroma().speed(), stone.speed());
        float[] later = new float[Chroma.MAX_SPEED + 1];
        Arrays.fill(later, 0.5f);
        assertNotEquals(stone.at(START).getArgb(3, 3), stone.at(later).getArgb(3, 3));
        Thumbnail leaves = thumbnail(with(VANILLA, Category.BLOCKS, rainbow), Category.BLOCKS, "oak_leaves");
        assertNotEquals(stone.at(START).getArgb(3, 3), leaves.at(START).getArgb(3, 3), "the color of the biome is over the rainbow");
        Thumbnail zombie = thumbnail(with(VANILLA, Category.ENTITIES, rainbow), Category.ENTITIES, "zombie/zombie");
        assertEquals(0, zombie.speed());
        assertSame(zombie.at(START), zombie.at(later));
    }
}
