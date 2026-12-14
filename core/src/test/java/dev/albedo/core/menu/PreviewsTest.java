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

        @Override public void fill(int x, int y, int w, int h, int argb) { fills++; }

        @Override public void image(Image image, int x, int y, int w, int h, int argb) { images.add(image); }

        @Override public void gameText(String text, int x, int y, int size, int argb, boolean shadow) {}

        @Override public int gameTextWidth(String text) { return 0; }
    }

    private final TextureStore store = new TextureStore();
    private final Deque<Runnable> work = new ArrayDeque<Runnable>();
    private Profile now = VANILLA;
    private final Previews previews = new Previews(new Thumbnails(store, location -> null, PreviewsTest::fail), () -> now, work::add,
            PreviewsTest::fail);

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

    private static int color(Image image) { return image.argb()[image.width * 8 + 8]; }

    private void look(Category c, Appearance a) { now = now.with(c, now.get(c).withAppearance(a)); }

    @Test
    void onlyATextureWithOtherPixelsIsUploadedAgain() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/dirt", 16, 16, BROWN);
        assertTrue(moves(previews.place(Category.BLOCKS)), "it looks for the first picture in each frame");
        List<Image> before = drawn(previews.place(Category.BLOCKS), 640, 150).images;
        assertEquals(2, before.size());
        assertFalse(moves(previews.place(Category.BLOCKS)));
        now = now.with(Category.BLOCKS, now.get(Category.BLOCKS).withRuleAt(0, ExceptionsTest.rule("Dirt", "dirt")));
        List<Image> after = drawn(previews.place(Category.BLOCKS), 640, 150).images;
        assertSame(before.get(0), after.get(0));
        assertNotSame(before.get(1), after.get(1));
        assertEquals(0xFFA12722, color(after.get(1)), "a texture with a look of its own has it here too");
        draw(previews.place(Category.BLOCKS), 800, 300);
        assertTrue(work.isEmpty(), "another size needs no new pictures");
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
        int few = drawn(previews.place(Category.BLOCKS), 120, 126).images.size();
        assertEquals(6, drawn(previews.place(Category.BLOCKS), 900, 126).images.size());
        assertTrue(few < 6);
    }

    @Test
    void anExceptionShowsItsTextures() {
        texture("block/stone", 16, 16, GRAY);
        texture("block/dirt", 16, 16, BROWN);
        List<Image> images = drawn(previews.exception(Category.BLOCKS, Arrays.asList("minecraft:dirt")), 640, 150).images;
        assertEquals(1, images.size());
        assertEquals(BROWN, color(images.get(0)));
        assertEquals(0, drawn(previews.exception(Category.BLOCKS, new ArrayList<String>()), 640, 150).images.size());
    }

    @Test
    void eachTeamWithAColorHasAPlayer() {
        texture("entity/steve", 64, 32, GRAY);
        Teams teams = Teams.OFF.withOn(true).withLook(Appearance.solid(0xFFFFFFFF)).with(TeamColor.values()[1], false);
        now = now.with(Category.PLAYERS, now.get(Category.PLAYERS).withTeams(teams));
        List<Image> players = drawn(previews.teams(), 900, 400).images;
        assertEquals(TeamColor.values().length - 1, players.size());
        assertEquals(teams.color(TeamColor.values()[0]), color(players.get(0)));
        assertEquals(teams.color(TeamColor.values()[2]), color(players.get(1)));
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
