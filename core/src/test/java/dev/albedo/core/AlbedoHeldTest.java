package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.ServerRule;
import dev.albedo.core.config.SkyRender;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyPresets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlbedoHeldTest {
    private final Albedo albedo = CoreFixture.albedo();
    private final FakePlatform p = CoreFixture.platform();

    @BeforeEach
    void defaults() {
        CoreFixture.reset();
        albedo.apply(CoreFixture.withOwnProfile());
        p.reset();
    }

    @AfterEach
    void leave() {
        albedo.left();
    }

    private static Config blocks(Config c, int argb) {
        Profile profile = c.activeProfile();
        CategorySettings blocks = profile.get(Category.BLOCKS);
        return c.withProfile(profile.with(Category.BLOCKS, blocks.withAppearance(Appearance.solid(argb))));
    }

    private int work() { return p.uploads + p.reloads + p.rebuilds; }

    private void rest() { for (int i = 0; i < 3; i++) albedo.clientTick(true); }

    @Test
    void theWorldTakesAChangeWhileTheMenuIsOpenWhenItRests() throws IOException {
        Config before = albedo.config();
        Policy world = Albedo.currentPolicy();
        Config red = null;
        for (int i = 0; i < 5; i++) {
            red = blocks(albedo.config(), 0xFFFF0000 + i);
            albedo.show(red);
            assertEquals(red, albedo.config());
            albedo.clientTick(true);
        }
        assertEquals(before, CoreFixture.saved(), "a change that goes on is not saved");
        assertEquals(0, work());
        assertSame(world, Albedo.currentPolicy(), "a texture that loads now gets the look of the world around it");
        rest();
        assertTrue(p.uploads > 0);
        assertEquals(before, CoreFixture.saved());
        assertTrue(albedo.keep());
        assertEquals(red, CoreFixture.saved());
        p.resetCounters();
        rest();
        assertEquals(0, work(), "the world has it");

        albedo.show(red.withProfile(red.activeProfile().with(Toggle.SHADING, false)));
        assertTrue(albedo.keep());
        rest();
        assertEquals(1, p.rebuilds);
        assertFalse(Albedo.currentPolicy().shows(Toggle.SHADING));
        p.resetCounters();
        albedo.left();
        assertEquals(0, work());
    }

    @Test
    void skyRenderSettlesWithoutRepaintsAndPreservesBakedSerial() throws InterruptedException, IOException {
        Config c = albedo.config().withSkyRender(SkyRender.FAST_8K);
        Profile profile = c.activeProfile();
        CategorySettings now = profile.get(Category.SKY);
        albedo.show(c.withProfile(profile.with(Category.SKY, now.withStyle(Appearance.Mode.LAYERS).withSky(SkyPresets.DUSK))));
        rest();
        for (int i = 0; i < 1000 && Albedo.skyImage() == null; i++) {
            Thread.sleep(10);
            albedo.clientTick(true);
        }
        SkyImage first = Albedo.skyImage();
        assertNotNull(first);
        assertEquals(SkyRender.FAST_8K, Albedo.currentPolicy().skyRender());
        assertEquals(SkyRender.FAST_8K, first.render());
        assertTrue(first.drawsFast8k());

        p.resetCounters();
        albedo.show(albedo.config().withSkyRender(SkyRender.FAST));
        assertTrue(albedo.keep());
        rest();
        assertEquals(0, work());
        assertEquals(SkyRender.FAST, CoreFixture.saved().skyRender());
        assertEquals(SkyRender.FAST, Albedo.currentPolicy().skyRender());
        assertEquals(first.bakedSerial(), Albedo.skyImage().bakedSerial());
        assertEquals(SkyRender.FAST, Albedo.skyImage().render());
    }

    @Test
    void theWorldTakesAnotherSkyWhileTheMenuIsOpen() throws InterruptedException {
        for (SkyPresets.Preset sky : SkyPresets.all()) {
            Config c = albedo.config();
            Profile profile = c.activeProfile();
            CategorySettings now = profile.get(Category.SKY);
            albedo.show(c.withProfile(profile.with(Category.SKY, now.withStyle(Appearance.Mode.LAYERS).withSky(sky.design()))));
            rest();
            for (int i = 0; i < 1000 && !sky.design().equals(Albedo.currentPolicy().skyDesign()); i++) {
                assertNull(Albedo.currentPolicy().skyDesign(), "only the first custom sky waits for its image");
                Thread.sleep(10);
                albedo.clientTick(true);
            }
            assertEquals(sky.design(), Albedo.currentPolicy().skyDesign(), sky.key());
            assertNotNull(Albedo.skyImage(), "the sky of the game never shows in between");
        }
    }

    @Test
    void theResourcesReloadOnceForAllChangesWhenTheMenuIsGone() {
        p.flushFails = true;
        for (int i = 0; i < 5; i++) {
            albedo.show(blocks(albedo.config(), 0xFFFF0000 + i));
            rest();
            albedo.keep();
            rest();
        }
        assertEquals(0, p.reloads);
        albedo.show(blocks(albedo.config(), 0xFF00FF00));
        albedo.left();
        rest();
        assertEquals(1, p.reloads);
    }

    @Test
    void aSwitchOnAScreenSavesAtOnceAndReloadsWhenNoScreenIsOpen() throws IOException {
        p.flushFails = true;
        albedo.clientTick(true);
        albedo.turn(false);
        assertFalse(CoreFixture.saved().enabled());
        rest();
        assertSame(Policy.DISABLED, Albedo.currentPolicy());
        assertEquals(0, p.reloads, "a reload takes the mouse from the menu");
        albedo.clientTick(false);
        assertEquals(1, p.reloads);
    }

    @Test
    void aMenuThatChangesNothingInTheEndPaintsNothing() {
        Config before = albedo.config();
        albedo.show(blocks(before, 0xFFFF0000));
        albedo.keep();
        albedo.show(before);
        albedo.keep();
        albedo.left();
        assertEquals(0, work());
    }

    @Test
    void leavingInTheMiddleOfAChangeSavesIt() throws IOException {
        Config red = blocks(albedo.config(), 0xFFFF0000);
        albedo.show(red);
        albedo.left();
        assertEquals(red, CoreFixture.saved());
        assertTrue(p.uploads > 0);
    }

    @Test
    void whatHappensOutsideOfTheMenuReachesTheWorldToo() throws IOException {
        albedo.show(blocks(albedo.config(), 0xFFFF0000));
        albedo.keep();
        File file = new File(CoreFixture.dir(), "albedo/config.json");
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Files.write(file.toPath(), text.replace("#FF0000", "#00FF00").getBytes(StandardCharsets.UTF_8));
        assertTrue(file.setLastModified(file.lastModified() - 5000));
        for (int i = 0; i < 20; i++) albedo.clientTick(true);
        assertEquals(0xFF00FF00, albedo.config().activeProfile().get(Category.BLOCKS).appearance().color());
        albedo.toggle();
        assertFalse(albedo.config().enabled());
        rest();
        assertTrue(p.uploads > 0);
        assertSame(Policy.DISABLED, Albedo.currentPolicy());
    }

    @Test
    void onAServerWithItsOwnProfileTheMenuChangesThisVisitAndNotTheUsualProfile() throws IOException {
        albedo.apply(albedo.storedConfig().withServer(new ServerRule("test.net", "quake-black")));
        CoreFixture.playOn("test.net");
        assertEquals("quake-black", albedo.config().activeProfileName());
        albedo.show(albedo.config().withActiveProfile("pastel"));
        albedo.keep();
        assertEquals("pastel", albedo.config().activeProfileName());
        assertEquals("test", CoreFixture.saved().activeProfileName());
        albedo.left();
        CoreFixture.playOn(null);
        assertEquals("test", albedo.config().activeProfileName());
    }

    @Test
    void aFileThatCannotBeWrittenIsSaidAndWrittenWithTheNextChange() throws IOException {
        File file = new File(CoreFixture.dir(), "albedo/config.json");
        Config red = blocks(albedo.config(), 0xFFFF0000);
        Files.delete(file.toPath());
        assertTrue(file.mkdir());
        Files.write(file.toPath().resolve("full"), new byte[1]);
        try {
            albedo.show(red);
            assertFalse(albedo.keep());
            assertTrue(albedo.unsaved());
        } finally {
            Files.delete(file.toPath().resolve("full"));
            Files.delete(file.toPath());
            Files.deleteIfExists(file.toPath().resolveSibling("config.invalid.json"));
        }
        assertTrue(albedo.keep());
        assertEquals(red, CoreFixture.saved());
        assertNotEquals(Config.defaults(), red);
    }

    @Test
    void aKeyInTheGameSavesAndSaysWhatItDid() throws IOException {
        albedo.toggle();
        assertFalse(albedo.config().enabled());
        assertSame(Policy.DISABLED, Albedo.currentPolicy());
        assertFalse(CoreFixture.saved().enabled());
        assertEquals("Albedo: off", p.message);
    }
}
