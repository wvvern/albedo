package dev.albedo.core.ui;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Rule;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GroupMatchesTest {
    private final GroupMatches matches = new GroupMatches();

    /** Vanilla textures, each with its own color. */
    private static Map<String, Integer> catalog(String... names) {
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < names.length; i++) out.put("minecraft:" + names[i], 0xFF000000 | i);
        return out;
    }

    private static CategorySettings groups(Rule... rules) {
        return new CategorySettings(Appearance.solid(0xFF808080), false, Arrays.asList(rules));
    }

    private static Rule group(String name, String... patterns) {
        return new Rule(name, Arrays.asList(patterns), Appearance.solid(0xFFFF0000), false);
    }

    private static List<String> patterns(List<GroupMatches.Suggestion> suggestions) {
        List<String> out = new ArrayList<String>();
        for (GroupMatches.Suggestion s : suggestions) out.add(s.pattern);
        return out;
    }

    private List<GroupMatches.Suggestion> suggest(String typed, Map<String, Integer> catalog, CategorySettings cs, int index) {
        matches.use(catalog, Collections.<String>emptySet(), false, cs);
        return matches.suggestions(typed, cs, index);
    }

    private GroupMatches.Chip chip(CategorySettings cs, int index, String pattern, Map<String, Integer> catalog) {
        matches.use(catalog, Collections.<String>emptySet(), false, cs);
        return matches.chip(cs, index, pattern);
    }

    @Test
    void theStemDropsFaceAndFrameSuffixes() {
        assertEquals("grass_block", GroupMatches.stem("grass_block_side_overlay"));
        assertEquals("generic", GroupMatches.stem("generic_7"));
        assertEquals("stone_bricks", GroupMatches.stem("stone_bricks"));
    }

    @Test
    void typedTextBecomesALowerCaseGlobWithoutTheVanillaNamespaceOrStaysARegex() {
        assertEquals("dirt", GroupMatches.toPattern(" Minecraft:Dirt "));
        assertEquals("mymod:dirt", GroupMatches.toPattern("MyMod:Dirt"));
        assertEquals("/^Fl/", GroupMatches.toPattern(" /^Fl/ "));
        assertEquals("dirt", GroupMatches.shortId("minecraft:dirt"));
        assertEquals("mymod:dirt", GroupMatches.shortId("mymod:dirt"));
    }

    @Test
    void theExactNameComesFirstThenPrefixesThenTheRest() {
        Map<String, Integer> catalog = catalog("coarse_dirt", "dirt_path_top", "dirt", "dirt_path_side");
        List<String> found = patterns(suggest("dirt", catalog, groups(group("Own")), 0));
        assertEquals(Arrays.asList("dirt", "dirt_path*", "dirt_path_top", "dirt_path_side", "coarse_dirt"), found);
    }

    @Test
    void aStemIsNoWholeBlockWhenItsGlobAlsoMatchesAnotherBlock() {
        Map<String, Integer> catalog = catalog("stone", "stone_top", "stone_bricks");
        List<String> found = patterns(suggest("stone", catalog, groups(group("Own")), 0));
        assertFalse(found.contains("stone*"), "stone* also matches stone_bricks: " + found);
        assertEquals("stone", found.get(0));

        found = patterns(suggest("grass", catalog("grass_block_top", "grass_block_side"), groups(group("Own")), 0));
        assertEquals("grass_block*", found.get(0));
    }

    @Test
    void atMostSixSuggestions() {
        String[] frames = new String[10];
        for (int i = 0; i < frames.length; i++) frames[i] = "generic_" + i;
        List<String> found = patterns(suggest("generic", catalog(frames), groups(group("Own")), 0));
        assertEquals(6, found.size());
        assertEquals("generic*", found.get(0));
    }

    @Test
    void aGlobOrRegexIsOfferedAsTyped() {
        Map<String, Integer> catalog = catalog("flame", "generic_0");
        assertEquals(Collections.singletonList("/^fl/"), patterns(suggest("/^fl/", catalog, groups(group("Own")), 0)));
        GroupMatches.Suggestion s = suggest("gen*", catalog, groups(group("Own")), 0).get(0);
        assertEquals("gen*", s.pattern);
        assertEquals(1, s.count);
        assertEquals(Integer.valueOf(0xFF000001), s.color);
    }

    @Test
    void aPatternOfTheGroupItselfIsNotOfferedAndOneOfAnotherGroupNamesIt() {
        Map<String, Integer> catalog = catalog("dirt", "gravel");
        CategorySettings cs = groups(group("Ground", "dirt"), group("Own", "gravel"));
        assertEquals(Collections.emptyList(), patterns(suggest("gravel", catalog, cs, 1)));
        GroupMatches.Suggestion dirt = suggest("dirt", catalog, cs, 1).get(0);
        assertEquals("Ground", dirt.owner);
    }

    @Test
    void aChipCountsTheTexturesThatAHigherGroupDidNotTake() {
        Map<String, Integer> catalog = catalog("dirt", "dirt_path_top");
        CategorySettings cs = groups(group("Ground", "dirt*"), group("Own", "dirt"));
        GroupMatches.Chip chip = chip(cs, 1, "dirt", catalog);
        assertEquals(1, chip.matched);
        assertEquals(0, chip.effective);
        assertEquals(Integer.valueOf(0xFF000000), chip.color);
        assertNull(chip(cs, 1, "sand", catalog).color, "nothing matches");
    }

    @Test
    void theCacheClearsWhenThePatternsOrTheCatalogChange() {
        Map<String, Integer> catalog = catalog("dirt", "gravel");
        CategorySettings cs = groups(group("Own"));
        List<GroupMatches.Suggestion> first = suggest("dirt", catalog, cs, 0);
        assertSame(first, suggest("dirt", catalog, cs, 0), "kept while nothing changes");
        assertNotSame(first, suggest("dirt", catalog("dirt", "gravel"), cs, 0), "a new catalog scans again");
        catalog = catalog("dirt");
        first = suggest("dirt", catalog, cs, 0);
        assertNotSame(first, suggest("dirt", catalog, groups(group("Own", "gravel")), 0), "new patterns scan again");
    }

    @Test
    void theNameOfAParticleFindsTheTexturesThatItDraws() {
        CategorySettings cs = groups(group("Own"));
        matches.use(catalog("big_smoke_0", "cherry_0", "flame", "generic_0", "generic_1", "smoker_top", "smoker_side", "cherry_planks"),
                Collections.<String>emptySet(), true, cs);
        List<GroupMatches.Suggestion> found = matches.suggestions("smoke", cs, 0);
        assertEquals(Arrays.asList("generic_*", "smoker*", "big_smoke_*", "smoker_top", "smoker_side", "big_smoke_0"), patterns(found));
        assertEquals("smoke", found.get(0).particle);
        assertEquals(2, found.get(0).count);
        GroupMatches.Suggestion leaves = matches.suggestions("cherry_leaves", cs, 0).get(0);
        assertEquals(1, leaves.count, "the planks are no cherry leaves");
        assertTrue(matches.suggestions("totem", cs, 0).isEmpty(), "this version has no such texture");
    }

    private List<GroupMatches.Suggestion> particles(String typed, String... names) {
        CategorySettings cs = groups(group("Own"));
        matches.use(catalog(names), Collections.<String>emptySet(), true, cs);
        return matches.suggestions(typed, cs, 0);
    }

    @Test
    void aPartOfAParticleNameComesAfterTheRealNames() {
        String[] names = {"generic_0", "generic_1", "drip_fall", "effect_0", "effect_1", "water_still", "redstone", "white_wool", "potion"};
        for (String typed : new String[]{"water", "red", "white", "pot"}) {
            GroupMatches.Suggestion first = particles(typed, names).get(0);
            assertTrue(first.pattern.startsWith(typed), typed + " gives " + first.pattern);
        }
        assertEquals(Arrays.asList("water_still", "drip_*", "generic_*"), patterns(particles("water", names)));
        assertEquals("generic_*", particles("underwater", names).get(0).pattern);
        assertEquals("redstone", particles("redstone", names).get(0).pattern);
        assertEquals("generic_*", particles("redstone", names).get(1).pattern);
    }

    @Test
    void eachPatternIsSuggestedOnce() {
        String[] names = {"bubble", "damage", "angry", "effect_0", "effect_1", "sweep_0", "sweep_1"};
        for (String typed : new String[]{"bubble", "damage", "angry", "angr", "effect", "sweep"}) {
            List<String> found = patterns(particles(typed, names));
            assertEquals(new HashSet<String>(found).size(), found.size(), typed + " gives " + found);
            assertFalse(found.contains("effect_*") || found.contains("sweep_*"), "the same as effect* and sweep*: " + found);
        }
        assertNull(particles("bubble", names).get(0).particle, "its own name is enough");
        assertEquals("damage", particles("damage_indicator", names).get(0).pattern);
    }

    @Test
    void theParticlesWithTexturesOfOtherNamesAreFound() {
        String[][] all = {{"sweep_attack", "sweep_0"}, {"small_flame", "flame"}, {"sulfur_bubbles", "bubble_white"},
            {"dripping_dripstone_water", "drip_hang"}, {"falling_dripstone_water", "drip_fall"}, {"dripping_dripstone_lava", "drip_hang"},
            {"falling_dripstone_lava", "drip_fall"}, {"end_rod", "glitter_0"}, {"totem", "glitter_3"}};
        for (String[] pair : all) {
            List<GroupMatches.Suggestion> found = particles(pair[0], pair[1], "stone");
            assertEquals(1, found.size(), pair[0]);
            assertEquals(1, found.get(0).count, pair[0]);
        }
    }

    @Test
    void idleTexturesAreFoundButDoNotCount() {
        Map<String, Integer> catalog = catalog("flame", "snowball", "snow");
        CategorySettings cs = groups(group("Own", "snow*", "*"));
        matches.use(catalog, new HashSet<String>(Arrays.asList("minecraft:snowball", "minecraft:snow")), true, cs);
        GroupMatches.Suggestion ball = matches.suggestions("snowball", cs, 0).get(0);
        assertEquals("snowball", ball.pattern);
        assertTrue(ball.idle());
        assertTrue(matches.chip(cs, 0, "snow*").idle());
        assertFalse(matches.chip(cs, 0, "*").idle());
        assertEquals(1, matches.chip(cs, 0, "*").matched);
        matches.use(catalog, Collections.<String>emptySet(), true, cs);
        assertFalse(matches.suggestions("snowball", cs, 0).get(0).idle(), "the switch came on");
        assertEquals(2, matches.chip(cs, 0, "snow*").matched);
    }
}
