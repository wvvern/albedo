package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.CoreFixture;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.sky.SkyBaker;
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.testing.TestMenu;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rows and the preview of another style show in the same frame. */
class PreviewFramesTest {
    private static final int WIDTH = 900, HEIGHT = 700, PATIENCE = 10_000;

    @TempDir Path folder;
    private final Albedo albedo = CoreFixture.albedo();
    private int wait;
    private TestMenu menu;

    @BeforeEach
    void start() {
        CoreFixture.reset();
        wait = Picture.waitMs;
        Picture.waitMs = PATIENCE;
        albedo.settings().edit(PreviewFramesTest::withException);
        menu = new TestMenu(folder, WIDTH, HEIGHT, 1, new AlbedoMenu(albedo));
    }

    @AfterEach
    void leave() {
        Picture.waitMs = wait;
        menu.close();
        albedo.left();
    }

    /** A profile of the player, because the first change of a built-in one also shows a note. */
    private static Config withException(Config c) {
        Profile p = c.withActiveProfile("blue-hour").activeProfile();
        CategorySettings blocks = p.get(Category.BLOCKS).withRules(Arrays.asList(ExceptionsTest.rule("Stone", "stone")));
        return c.withImportedProfile(p.with(Category.BLOCKS, blocks).renamed("test"));
    }

    private int[] pixels() {
        int[] out = new int[WIDTH * HEIGHT];
        for (int i = 0; i < out.length; i++) out[i] = menu.pixel(i % WIDTH, i / WIDTH);
        return out;
    }

    /** The options of the control with the styles, which is not at the same place in each of them. */
    private List<String> styles() {
        List<String> out = new ArrayList<String>();
        for (String id : menu.menu().parts().keySet()) if (id.matches("[a-z_.0-9]+style/\\d/\\d")) out.add(id);
        return out;
    }

    private void press(int style) {
        menu.press(styles().get(style));
    }

    @ParameterizedTest
    @ValueSource(strings = {"blocks", "blocks/fluids", "items", "sky", "blocks/exceptions/blocks.0"})
    void theFirstFrameOfAStyleIsTheLastOne(String page) {
        menu.open(Albedo.MOD_ID, page.split("/"));
        // The menu fades in.
        menu.time += 1000;
        menu.tick();
        int styles = styles().size();
        assertTrue(styles > 2, page + " has " + menu.menu().parts().keySet());
        int[][] pictures = new int[styles][];
        // Twice, because a style can bring settings that stay for the next ones.
        for (int i = 0; i < 2 * styles; i++) {
            int style = i % styles;
            press(style);
            int[] first = pixels();
            for (int tick = 0; tick < 3; tick++) menu.tick();
            assertArrayEquals(pixels(), first, page + " changed after the first frame of style " + style);
            assertFalse(Arrays.equals(pictures[(style + styles - 1) % styles], first), page + " looks the same in style " + style);
            pictures[style] = first;
            menu.release();
        }
        // With no time between two styles.
        for (int style = 0; style < styles; style++) {
            press(style);
            assertArrayEquals(pictures[style], pixels(), page + " is late at style " + style);
            menu.release();
        }
    }

    @Test
    void aPreparedSkyNeedsNoBake() {
        Skyline line = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        Profile p = albedo.settings().get().activeProfile();
        p = ProfileSettings.withSky(p, SkyPresets.NEBULA);
        assertNull(line.paint(p, 64, 32, () -> true), "a bake that nobody wants stops");
        assertNotNull(line.prepare(Arrays.asList(SkyPresets.GALAXY, SkyPresets.NEBULA), 64, sky -> false, sky -> false));
        PixelBuffer.Heap picture = line.paint(p, 64, 32, () -> true);
        assertNotNull(picture, "the picture needs no bake any more");
    }

    @Test
    void onlyTheSkiesThatCanShowNextStayPrepared() {
        Skyline line = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        Profile p = albedo.settings().get().activeProfile();
        assertNotNull(line.prepare(Arrays.asList(SkyPresets.NEBULA, SkyPresets.GALAXY), 64, sky -> false, sky -> false));
        assertNotNull(line.prepare(Arrays.asList(SkyPresets.GALAXY, SkyPresets.DUSK), 64, sky -> false, sky -> false));
        for (SkyDesign sky : Arrays.asList(SkyPresets.GALAXY, SkyPresets.DUSK)) {
            assertNotNull(line.paint(ProfileSettings.withSky(p, sky), 64, 32, () -> true));
        }
        assertNull(line.paint(ProfileSettings.withSky(p, SkyPresets.NEBULA), 64, 32, () -> true));
        assertNull(line.prepare(Arrays.asList(SkyPresets.NEBULA), 64, sky -> true, sky -> false), "the player went on to another sky");
    }

    @Test
    void aSkyThatSomebodyWaitsForIsFinishedByAllThreads() {
        Skyline line = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        Set<Thread> alone = ConcurrentHashMap.newKeySet(), all = ConcurrentHashMap.newKeySet();
        line.prepare(Arrays.asList(SkyPresets.DUSK), 256, sky -> !alone.add(Thread.currentThread()) && false, sky -> false);
        assertEquals(Collections.singleton(Thread.currentThread()), alone);
        line.prepare(Arrays.asList(SkyPresets.AURORA), 256, sky -> !all.add(Thread.currentThread()) && false, sky -> true);
        assertTrue(Runtime.getRuntime().availableProcessors() == 1 || all.size() > 1);
        Profile p = albedo.settings().get().activeProfile();
        int[] hurried = line.paint(ProfileSettings.withSky(p, SkyPresets.AURORA), 256, 64, () -> true).argb();
        Skyline other = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        assertArrayEquals(other.paint(ProfileSettings.withSky(p, SkyPresets.AURORA), 256, 64, () -> false).argb(), hurried);
    }

    @Test
    void thePreparedSkiesHaveALimit() {
        int width = 800, most = 0;
        for (SkyPresets.Preset p : SkyPresets.all()) most += SkyBaker.bake(p.design(), width, width / 2, () -> false).bytes();
        assertTrue(most < Skyline.MOST_BYTES, "all ready-made skies have room, with " + most);
    }

    @Test
    void aSkyThatIsReadyDoesNotWaitForAnotherBake() throws InterruptedException {
        Skyline line = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        Profile p = ProfileSettings.withSky(albedo.settings().get().activeProfile(), SkyPresets.DUSK);
        line.prepare(Arrays.asList(SkyPresets.DUSK), 64, sky -> false, sky -> false);
        CountDownLatch began = new CountDownLatch(2), painted = new CountDownLatch(1); // asked once before the bake and then in it
        Thread preparing = new Thread(() -> line.prepare(Arrays.asList(SkyPresets.DUSK, SkyPresets.AURORA), 64, sky -> {
            if (sky.equals(SkyPresets.DUSK.baked())) return false;
            began.countDown();
            if (began.getCount() > 0) return false;
            try {
                painted.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return true;
        }, sky -> false));
        preparing.start();
        began.await();
        Thread painting = new Thread(() -> {
            line.paint(p, 64, 32, () -> false);
            painted.countDown();
        });
        painting.start();
        boolean isPainted = painted.await(PATIENCE, TimeUnit.MILLISECONDS);
        painted.countDown();
        preparing.join();
        painting.join();
        assertTrue(isPainted);
    }

    @Test
    void aPictureWaitsForTheSkyThatIsBeingPrepared() throws InterruptedException {
        Skyline line = new Skyline(new Thumbnails(new TextureStore(), location -> null, e -> { }));
        Profile p = ProfileSettings.withSky(albedo.settings().get().activeProfile(), SkyPresets.NEBULA);
        CountDownLatch began = new CountDownLatch(2); // asked once before the bake and then in it
        Thread preparing = new Thread(() -> line.prepare(Arrays.asList(p.get(Category.SKY).sky()), 256, sky -> {
            began.countDown();
            return false;
        }, sky -> false));
        preparing.start();
        began.await();
        assertNotNull(line.paint(p, 256, 64, () -> true), "a second bake would have stopped at once");
        preparing.join();
    }
}
