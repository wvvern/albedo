package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.ConfigFixtures;
import dev.albedo.core.config.OwnSkies;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.core.texture.TextureClassifier;
import dev.albedo.core.texture.TextureKey;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyTest {
    @Test
    void configRoundTripsAndRulesWin() {
        String json = "{\n" +
                "  // comments are allowed\n" +
                "  \"activeProfile\": \"mine\",\n" +
                "  \"profiles\": { \"mine\": {\n" +
                "    \"fullbright\": true,\n" +
                "    \"blocks\": { \"mode\": \"solid\", \"color\": \"#222\", \"removeTint\": true,\n" +
                "      \"groups\": [ { \"name\": \"Glass\", \"match\": [\"*glass*\", \"minecraft:ice\"], \"color\": \"#80FFFFFF\" },\n" +
                "                    { \"match\": \"*_ore\", \"mode\": \"original\" } ] },\n" +
                "    \"sky\": { \"mode\": \"solid\", \"color\": \"black\" },\n" +
                "  } }\n" +
                "}";
        Config c = ConfigCodec.decode(json);
        Policy p = Policy.of(c);
        assertEquals(0xFF222222, p.appearanceFor(TextureClassifier.classify("minecraft:block/stone")).color());
        assertEquals(0x80FFFFFF, p.appearanceFor(TextureClassifier.classify("minecraft:block/glass_pane_top")).color());
        assertTrue(p.appearanceFor(TextureClassifier.classify("minecraft:block/diamond_ore")).isOriginal());
        assertTrue(p.removeTint(Category.BLOCKS));
        assertTrue(p.shows(Toggle.FULLBRIGHT));
        assertTrue(p.shows(Toggle.SHADOWS), "toggles not mentioned keep their defaults");
        assertTrue(p.overridesSky());
        assertArrayEquals(new float[]{0f, 0f, 0f}, p.skyRgb(), 0f);
        assertFalse(Policy.of(Config.defaults().withEnabled(true).withActiveProfile("minimal")).shows(Toggle.FULLBRIGHT));
        assertFalse(Policy.DISABLED.shows(Toggle.FULLBRIGHT));
        assertEquals(Appearance.Mode.HIDDEN, p.appearanceFor(TextureClassifier.classify("minecraft:textures/environment/sun.png")).mode());
        assertEquals(Appearance.Mode.SOLID, p.appearanceFor(TextureClassifier.classify("minecraft:textures/environment/end_sky.png")).mode());
        assertEquals(0xFFFFFFFF, p.appearanceFor(TextureClassifier.classify("minecraft:textures/colormap/grass.png")).color());
        assertTrue(p.appearanceFor(TextureClassifier.classify("minecraft:textures/entity/zombie/zombie.png")).isOriginal());

        assertEquals(c, ConfigCodec.decode(ConfigCodec.encode(c)));
    }

    @Test
    void withTheModOffEachSwitchIsAsTheGameHasIt() {
        for (Toggle t : Toggle.values()) assertEquals(t != Toggle.FULLBRIGHT, Policy.DISABLED.shows(t), t.key);
    }

    @Test
    void lightingAndShadowsDoNotChangeTextures() {
        Config c = Config.defaults().withEnabled(true).withActiveProfile("quake-white");
        Rule ground = new Rule("Ground", Arrays.asList("dirt", "grass_block*", "gravel"), Appearance.solid(0xFF7A5C3A), false);
        CategorySettings blocks = c.activeProfile().get(Category.BLOCKS).withRules(Collections.singletonList(ground));
        Policy p = Policy.of(c);
        assertTrue(p.sameTextures(Policy.of(c.withProfile(c.activeProfile().with(Toggle.FULLBRIGHT, false)))));
        assertTrue(p.sameTextures(Policy.of(c.withProfile(c.activeProfile().with(Toggle.SHADING, false)))));
        assertFalse(p.sameTextures(Policy.of(c.withEnabled(false))));
        assertFalse(p.sameTextures(Policy.of(c.withProfile(c.activeProfile().with(Category.BLOCKS, blocks)))));
        assertFalse(p.sameTextures(Policy.of(c.withProfile(c.activeProfile().with(Toggle.FOLIAGE, true)))));
        assertTrue(Policy.DISABLED.sameTextures(Policy.of(c.withEnabled(false))));
    }

    @Test
    void shadingAndTheTintsOfBlocksAndFluidsChangeMeshes() {
        Config c = Config.defaults().withEnabled(true).withActiveProfile("quake-white");
        Profile profile = c.activeProfile();
        Policy p = Policy.of(c);
        assertTrue(p.sameMeshes(Policy.of(c.withProfile(profile.with(Toggle.FULLBRIGHT, false)))));
        assertTrue(p.sameMeshes(Policy.of(c.withProfile(profile.with(Category.ITEMS, profile.get(Category.ITEMS).withRemoveTint(true))))));
        assertFalse(p.sameMeshes(Policy.of(c.withProfile(profile.with(Toggle.SHADING, !p.shows(Toggle.SHADING))))));
        for (Category tinted : new Category[]{Category.BLOCKS, Category.FLUIDS}) {
            CategorySettings flipped = profile.get(tinted).withRemoveTint(!p.removeTint(tinted));
            assertFalse(p.sameMeshes(Policy.of(c.withProfile(profile.with(tinted, flipped)))), tinted.name());
        }
    }

    @Test
    void foliageHidesPlantsButNotLeavesOrGrassBlocks() {
        Policy hidden = Policy.of(Presets.all().get("quake-white"));
        for (String plant : new String[]{"block/short_grass", "block/tall_grass_top", "block/poppy", "block/oak_sapling",
                "block/large_fern_bottom", "blocks/tallgrass", "blocks/flower_rose", "blocks/double_plant_grass_top"}) {
            assertEquals(Appearance.Mode.HIDDEN, hidden.appearanceFor(TextureClassifier.classify("minecraft:" + plant)).mode(), plant);
        }
        for (String block : new String[]{"block/grass_block_top", "block/oak_leaves", "blocks/grass_side", "block/stone"}) {
            assertNotEquals(Appearance.Mode.HIDDEN, hidden.appearanceFor(TextureClassifier.classify("minecraft:" + block)).mode(), block);
        }
        Policy shown = Policy.of(Presets.all().get("minimal"));
        assertEquals(Appearance.Mode.AVERAGE, shown.appearanceFor(TextureClassifier.classify("minecraft:block/poppy")).mode());
        assertTrue(shown.shows(Toggle.SHADING));
    }

    @Test
    void skyEditsDoNotRepaintTexturesButTheSunSwitchDoes() {
        Profile base = Config.defaults().activeProfile();
        CategorySettings sky = ConfigFixtures.layers(SkyPresets.DUSK);
        Policy a = Policy.of(base.with(Category.SKY, sky));
        Policy b = Policy.of(base.with(Category.SKY, sky.withSky(SkyPresets.DUSK.withLayer(0,
                SkyPresets.DUSK.layers().get(0).withOpacity(40)))));
        Policy c = Policy.of(base.with(Category.SKY, sky.withSky(SkyPresets.DUSK.withCelestial(SkyDesign.Celestial.SHOW))));
        Policy d = Policy.of(base.with(Category.SKY, sky.withSky(SkyPresets.DUSK.withExtent(SkyDesign.Extent.SPHERE))));
        assertTrue(a.sameTextures(b));
        assertTrue(a.sameTextures(d), "the extent changes no texture");
        assertFalse(a.sameTextures(c));
        TextureKey sun = new TextureKey(Category.SKY, "minecraft:textures/environment/sun.png");
        TextureKey end = new TextureKey(Category.SKY, "minecraft:textures/environment/end_sky.png");
        assertEquals(Appearance.Mode.HIDDEN, a.appearanceFor(sun).mode());
        assertEquals(Appearance.Mode.ORIGINAL, c.appearanceFor(sun).mode());
        assertEquals(Appearance.Mode.ORIGINAL, c.appearanceFor(end).mode());
        assertEquals(Policy.SkyStyle.LAYERS, a.skyStyle());
        assertNull(a.skyRgb(), "the flat sky color is only for Color");
        assertFalse(Appearance.of(Appearance.Mode.LAYERS).changesPixels());
    }

    @Test
    void foliageOverridesBlockGroupsInThemesAndCustomProfiles() {
        for (String name : new String[]{"bedwars", "blue-hour", "woodblock", "october"}) {
            Profile hidden = Presets.all().get(name).with(Toggle.FOLIAGE, false);
            Policy policy = Policy.of(hidden);
            for (String plant : new String[]{
                "block/short_grass", "block/tall_grass_top", "block/poppy", "block/dandelion",
                "block/torchflower", "block/pink_petals", "blocks/flower_rose", "blocks/tallgrass",
            }) {
                assertEquals(Appearance.Mode.HIDDEN, policy.appearanceFor(TextureClassifier.classify("minecraft:" + plant)).mode(),
                        name + ":" + plant);
            }
            assertNotEquals(Appearance.Mode.HIDDEN,
                    policy.appearanceFor(TextureClassifier.classify("minecraft:block/flower_pot")).mode(), name + ":flower_pot");
        }
        Rule keepPoppy = new Rule("Poppy", Collections.singletonList("poppy"), Appearance.ORIGINAL, false);
        Profile base = Config.defaults().activeProfile()
                .with(Category.BLOCKS, CategorySettings.UNTOUCHED.withRules(Collections.singletonList(keepPoppy)));
        assertEquals(Appearance.Mode.HIDDEN,
                Policy.of(base.with(Toggle.FOLIAGE, false)).appearanceFor(TextureClassifier.classify("minecraft:block/poppy")).mode());
        assertEquals(Appearance.Mode.ORIGINAL,
                Policy.of(base.with(Toggle.FOLIAGE, true)).appearanceFor(TextureClassifier.classify("minecraft:block/poppy")).mode());
    }

    @Test
    void shaderPackYieldsSkyFogAndCelestialsWhileKeepingBlockRecoloring() {
        Profile flat = Presets.all().get("quake-white");
        Policy noShader = Policy.of(flat, false);
        Policy withShader = Policy.of(flat, true);
        assertEquals(Policy.SkyStyle.FLAT, noShader.skyStyle());
        assertEquals(Policy.SkyStyle.VANILLA, withShader.skyStyle());
        assertFalse(withShader.overridesSky());
        assertNull(withShader.skyRgb());
        assertNull(withShader.skyDesign());
        assertFalse(noShader.sameTextures(withShader));
        for (String skyTex : new String[]{
            "minecraft:textures/environment/sun.png",
            "minecraft:textures/environment/moon_phases.png",
            "minecraft:textures/environment/end_sky.png",
        }) {
            assertEquals(Appearance.Mode.ORIGINAL, withShader.appearanceFor(TextureClassifier.classify(skyTex)).mode(), skyTex);
        }
        assertEquals(Appearance.Mode.SOLID, withShader.appearanceFor(TextureClassifier.classify("minecraft:block/stone")).mode());

        // Vanilla-sky profile (even with saved custom skies): toggling shaderPack does not mark textures changed.
        Profile minimal = Presets.all().get("minimal");
        assertTrue(Policy.of(minimal, false).sameTextures(Policy.of(minimal, true)));
        Profile withSavedSky = minimal.with(Category.SKY,
                CategorySettings.UNTOUCHED.withOwnSkies(new OwnSkies(Collections.singletonList(SkyPresets.DUSK), 0)));
        assertTrue(Policy.of(withSavedSky, false).sameTextures(Policy.of(withSavedSky, true)));

        // Category.OTHER (including PBR maps) always resolves to ORIGINAL.
        assertEquals(Appearance.Mode.ORIGINAL,
                noShader.appearanceFor(TextureClassifier.classify("minecraft:block/stone_n")).mode());
        assertEquals(Appearance.Mode.ORIGINAL,
                noShader.appearanceFor(TextureClassifier.classify("minecraft:block/stone_s")).mode());
    }

    @Test
    void cloudsHiddenAndSkyStyleRespectOnlyGroups() {
        CategorySettings cloudsOnlyGroups = CategorySettings.UNTOUCHED
                .withAppearance(Appearance.of(Appearance.Mode.HIDDEN))
                .withOnlyGroups(true);
        CategorySettings skyOnlyGroups = CategorySettings.UNTOUCHED
                .withAppearance(Appearance.solid(0xFF112233))
                .withOnlyGroups(true);
        Profile p = Presets.all().get("minimal").with(Category.CLOUDS, cloudsOnlyGroups).with(Category.SKY, skyOnlyGroups);
        Policy policy = Policy.of(p);
        assertFalse(policy.cloudsHidden());
        assertFalse(Policy.cloudsHidden(p));
        assertEquals(Policy.SkyStyle.VANILLA, policy.skyStyle());
        assertFalse(policy.overridesSky());
        assertNull(policy.skyRgb());
    }
}
