package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Profile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextureFilterTest {
    private static final List<Category> BLOCKS = Collections.singletonList(Category.BLOCKS),
            PARTICLES = Collections.singletonList(Category.PARTICLES);

    private final Map<Category, Map<String, Integer>> textures = new EnumMap<Category, Map<String, Integer>>(Category.class);
    private final Set<String> idle = Collections.singleton("minecraft:stone");
    private final TextureFilter filter = new TextureFilter(textures::get, p -> idle);
    private final Profile vanilla = new Profile("x", new EnumMap<>(Category.class), Profile.defaultToggles());

    TextureFilterTest() {
        for (Category c : Category.values()) textures.put(c, new TreeMap<String, Integer>());
        add(Category.BLOCKS, "blue_wool", "red_wool", "stone", "redstone_block", "wool");
        add(Category.FLUIDS, "water_still", "water_flow");
        add(Category.PARTICLES, "generic_0", "generic_1", "flame", "stone");
    }

    private void add(Category c, String... names) { for (String n : names) textures.get(c).put("minecraft:" + n, 0xFF000000 + n.length()); }

    private List<String> find(Profile p, List<Category> in, String text) {
        List<String> out = new ArrayList<String>();
        for (TextureFilter.Found f : filter.find(p, in, text)) out.add(f.pattern() + (f.all() ? " " + f.count() : ""));
        return out;
    }

    @Test
    void aTextFindsAllTogetherAndThenEachWithTheBestFirst() {
        assertEquals(Arrays.asList("*wool* 3", "wool", "blue_wool", "red_wool"), find(vanilla, BLOCKS, " Wool "));
        assertEquals(Arrays.asList("*red* 2", "red_wool", "redstone_block"), find(vanilla, BLOCKS, "minecraft:red"));
        assertEquals(Arrays.asList("blue_wool"), find(vanilla, BLOCKS, "blue"));
        assertEquals(5, find(vanilla, BLOCKS, "").size());
        assertEquals(Collections.<String>emptyList(), find(vanilla, BLOCKS, "nothing"));
    }

    @Test
    void aPatternStaysAsItIsTyped() {
        assertEquals(Arrays.asList("*_wool 2", "blue_wool", "red_wool"), find(vanilla, BLOCKS, "*_wool"));
        assertEquals(Arrays.asList("/^(red|blue)_/ 2", "blue_wool", "red_wool"), find(vanilla, BLOCKS, "/^(red|blue)_/"));
        assertEquals(Collections.<String>emptyList(), find(vanilla, BLOCKS, "/(/"));
    }

    @Test
    void thereIsNoNewSearchInEachFrame() {
        List<TextureFilter.Found> found = filter.find(vanilla, BLOCKS, "red");
        assertSame(found, filter.find(vanilla.renamed("other"), BLOCKS, "red"));
    }

    @Test
    void severalCategoriesAreSearchedTogether() {
        assertEquals(Arrays.asList("*w* 3", "*w* 2", "wool", "water_flow", "water_still", "blue_wool", "red_wool"),
                find(vanilla, Arrays.asList(Category.BLOCKS, Category.FLUIDS), "w"));
    }

    @Test
    void theNameOfAParticleFindsItsTextures() {
        List<TextureFilter.Found> found = filter.find(vanilla, PARTICLES, "smoke");
        assertEquals("generic_*", found.get(0).pattern());
        assertEquals("smoke", found.get(0).particle());
        TextureFilter.Found stone = filter.find(vanilla, PARTICLES, "stone").get(0);
        assertEquals(0, stone.count(), "a bit of a block that nothing recolors");
        assertFalse(stone.all());
    }

    @Test
    void theTexturesOfAnExceptionAreCounted() {
        assertEquals(3, filter.covered(vanilla, Category.BLOCKS, "*wool*").count());
        TextureFilter.Found none = filter.covered(vanilla, Category.BLOCKS, "gone");
        assertNull(none.id());
        assertTrue(none.all());
    }
}
