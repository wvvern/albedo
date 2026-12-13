package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The pictures of {@link Pictures} on the pages, with what the menu itself draws over them. */
final class Drawings {
    /** A place on a picture of the sky, in degrees. */
    static final class Mark {
        final double yaw, pitch;

        Mark(double yaw, double pitch) {
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private static final int TINY_WIDTH = 230, LOW = 240, SMALL = 300, HIGH = 400;
    private static final int SHADE = 0x70000000, BAR_DARK = 0xFF4A1F52, BAR = 0xFFD15BE0, GOLD = 0xFFFFD94A, WHITE = 0xFFFFFFFF;
    private static final int BOARD = 0x80000000, SLOT = 0x90000000, SLOT_EDGE = 0xFF8A8A8A, SCORE = 0xFFE8E8E8, HORIZON = 0x30FFFFFF;
    private static final int[] BOARD_TEAMS = {0xFFFF5555, 0xFF5555FF, 0xFF55FF55};
    private static final String[] PLAYERS = {"Alba", "Nox"};
    private static final int SLOTS = 9;

    private static final class Shown {
        PixelBuffer.Heap pixels;
        Image image;
    }

    private final Session session;
    private final Map<String, Shown> images = new HashMap<String, Shown>();
    private List<String> wallOf;
    private Picture wall;
    private Category wallPlace;
    private float teamsWidth;

    Drawings(Session session) {
        this.session = session;
    }

    private interface Painter {
        void draw(Canvas canvas, float w, float h);
    }

    private interface Height {
        float of(float width, float menuHeight);
    }

    private static Drawing drawing(Height height, Painter painter) {
        return new Drawing() {
            @Override public float height(float width, float menuHeight) { return height.of(width, menuHeight); }

            @Override public void draw(Canvas canvas, float width, float height) { painter.draw(canvas, width, height); }
        };
    }

    private static float height(float menuHeight, float low, float small, float middle, float high) {
        return menuHeight < LOW ? low : menuHeight < SMALL ? small : menuHeight < HIGH ? middle : high;
    }

    /** The same image as long as the pixels are the same, so that the game sends them to the GPU once. */
    private void image(Canvas canvas, String id, PixelBuffer.Heap pixels, float x, float y, float w, float h) {
        if (pixels == null || pixels.width() == 0) return;
        Shown shown = images.computeIfAbsent(id, k -> new Shown());
        if (shown.pixels != pixels) {
            shown.pixels = pixels;
            shown.image = new Image(pixels.width(), pixels.height(), pixels.argb());
        }
        canvas.image(id, shown.image, x, y, w, h);
    }

    /**
     * The pixels of a picture for a unit of the menu: each of them is a whole number of real ones, else some would be wider than
     * others, and no more than needed. The pictures of textures have one for two units.
     */
    static int fine(int scale) { return scale > 2 && scale % 2 == 0 ? 2 : scale; }

    Drawing scene() {
        return drawing((w, menu) -> w < TINY_WIDTH ? 48 : height(menu, 64, 88, 112, 144), this::scene);
    }

    private void scene(Canvas c, float w, float h) {
        int fine = fine(c.scale());
        image(c, "scene", session.pictures.blocks().of(session.now(), Math.round(w * fine), Math.round(h * fine), fine), 0, 0, w, h);
    }

    /** The photo of a built-in profile, else its world. */
    Drawing profile() {
        return drawing((w, menu) -> Math.min(Math.round(w * 9 / 16), w < TINY_WIDTH && menu < LOW ? 56 : 200), (c, w, h) -> {
            PixelBuffer.Heap photo = session.pictures.photos().of(session.now());
            if (!session.pictures.photos().has(session.now())) scene(c, w, h);
            if (photo == null) return;
            float whole = w * photo.height() / photo.width();
            image(c, "photo", photo, 0, (h - whole) / 2, w, whole);
        });
    }

    /** The textures of a place without an exception. */
    Drawing wall(Category place) {
        boolean small = place == Category.ITEMS || place == Category.PARTICLES || place == Category.ENTITIES, players = place == Category.PLAYERS;
        return drawing((w, menu) -> players ? 64 : !small || menu < LOW ? 32 : menu < HIGH ? 64 : 96,
                (c, w, h) -> tiles(c, session.pictures.wall(place), w, h));
    }

    /** The textures of an exception. */
    Drawing wall(Category place, List<String> ids) {
        if (wall == null || wallPlace != place || !ids.equals(wallOf)) {
            wall = session.pictures.wall(place, ids);
            wallOf = ids;
            wallPlace = place;
        }
        Picture picture = wall;
        return drawing((w, menu) -> place == Category.PLAYERS ? 64 : 32, (c, w, h) -> tiles(c, picture, w, h));
    }

    Drawing teams() {
        return drawing((w, menu) -> 64, (c, w, h) -> {
            teamsWidth = w;
            tiles(c, session.pictures.teams(), w, h);
        });
    }

    /** How wide the players stand side by side, where each has 32 units. */
    float teamsWidth() { return teamsWidth; }

    private void tiles(Canvas c, Picture picture, float w, float h) {
        c.fill(0, 0, w, h, c.color(Canvas.Role.RAISED));
        int wide = (int) Math.ceil(w / 2), high = Math.round(h / 2);
        PixelBuffer.Heap pixels = picture.of(session.now(), wide, high);
        if (pixels != null) image(c, "wall", pixels, 0, 0, pixels.width() * 2, pixels.height() * 2);
    }

    // ---- the sky

    /** @param shown the profile with the sky to show, such as one of its layers */
    Drawing sky(Supplier<Profile> shown, Mark mark) {
        return drawing((w, menu) -> w < TINY_WIDTH ? 48 : height(menu, 56, 72, 96, 128), (c, w, h) -> {
            CategorySettings sky = shown.get().get(Category.SKY);
            int fine = fine(c.scale());
            image(c, "sky", session.pictures.sky(shown.get(), Math.round(w * fine), Math.round(h * fine)), 0, 0, w, h);
            float bottom = Skyline.bottom(sky);
            if (sky.style() != Appearance.Mode.LAYERS) return;
            if (sky.sky().drawnExtent() == SkyDesign.Extent.SPHERE) c.fill(0, y(0, bottom, h), w, y(0, bottom, h) + c.thin(), HORIZON);
            if (mark == null) return;
            float x = within((float) (mark.yaw / 360 * w), w), y = within(y(mark.pitch, bottom, h), h);
            frame(c, x - 4, y - 4, 8, 1.5f, 0xFF000000);
            frame(c, x - 3.5f, y - 3.5f, 7, 0.5f, WHITE);
        });
    }

    private static float y(double pitch, float bottom, float h) { return (float) ((SkyImage.TOP - pitch) / (SkyImage.TOP - bottom) * h); }

    private static float within(float at, float size) { return Math.max(5, Math.min(size - 5, at)); }

    private static void frame(Canvas c, float x, float y, float size, float line, int argb) {
        c.fill(x, y, x + size, y + line, argb);
        c.fill(x, y + size - line, x + size, y + size, argb);
        c.fill(x, y + line, x + line, y + size - line, argb);
        c.fill(x + size - line, y + line, x + size, y + size - line, argb);
    }

    /** Which direction a point of a picture of the sky is, where y is the part from the top. */
    static double pitch(CategorySettings sky, float y) { return SkyImage.TOP - y * (SkyImage.TOP - Skyline.bottom(sky)); }

    // ---- the page World

    Drawing world() { return drawing((w, menu) -> height(menu, 64, 80, 112, 144), this::world); }

    private void world(Canvas c, float w, float h) {
        Profile p = session.now();
        int fine = fine(c.scale()), wide = Math.round(w * fine);
        image(c, "world", session.pictures.world().of(p, wide, Math.round(h * fine), fine), 0, 0, w, h);
        int z = Scenes.worldScale((int) h), block = 16 * z;
        float ground = h - block, middle = Math.round(w / 2);
        for (int i = 0; i < PLAYERS.length && p.is(Toggle.NAME_TAGS); i++) {
            float x = Scenes.playerX(wide, i) / (float) fine + 8 * z, half = c.gameTextWidth(PLAYERS[i]) / 2, top = ground - 32 * z - 12;
            c.fill(x - half - 2, top, x + half + 1, top + 10, SHADE);
            c.gameText(PLAYERS[i], x - half, top + 1, WHITE, false);
        }
        if (p.is(Toggle.BOSS_BARS)) {
            float half = w < 320 ? 30 : 46 * z;
            c.fill(middle - half, 4, middle + half, 4 + 4 * z, BAR_DARK);
            c.fill(middle - half, 4, middle + half * 0.3f, 4 + 4 * z, BAR);
        }
        if (p.is(Toggle.TITLES)) centered(c, word("world.sample_title").get(), middle, 16 * z, GOLD);
        if (p.is(Toggle.ACTION_BAR)) centered(c, word("world.sample_action").get(), middle, ground - 9, WHITE);
        for (int i = 0; i < SLOTS; i++) {
            float size = 12 * z, x = middle - SLOTS * size / 2 + i * size, y = h - size - 1;
            c.fill(x, y, x + size, y + size, SLOT);
            frame(c, x, y, size, 1, i == 0 ? WHITE : SLOT_EDGE);
        }
        if (p.is(Toggle.SCOREBOARD)) board(c, w - 55, 12 * z);
    }

    private static void centered(Canvas c, String text, float middle, float y, int argb) {
        c.gameText(text, middle - Math.round(c.gameTextWidth(text) / 2), y, argb, true);
    }

    private static void board(Canvas c, float x, float y) {
        c.fill(x, y, x + 52, y + 31, BOARD);
        c.gameText(word("world.sample_board").get(), x + 2, y + 2, GOLD, false);
        for (int i = 0; i < BOARD_TEAMS.length; i++) {
            float line = y + 13 + i * 6;
            c.fill(x + 3, line, x + 17, line + 3, BOARD_TEAMS[i]);
            c.fill(x + 21, line, x + 39 - i * 4, line + 3, SCORE);
        }
    }
}
