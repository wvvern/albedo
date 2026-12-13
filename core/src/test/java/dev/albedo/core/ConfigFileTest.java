package dev.albedo.core;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.Profile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** The config file: its first write, the copies of a file that a save replaces, and the export of a profile. */
class ConfigFileTest {
    @TempDir
    Path dir;

    private ConfigFile file() {
        return new ConfigFile(new FakePlatform(dir.toFile()));
    }

    private Path configJson() {
        return dir.resolve("albedo/config.json");
    }

    @Test
    void aMissingFileGetsTheDefaults() throws IOException {
        ConfigFile file = file();
        assertEquals(Config.defaults(), file.loadOrCreate());
        assertEquals(Config.defaults(), ConfigCodec.decode(read(configJson())));
        assertFalse(file.changedOnDisk());
    }

    @Test
    void aBrokenFileIsSetAsideBeforeTheFirstSave() throws IOException {
        Path first = dir.resolve("albedo/config.invalid.json"), second = dir.resolve("albedo/config.invalid-2.json");
        write("{ not json");
        ConfigFile file = file();
        assertEquals(Config.defaults(), file.loadOrCreate());
        assertEquals("{ not json", read(configJson()), "a read changes nothing");
        assertFalse(Files.exists(first));
        Config off = Config.defaults().withEnabled(false);
        assertTrue(file.save(off));
        assertTrue(file.save(off));
        assertEquals("{ not json", read(first));
        assertFalse(Files.exists(second), "one copy for one file");
        assertEquals(off, file().loadOrCreate());

        // The player breaks it again just before the mod saves.
        write("{ \"enabled\": true");
        touch(-10000);
        assertTrue(file.save(off));
        assertEquals("{ not json", read(first), "an older copy stays");
        assertEquals("{ \"enabled\": true", read(second));
        assertEquals(off, file.load());
    }

    @Test
    void aBrokenFileThatCannotBeSetAsideStays() throws IOException {
        write("{ not json");
        ConfigFile file = file();
        file.loadOrCreate();
        Path folder = configJson().getParent();
        assumeTrue(folder.toFile().setWritable(false) && !Files.isWritable(folder), "the root user writes everywhere");
        try {
            assertFalse(file.save(Config.defaults()));
            assertFalse(file.save(Config.defaults()), "the next save too");
            assertEquals("{ not json", read(configJson()));
        } finally {
            assertTrue(folder.toFile().setWritable(true));
        }
        assertTrue(file.save(Config.defaults()));
        assertEquals("{ not json", read(dir.resolve("albedo/config.invalid.json")));
    }

    @Test
    void aFileOfANewerVersionGetsABackupBeforeTheFirstSave() throws IOException {
        String newer = "{ \"format\": 3, \"enabled\": true, \"weather\": [1, 2] }";
        write(newer);
        Path first = dir.resolve("albedo/config.format-3.json"), second = dir.resolve("albedo/config.format-3-2.json");
        ConfigFile file = file();
        Config c = file.loadOrCreate();
        assertFalse(Files.exists(first), "a read changes nothing");
        assertEquals(newer, read(configJson()));
        assertTrue(file.save(c.withEnabled(false)));
        assertTrue(file.save(c));
        assertEquals(newer, read(first));
        assertFalse(Files.exists(second), "one backup for one file");
        String own = read(configJson());
        assertTrue(own.contains("\"format\": 3") && own.contains("\"weather\": [1, 2]"), own);

        // The next start finds the file that this version wrote.
        file = file();
        assertTrue(file.save(file.loadOrCreate().withEnabled(false)));
        assertFalse(Files.exists(second));

        // The player went back to the newer version for a while.
        String again = "{ \"format\": 3, \"enabled\": false, \"weather\": [5] }";
        write(again);
        file = file();
        assertTrue(file.save(file.loadOrCreate().withEnabled(true)));
        assertEquals(newer, read(first), "an older backup stays");
        assertEquals(again, read(second));
    }

    @Test
    void aFileOfANewerVersionWithoutRoomForABackupStays() throws IOException {
        String newer = "{ \"format\": 2 }";
        write(newer);
        ConfigFile file = file();
        Config c = file.loadOrCreate();
        Path folder = configJson().getParent();
        assumeTrue(folder.toFile().setWritable(false) && !Files.isWritable(folder), "the root user writes everywhere");
        try {
            assertFalse(file.save(c.withEnabled(false)));
            assertEquals(newer, read(configJson()));
        } finally {
            assertTrue(folder.toFile().setWritable(true));
        }
        assertTrue(file.save(c.withEnabled(false)));
        assertEquals(newer, read(dir.resolve("albedo/config.format-2.json")));
    }

    @Test
    void aDeletedFileOfANewerVersionNeedsNoBackup() throws IOException {
        for (boolean seen : new boolean[]{false, true}) {
            write("{ \"format\": 2 }");
            ConfigFile file = file();
            Config c = file.loadOrCreate();
            Files.delete(configJson());
            if (seen) assertThrows(IOException.class, file::load);
            assertTrue(file.save(c), "seen by a tick: " + seen);
            assertTrue(Files.exists(configJson()));
        }
    }

    @Test
    void aChangeOnDiskThatAFailedSaveFindsIsStillRead() throws IOException {
        ConfigFile file = file();
        Config c = file.loadOrCreate();
        write("{ \"enabled\": false }");
        touch(-10000);
        File folder = configJson().getParent().toFile(), json = configJson().toFile();
        assumeTrue(folder.setWritable(false) && json.setWritable(false) && !Files.isWritable(configJson()), "the root user writes everywhere");
        try {
            assertFalse(file.save(c));
            assertTrue(file.changedOnDisk());
        } finally {
            assertTrue(folder.setWritable(true) && json.setWritable(true));
        }
    }

    @Test
    void aReadOnlyFolderStillSavesAFileOfThisVersion() throws IOException {
        ConfigFile file = file();
        Config c = file.loadOrCreate();
        Path folder = configJson().getParent();
        assumeTrue(folder.toFile().setWritable(false) && !Files.isWritable(folder), "the root user writes everywhere");
        try {
            assertTrue(file.save(c.withEnabled(false)));
        } finally {
            assertTrue(folder.toFile().setWritable(true));
        }
        assertFalse(file.load().enabled());
    }

    @Test
    void theLogNamesEachSettingOnlyOnce() throws IOException {
        FakePlatform platform = new FakePlatform(dir.toFile());
        ConfigFile file = new ConfigFile(platform);
        write("{ \"enabeld\": false }");
        file.loadOrCreate();
        assertEquals(1, platform.warnings.size());
        assertTrue(platform.warnings.get(0).contains("root: unknown setting 'enabeld'. Use one of [enabled, "), platform.warnings.get(0));
        for (int i = 0; i < 5; i++) file.load();
        assertEquals(1, platform.warnings.size(), "a reload of the same mistake is silent");
        write("{ \"enabeld\": false, \"foo\": 1 }");
        file.load();
        assertEquals(2, platform.warnings.size());
        assertFalse(platform.warnings.get(1).contains("enabeld"), platform.warnings.get(1));
        assertEquals(2, file.problems());
        assertTrue(file.save(file.load().withEnabled(false)));
        assertFalse(file.changedOnDisk(), "its own save is no reason to read the file again");
    }

    @Test
    void aSavedConfigLoadsAgain() throws IOException {
        ConfigFile file = file();
        Config c = Config.defaults().withEnabled(false);
        file.save(c);
        assertFalse(file.changedOnDisk());
        assertEquals(c, file.load());
        assertTrue(configJson().toFile().setLastModified(configJson().toFile().lastModified() - 10000));
        assertTrue(file.changedOnDisk());
    }

    @Test
    void aSaveGoesThroughASymbolicLink() throws IOException {
        Path target = Files.createDirectories(dir.resolve("dotfiles")).resolve("albedo.json");
        Files.write(target, new byte[0]);
        Files.createDirectories(configJson().getParent());
        Files.createSymbolicLink(configJson(), target);
        Config c = Config.defaults().withEnabled(false);
        file().save(c);
        assertTrue(Files.isSymbolicLink(configJson()));
        assertEquals(c, ConfigCodec.decode(read(target)));
    }

    @Test
    void theFirstSaveMakesTheFileOfASymbolicLink() throws IOException {
        Path target = Files.createDirectories(dir.resolve("dotfiles")).resolve("albedo.json");
        Files.createDirectories(configJson().getParent());
        Files.createSymbolicLink(configJson(), target);
        file().loadOrCreate();
        assertTrue(Files.isSymbolicLink(configJson()));
        assertEquals(Config.defaults(), ConfigCodec.decode(read(target)));
    }

    @Test
    void aFolderThatTakesNoNewFileStillSaves() throws IOException {
        ConfigFile file = file();
        file.loadOrCreate();
        // In place of a folder without write access, which the root user of a CI container can write to.
        Files.createDirectories(dir.resolve("albedo/config.json.tmp/full"));
        Config c = Config.defaults().withEnabled(false);
        file.save(c);
        assertEquals(c, file.load());
    }

    @Test
    void anExportedProfileGetsAFileName() throws IOException {
        Profile p = Config.defaults().activeProfile().renamed("my profile/1");
        File out = file().exportProfile(p.name(), "{}");
        assertEquals(dir.resolve("albedo/profiles/my_profile_1.json").toFile(), out);
        assertEquals("{}", read(out.toPath()));
    }

    private void write(String text) throws IOException {
        Files.createDirectories(configJson().getParent());
        Files.write(configJson(), text.getBytes(StandardCharsets.UTF_8));
    }

    private void touch(int ms) {
        assertTrue(configJson().toFile().setLastModified(System.currentTimeMillis() + ms));
    }

    private static String read(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }
}
