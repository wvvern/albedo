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
        assertEquals("october", c.profileNameAt(-1));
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
    void armorAndCapeHaveTheirOwnToggles() {
        Config old = ConfigCodec.decode("{ \"activeProfile\": \"Mine\", \"profiles\": { \"Mine\": { \"armor\": false } } }");
        Config hidden = old.withProfile(old.activeProfile().with(Toggle.CAPE, false));
        assertFalse(Policy.of(hidden).shows(Toggle.ARMOR), "armor keeps its own value");
        assertTrue(Policy.of(old.withProfile(old.activeProfile().with(Toggle.ARMOR, true))).shows(Toggle.CAPE), "armor does not hide capes");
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
        assertEquals(SkyRender.SHARP, fresh.skyRender());
        Config fast8k = fresh.withSkyRender(SkyRender.FAST_8K);
        assertEquals(SkyRender.FAST_8K, fast8k.skyRender());
        assertEquals("blue-hour", fast8k.activeProfileName());
        assertTrue(fast8k.customProfiles().isEmpty());
        assertFalse(fresh.equals(fast8k));
        assertEquals(SkyRender.FAST_8K, fast8k.withActiveProfile("pastel").skyRender());
        assertEquals(SkyRender.FAST_8K, fast8k.withEnabled(true).skyRender());
        assertEquals(SkyRender.FAST_8K, fast8k.withKeys(new Config.KeyBinds("G", "H")).skyRender());
        assertEquals(SkyRender.FAST_8K, fast8k.withServer(new ServerRule("a.net", "minimal")).skyRender());
        assertEquals(SkyRender.FAST_8K, fast8k.withoutServer("a.net").skyRender());
        Config custom = fast8k.withProfile(fast8k.activeProfile().with(Toggle.SHADOWS, false));
        assertEquals(SkyRender.FAST_8K, custom.skyRender());
        assertEquals(SkyRender.FAST_8K, custom.withRenamedProfile(custom.activeProfileName(), "mine").skyRender());
        assertEquals(SkyRender.FAST_8K, custom.withoutProfile(custom.activeProfileName()).skyRender());
        assertEquals(fast8k, ConfigCodec.decode(ConfigCodec.encode(fast8k)));
        assertTrue(Policy.of(fresh.withEnabled(true)).sameTextures(Policy.of(fast8k.withEnabled(true))));
        assertTrue(Policy.of(fresh.withEnabled(true)).sameMeshes(Policy.of(fast8k.withEnabled(true))));
        assertEquals(SkyRender.FAST_8K, Policy.of(fast8k.withEnabled(true)).skyRender());
    }

    private static Appearance look(CategorySettings settings, String id) {
        return settings.lookOf(settings.ruleFor(id));
    }
}
