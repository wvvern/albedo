package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.core.texture.Layout;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.page.BlockData;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewsTest {
    private static final Profile VANILLA = new Profile("x", new EnumMap<>(Category.class), Profile.defaultToggles());
    private static final int RED = 0xFFCC2020, BROWN = 0xFF806040, GRAY = 0xFF808080;

    /** Keeps the images that are drawn. */
    private static final class Paper implements Canvas {
        final List<Image> images = new ArrayList<Image>();
        int fills;

        @Override public float scale() { return 1; }

        @Override public int pixel() { return 2; }

        @Override public void fill(int x, int y, int w, int h, int argb) { fills++; }

        @Override public void image(Image image, int x, int y, int w, int h, int argb) { images.add(image); }

        @Override public void gameText(String text, int x, int y, int size, int argb, boolean shadow) {}

        @Override public int gameTextWidth(String text) { return 0; }
    }

    private final TextureStore store = new TextureStore();
    private final Deque<Runnable> work = new ArrayDeque<Runnable>();
    private final Deque<Runnable> ahead = new ArrayDeque<Runnable>();
    private final Deque<Runnable> later = new ArrayDeque<Runnable>();
    private Profile now = VANILLA;
    private final Previews previews = new Previews(new Thumbnails(store, location -> null, PreviewsTest::fail), this::now, work::add, work::add,
            ahead::add, later::add, PreviewsTest::fail);

    private final Set<Thread> askers = ConcurrentHashMap.newKeySet();

    private Profile now() {
        askers.add(Thread.currentThread());
        return now;
    }

    private static void fail(Throwable e) { throw new AssertionError(e); }

    private void texture(String name, int w, int h, int color) {
        PixelBuffer.Heap img = new PixelBuffer.Heap(w, h);
        Arrays.fill(img.argb(), color);
        String location = "minecraft:textures/" + name + ".png";
        store.record(location, Layout.of(location), img, new TextureStore.Upload() {
            @Override public boolean upload(PixelBuffer pixels) { return true; }

            @Override public boolean gpuHue() { return true; }
        }, null);
    }

    private void finish() { while (!work.isEmpty()) work.remove().run(); }

    private void prepare() { while (!ahead.isEmpty()) ahead.remove().run(); }

    private static Paper draw(Block block, int w, int h) {
        Paper paper = new Paper();
        ((BlockData) block).drawing.draw(paper, w, h);
        return paper;
    }

    /** What the block shows when all pictures are ready. */
    private Paper drawn(Block block, int w, int h) {
        draw(block, w, h);
        finish();
        return draw(block, w, h);
    }

    private static boolean moves(Block block) { return ((BlockData) block).moves; }

    /** The colors in the middle of the textures of a preview that has one row of them. */
    private static List<Integer> textures(Paper paper) {
        List<Integer> out = new ArrayList<Integer>();
        if (paper.images.isEmpty()) return out;
        Image image = paper.images.get(0);
        int row = image.height / 2 * image.width, start = -1;
        for (int x = 0; x < image.width; x++) {
            if (image.argb()[row + x] == 0) start = -1;
            else if (start < 0) start = x;
            if (start >= 0 && image.argb()[row + x + 1] == 0) out.add(image.argb()[row + (start + x) / 2]);
        }
        return out;
    }

    private static int color(Image image) { return image.argb()[image.width * 8 + 8]; }

    private void look(Category c, Appearance a) { now = now.with(c, now.get(c).withAppearance(a)); }

    @Test
    void aPreviewIsOnePictureThatIsNewOnlyForAnotherLookOrSize() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/dirt", 16, 16, BROWN);
        assertTrue(moves(previews.place(Category.BLOCKS)), "it looks for the first picture in each frame");
        Paper before = drawn(previews.place(Category.BLOCKS), 640, 150);
        assertEquals(1, before.images.size());
        assertEquals(Arrays.asList(GRAY, BROWN), textures(before));
        assertFalse(moves(previews.place(Category.BLOCKS)));
        assertSame(before.images.get(0), draw(previews.place(Category.BLOCKS), 640, 150).images.get(0));
        now = now.with(Category.BLOCKS, now.get(Category.BLOCKS).withRuleAt(0, ExceptionsTest.rule("Dirt", "dirt")));
        Paper after = drawn(previews.place(Category.BLOCKS), 640, 150);
        assertEquals(Arrays.asList(GRAY, 0xFFA12722), textures(after), "a texture with a look of its own has it here too");
        assertNotSame(after.images.get(0), draw(previews.place(Category.BLOCKS), 800, 300).images.get(0));
        assertTrue(work.isEmpty(), "another size needs no new paint");
    }

    @Test
    void aHiddenTextureLeavesNoHole() {
        texture("item/stick", 16, 16, BROWN);
        look(Category.ITEMS, Appearance.of(Appearance.Mode.HIDDEN));
        assertEquals(0, drawn(previews.place(Category.ITEMS), 640, 150).images.size());
    }

    @Test
    void aRainbowKeepsThePreviewMoving() {
        texture("block/stone", 16, 16, GRAY);
        look(Category.BLOCKS, Appearance.solid(RED).withEffects(0, 0, Chroma.of(100)));
        drawn(previews.place(Category.BLOCKS), 640, 150);
        assertTrue(moves(previews.place(Category.BLOCKS)));
        look(Category.BLOCKS, Appearance.solid(RED));
        drawn(previews.place(Category.BLOCKS), 640, 150);
        assertFalse(moves(previews.place(Category.BLOCKS)));
    }

    @Test
    void whatHasNoRoomIsPaintedWhenItGetsSome() {
        for (String name : new String[]{"stone", "dirt", "sand", "bricks", "glass", "obsidian"}) texture("block/" + name, 16, 16, GRAY);
        int few = textures(drawn(previews.place(Category.BLOCKS), 120, 126)).size();
        assertEquals(6, textures(drawn(previews.place(Category.BLOCKS), 900, 126)).size());
        assertTrue(few < 6);
    }

    @Test
    void anExceptionShowsItsTextures() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/dirt", 16, 16, BROWN);
        assertEquals(Arrays.asList(BROWN), textures(drawn(previews.exception(Category.BLOCKS, Arrays.asList("minecraft:dirt")), 640, 150)));
        assertEquals(0, drawn(previews.exception(Category.BLOCKS, new ArrayList<String>()), 640, 150).images.size());
    }

    @Test
    void eachTeamWithAColorHasAPlayer() {
        texture("entity/steve", 64, 32, GRAY);
        Teams teams = Teams.OFF.withOn(true).withLook(Appearance.solid(0xFFFFFFFF)).with(TeamColor.values()[1], false);
        now = now.with(Category.PLAYERS, now.get(Category.PLAYERS).withTeams(teams));
        List<Integer> players = textures(drawn(previews.teams(), 1200, 100));
        assertEquals(TeamColor.values().length - 1, players.size());
        assertEquals(teams.color(TeamColor.values()[0]), players.get(0).intValue());
        assertEquals(teams.color(TeamColor.values()[2]), players.get(1).intValue());
    }

    @Test
    void aSkyIsBakedOnceForItsSize() {
        now = now.with(Category.SKY, now.get(Category.SKY).withStyle(Appearance.Mode.LAYERS).withSky(SkyPresets.DUSK));
        Paper paper = drawn(previews.sky(), 64, 32);
        assertEquals(64, paper.images.get(0).width);
        assertTrue(paper.fills > 0, "the clouds");
        assertFalse(moves(previews.sky()));
        look(Category.BLOCKS, Appearance.solid(RED));
        assertSame(paper.images.get(0), draw(previews.sky(), 64, 32).images.get(0));
        assertTrue(work.isEmpty(), "only another sky needs a bake");
        look(Category.CLOUDS, Appearance.of(Appearance.Mode.HIDDEN));
        assertEquals(0, draw(previews.sky(), 64, 32).fills);
        SkyDesign turning = SkyPresets.DUSK.withTurning(SkyTurning.DEFAULT);
        now = now.with(Category.SKY, now.get(Category.SKY).withSky(turning));
        assertTrue(moves(previews.sky()));
    }

    @Test
    void thePreparedSkiesAreFreedAfterThePageCloses() {
        int before = SkyView.unseenMs;
        try {
            SkyView.unseenMs = Integer.MAX_VALUE;
            drawn(previews.sky(), 64, 32);
            prepare();
            later.remove().run();
            assertEquals(1, later.size(), "the page is still open");
            draw(previews.sky(), 64, 32);
            assertTrue(ahead.isEmpty());
            SkyView.unseenMs = 0;
            later.remove().run();
            assertTrue(later.isEmpty());
            draw(previews.sky(), 64, 32);
            assertEquals(1, ahead.size(), "they are prepared again for the next visit");
            prepare(); // the page closes before the end
            draw(previews.sky(), 64, 32);
            assertEquals(1, ahead.size());
        } finally {
            SkyView.unseenMs = before;
        }
    }

    @Test
    void onlyTheClientThreadAsksForTheSettings() throws InterruptedException {
        texture("block/stone", 16, 16, GRAY);
        for (Block block : new Block[]{previews.sky(), previews.place(Category.BLOCKS), previews.teams()}) draw(block, 1000, 100);
        for (int round = 0; round < 3; round++) {
            Thread other = new Thread(() -> {
                finish();
                prepare();
            });
            other.start();
            other.join();
            draw(previews.sky(), 1000, 100);
        }
        assertEquals(Collections.singleton(Thread.currentThread()), askers);
    }

    @Test
    void anotherSizeStopsThePreparationOfTheOneBefore() {
        drawn(previews.sky(), 64, 32);
        assertEquals(1, ahead.size());
        draw(previews.sky(), 128, 32);
        prepare();
        drawn(previews.sky(), 64, 32);
        assertEquals(1, ahead.size(), "the first preparation did not end");
    }

    @Test
    void aTurningSkyDoesNotWaitForTheSkiesThatArePrepared() throws InterruptedException {
        SkyDesign turning = SkyPresets.DUSK.withTurning(SkyTurning.DEFAULT.withTurnsPerDay(2));
        now = now.with(Category.SKY, now.get(Category.SKY).withStyle(Appearance.Mode.LAYERS).withSky(turning));
        Image first = drawn(previews.sky(), 1400, 100).images.get(0);
        assertEquals(1400, first.width);
        assertEquals(1, ahead.size(), "the other skies are not ready yet");
        Thread.sleep(600);
        Image next = drawn(previews.sky(), 1400, 100).images.get(0);
        assertEquals(1400, next.width);
        assertNotSame(first, next);
    }

    @Test
    void aWideSkyIsThereQuicklyAndThenSharp() {
        look(Category.SKY, Appearance.solid(RED));
        Block sky = previews.sky();
        draw(sky, 1000, 200);
        work.remove().run();
        assertEquals(500, draw(sky, 1000, 200).images.get(0).width);
        finish();
        Image sharp = draw(sky, 1000, 200).images.get(0);
        assertEquals(1000, sharp.width);
        assertEquals(RED, sharp.argb()[0]);
        assertTrue(work.isEmpty());
    }

    @Test
    void aSmallPictureIsPaintedAgainOnlyForAnotherLook() {
        texture("block/stone", 16, 16, GRAY);
        texture("entity/zombie/zombie", 64, 64, GRAY);
        Icons icons = previews.icons();
        assertNull(icons.of(Category.BLOCKS, "minecraft:stone"));
        finish();
        Image first = icons.of(Category.BLOCKS, "minecraft:stone");
        assertNotNull(first);
        look(Category.ITEMS, Appearance.solid(RED));
        assertSame(first, icons.of(Category.BLOCKS, "minecraft:stone"));
        assertTrue(work.isEmpty());
        look(Category.BLOCKS, Appearance.solid(RED));
        icons.of(Category.BLOCKS, "minecraft:stone");
        finish();
        assertEquals(RED, color(icons.of(Category.BLOCKS, "minecraft:stone")));
        icons.of(Category.ENTITIES, "minecraft:zombie/zombie");
        finish();
        Image zombie = icons.of(Category.ENTITIES, "minecraft:zombie/zombie");
        assertEquals(zombie.width, zombie.height);
    }

    @Test
    void theSmallPicturesAreThoseThatShowMostInTheirOrder() {
        texture("block/seed", 16, 16, 0);
        texture("block/stripe", 16, 2, RED);
        texture("block/stone", 16, 16, GRAY);
        texture("block/post", 16, 8, RED);
        texture("block/dirt", 16, 16, BROWN);
        List<String> ids = Arrays.asList("minecraft:seed", "minecraft:stripe", "minecraft:post", "minecraft:stone", "minecraft:gone",
                "minecraft:dirt");
        assertEquals(Collections.emptyList(), previews.icons().fullest(Category.BLOCKS, ids, 3), "not known yet");
        while (!work.isEmpty()) work.remove().run();
        assertEquals(Arrays.asList("minecraft:post", "minecraft:stone", "minecraft:dirt"), previews.icons().fullest(Category.BLOCKS, ids, 3));
        assertTrue(work.isEmpty(), "they are compared once");
    }
}
