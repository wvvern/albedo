package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.Toggle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What {@link Albedo#apply} does to the loaded textures for each kind of config change. */
class AlbedoRefreshTest {
    private final Albedo albedo = CoreFixture.albedo();
    private final FakePlatform p = CoreFixture.platform();

    @BeforeEach
    void defaults() {
        CoreFixture.reset();
    }

    @Test
    void aMessageOfAlbedoIsNotTakenForTextOfTheServer() {
        albedo.toggle();
        assertTrue(Albedo.isOwnMessage(p.message), p.message);
        assertFalse(Albedo.isOwnMessage("Albedo captured point B"));
        assertFalse(Albedo.isOwnMessage(null));
    }

    @Test
    void settingsChangesRepaintInsteadOfReloading() {
        Config c = albedo.config();

        // Fullbright, the text of servers and the sky color are read each frame: nothing to repaint.
        RefreshResult r = null;
        for (Toggle t : new Toggle[]{Toggle.FULLBRIGHT, Toggle.NAME_TAGS, Toggle.TITLES, Toggle.ACTION_BAR, Toggle.BOSS_BARS, Toggle.SCOREBOARD}) {
            r = albedo.apply(albedo.config().withProfile(albedo.config().activeProfile().with(t, false)));
            assertEquals(RefreshResult.Outcome.UNCHANGED, r.outcome, t.key);
        }
        assertEquals(0, p.uploads + p.reloads + p.rebuilds);

        // A new group repaints its blocks only.
        c = albedo.config();
        Rule ground = new Rule("Ground", Collections.singletonList("dirt"), Appearance.solid(0xFFFF0000), false);
        CategorySettings blocks = c.activeProfile().get(Category.BLOCKS);
        List<Rule> groups = new ArrayList<Rule>(blocks.rules());
        groups.add(0, ground);
        r = albedo.apply(c.withProfile(c.activeProfile().with(Category.BLOCKS, blocks.withRules(groups))));
        assertEquals(RefreshResult.Outcome.REPAINTED, r.outcome);
        assertEquals(1, r.repainted);
        assertEquals(1, p.uploads);

        // Shading and tints are in the chunk meshes: rebuild them, never reload.
        c = albedo.config();
        r = albedo.apply(c.withProfile(c.activeProfile().with(Toggle.SHADING, false)));
        assertEquals(RefreshResult.Outcome.REBUILT_CHUNKS, r.outcome);
        c = albedo.config();
        albedo.apply(c.withProfile(c.activeProfile().with(Category.BLOCKS, c.activeProfile().get(Category.BLOCKS).withRemoveTint(false))));
        assertEquals(2, p.rebuilds);

        // Off and on again: all textures repaint, except the stick, which the default profile does not change.
        p.resetCounters();
        albedo.apply(albedo.config().withEnabled(false));
        assertEquals(11, p.uploads);
        assertEquals(0, p.reloads);
    }

    @Test
    void whatTheFileKeepsForANewerVersionNeitherRepaintsNorGetsLost() throws IOException {
        Path file = CoreFixture.dir().toPath().resolve("albedo/config.json");
        Config mine = CoreFixture.withOwnProfile();
        albedo.apply(mine);
        p.reset();
        String saved = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        edit(file, saved.replace("\"mode\": \"solid\"", "\"mode\": \"solid\",\n\"glow\": 5"));
        assertEquals(0, p.uploads + p.reloads + p.rebuilds);
        assertTrue(p.message.contains("config reloaded, settings not understood: "), p.message);
        assertEquals(1, p.warnings.size());
        for (int i = 0; i < 100; i++) albedo.clientTick(false);
        assertEquals(1, p.warnings.size(), "the log names them once");

        // The settings screen can still hold the config from before the file changed.
        String kept = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertEquals(RefreshResult.Outcome.UNCHANGED, albedo.apply(mine).outcome);
        assertEquals(kept, new String(Files.readAllBytes(file), StandardCharsets.UTF_8), "nothing to save");
        albedo.toggle();
        String toggled = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertEquals(kept.split("glow").length, toggled.split("glow").length);

        edit(file, "{ broken");
        assertTrue(p.message.contains("config error"), p.message);
        albedo.toggle();
        assertFalse(albedo.unsaved());
        assertEquals(toggled.replace("\"enabled\": false", "\"enabled\": true"), new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        Path copy = file.resolveSibling("config.invalid.json");
        assertEquals("{ broken", new String(Files.readAllBytes(copy), StandardCharsets.UTF_8));
        Files.delete(copy);
    }

    /** Writes the file as another program and waits for the tick that reads it. */
    private void edit(Path file, String json) throws IOException {
        Files.write(file, json.getBytes(StandardCharsets.UTF_8));
        assertTrue(file.toFile().setLastModified(file.toFile().lastModified() - 5000));
        for (int i = 0; i < 20; i++) albedo.clientTick(false);
    }

    @Test
    void aRepaintThatCannotReachTheGpuReloads() {
        p.flushFails = true;
        RefreshResult r = albedo.apply(albedo.config().withEnabled(false));
        assertEquals(RefreshResult.Outcome.RELOADED, r.outcome);
        assertNotNull(r.reason);
        assertEquals(1, p.reloads, "the core reloads, the adapter does not");
    }
}
