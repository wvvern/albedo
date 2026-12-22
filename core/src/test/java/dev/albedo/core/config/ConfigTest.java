package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {
    @Test
    void editingOperations() {
        Config fresh = Config.defaults();
        assertFalse(fresh.enabled());
        assertEquals("blue-hour", fresh.activeProfileName());
        assertEquals("bedwars", fresh.profileNameAt(1));
        assertEquals("prismatic", fresh.profileNameAt(-1));
        assertEquals(fresh, ConfigCodec.decode(ConfigCodec.encode(fresh)));

        Config c = fresh.withEnabled(true).withActiveProfile("quake-white");
        assertEquals("quake-black", c.profileNameAt(1));
        assertEquals("totality", c.profileNameAt(-1));
        assertEquals(c, ConfigCodec.decode(ConfigCodec.encode(c)));

        Rule ground = new Rule("Ground", Arrays.asList("dirt", "grass_block*", "gravel"), Appearance.solid(0xFF7A5C3A), false);
        CategorySettings blocks = c.activeProfile().get(Category.BLOCKS).withRules(Collections.singletonList(ground));
        assertEquals(0xFF7A5C3A, look(blocks, "minecraft:grass_block_side").color());
        assertEquals(0xFFFFFFFF, look(blocks, "minecraft:stone").color());

        CategorySettings red = c.activeProfile().get(Category.BLOCKS).withAppearance(Appearance.solid(0xFFFF0000));
        Appearance leaves = look(red, "minecraft:oak_leaves");
        assertEquals(0xFFFF0000, leaves.color());
        assertEquals(Appearance.Alpha.OPAQUE, leaves.alpha());

        assertSame(c, c.withRenamedProfile("quake-white", "mine"));
        assertSame(c, c.withoutProfile("minimal"));
        Config changed = c.withProfile(c.activeProfile().with(Toggle.SHADOWS, false));
        assertEquals("quake-white-custom", changed.activeProfileName());
        Config again = changed.withActiveProfile("quake-white");
        again = again.withProfile(again.activeProfile().with(Toggle.FULLBRIGHT, false));
        assertEquals("quake-white-custom-2", again.activeProfileName());
        assertFalse(again.activeProfile().is(Toggle.FULLBRIGHT));
        assertFalse(again.profiles().get("quake-white-custom").is(Toggle.SHADOWS));
        assertTrue(again.profiles().get("quake-white-custom").is(Toggle.FULLBRIGHT));
        assertEquals(Presets.all().get("quake-white"), changed.profiles().get("quake-white"));
        assertEquals(Collections.singleton("quake-white-custom"), changed.customProfiles().keySet());
        assertEquals(changed, ConfigCodec.decode(ConfigCodec.encode(changed)), "the file holds only the user profiles");
        assertFalse(ConfigCodec.encode(changed).contains("\"quake-white\": {"));

        Config renamed = changed.withRenamedProfile("quake-white-custom", "mine");
        assertEquals("mine", renamed.activeProfileName());
        assertEquals("mine", renamed.activeProfile().name());
        assertEquals("quake-white-2", c.freeProfileName("quake-white"));
        assertEquals("fresh", c.freeProfileName("fresh"));
        assertEquals(c.profiles(), renamed.withoutProfile("mine").profiles());

        Config old = ConfigCodec.decode("{ \"activeProfile\": \"minimal\", \"profiles\": { \"minimal\": { \"fullbright\": true } } }");
        assertEquals("minimal-custom", old.activeProfileName());
        assertTrue(old.activeProfile().is(Toggle.FULLBRIGHT));
    }

    @ParameterizedTest
    @EnumSource(value = Toggle.class, names = {"ARMOR", "CAPE", "NAME_TAGS", "TITLES", "ACTION_BAR", "BOSS_BARS", "SCOREBOARD"})
    void aSwitchThatOnlyHidesIsOnByDefault(Toggle toggle) {
        Config old = ConfigCodec.decode("{ \"activeProfile\": \"Mine\", \"profiles\": { \"Mine\": { \"shadows\": false } } }");
        assertTrue(old.activeProfile().is(toggle));
        assertTrue(Policy.of(old).shows(toggle));
        for (Profile p : Config.defaults().profiles().values()) assertTrue(p.is(toggle), p.name());
        assertFalse(ConfigCodec.encode(old).contains("\"" + toggle.key + "\""), "a default toggle is not written");

        Config hidden = old.withProfile(old.activeProfile().with(toggle, false));
        assertFalse(Policy.of(hidden).shows(toggle));
        assertTrue(ConfigCodec.encode(hidden).contains("\"" + toggle.key + "\": false"));
        Config again = ConfigCodec.decode(ConfigCodec.encode(hidden));
        assertEquals(hidden, again);
        assertFalse(again.activeProfile().is(toggle));
        assertFalse(again.activeProfile().is(Toggle.SHADOWS), "the other toggles keep their values");

        assertTrue(Policy.of(hidden.withEnabled(false)).shows(toggle), "with the mod off, the part shows");
        assertTrue(Policy.of(old).sameTextures(Policy.of(hidden)), "the toggle does not change textures");
        assertTrue(Policy.of(old).sameMeshes(Policy.of(hidden)), "the toggle does not change chunks");
        assertSame(toggle, Toggle.byKey(toggle.key));
    }

    @Test
    void groupsWhitelistAndBlacklist() {
        Appearance white = Appearance.solid(0xFFFFFFFF);
        Rule keep = new Rule("Ores", Collections.singletonList("*_ore"), Appearance.ORIGINAL, false);
        Rule globalLook = new Rule("Ground", Arrays.asList("dirt", "gravel"), white, false).withGlobalLook();

        CategorySettings everything = new CategorySettings(white, false, false, Collections.singletonList(keep));
        assertTrue(look(everything, "minecraft:diamond_ore").isOriginal());
        assertEquals(white, look(everything, "minecraft:stone"));

        CategorySettings only = new CategorySettings(white, false, true, Collections.singletonList(globalLook));
        assertTrue(look(only, "minecraft:stone").isOriginal());
        assertEquals(white, look(only, "minecraft:gravel"));

        Config withGroups = ConfigFixtures.with(Category.BLOCKS, only);
        Config decoded = ConfigCodec.decode(ConfigCodec.encode(withGroups));
        assertEquals(withGroups, decoded);
        assertTrue(decoded.activeProfile().get(Category.BLOCKS).rules().get(0).usesGlobalLook());
    }

    @Test
    void skyRenderPersistsAcrossEditsAndDoesNotForkBuiltInProfiles() {
        Config fresh = Config.defaults();
        assertEquals(SkyRender.FAST_8K, fresh.skyRender());
        Config sharp = fresh.withSkyRender(SkyRender.SHARP);
        assertEquals(SkyRender.SHARP, sharp.skyRender());
        assertEquals("blue-hour", sharp.activeProfileName());
        assertTrue(sharp.customProfiles().isEmpty());
        assertFalse(fresh.equals(sharp));
        assertEquals(SkyRender.SHARP, sharp.withActiveProfile("pastel").skyRender());
        assertEquals(SkyRender.SHARP, sharp.withEnabled(true).skyRender());
        assertEquals(SkyRender.SHARP, sharp.withKeys(new Config.KeyBinds("G", "H")).skyRender());
        assertEquals(SkyRender.SHARP, sharp.withServer(new ServerRule("a.net", "minimal")).skyRender());
        assertEquals(SkyRender.SHARP, sharp.withoutServer("a.net").skyRender());
        Config custom = sharp.withProfile(sharp.activeProfile().with(Toggle.SHADOWS, false));
        assertEquals(SkyRender.SHARP, custom.skyRender());
        assertEquals(SkyRender.SHARP, custom.withRenamedProfile(custom.activeProfileName(), "mine").skyRender());
        assertEquals(SkyRender.SHARP, custom.withoutProfile(custom.activeProfileName()).skyRender());
        assertEquals(sharp, ConfigCodec.decode(ConfigCodec.encode(sharp)));
        assertTrue(Policy.of(fresh.withEnabled(true)).sameTextures(Policy.of(sharp.withEnabled(true))));
        assertTrue(Policy.of(fresh.withEnabled(true)).sameMeshes(Policy.of(sharp.withEnabled(true))));
        assertEquals(SkyRender.SHARP, Policy.of(sharp.withEnabled(true)).skyRender());
    }

    @Test
    void skyScalePersistsAcrossEditsAndIsWrittenOnlyBelowFull() {
        Config fresh = Config.defaults();
        assertEquals(100, fresh.skyScale());
        assertFalse(ConfigCodec.encode(fresh).contains("skyScale"));
        assertEquals(10, fresh.withSkyScale(0).skyScale());
        assertEquals(100, fresh.withSkyScale(250).skyScale());
        Config half = fresh.withSkyScale(50);
        assertNotEquals(fresh, half);
        assertTrue(half.customProfiles().isEmpty());
        assertTrue(ConfigCodec.encode(half).contains("\"skyScale\": 50"), ConfigCodec.encode(half));
        assertEquals(half, ConfigCodec.decode(ConfigCodec.encode(half)));
        Config custom = half.withProfile(half.activeProfile().with(Toggle.SHADOWS, false));
        for (Config c : Arrays.asList(half.withActiveProfile("pastel"), half.withEnabled(true), half.withKeys(new Config.KeyBinds("G", "H")),
                half.withSkyRender(SkyRender.SHARP), half.withServer(new ServerRule("a.net", "minimal")), half.withoutServer("a.net"), custom,
                custom.withRenamedProfile(custom.activeProfileName(), "mine"), custom.withoutProfile(custom.activeProfileName()))) {
            assertEquals(50, c.skyScale());
        }
        assertEquals(50, Policy.of(half.withEnabled(true)).skyScale());
        assertEquals(100, Policy.of(half.withEnabled(false)).skyScale());
        assertEquals(100, Policy.of(half.activeProfile()).skyScale(), "a preview");
    }

    private static Appearance look(CategorySettings settings, String id) {
        return settings.lookOf(settings.ruleFor(id));
    }
}
