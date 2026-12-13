package dev.albedo.core.menu;

import dev.albedo.core.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Where each category of textures is in the menu. */
public final class Places {
    /** In the order of the menu. */
    public static final List<Category> ALL = Collections.unmodifiableList(Arrays.asList(Category.BLOCKS, Category.FLUIDS, Category.BLOCK_ENTITIES,
            Category.DECORATIONS, Category.BLOCK_BREAKING, Category.ITEMS, Category.PARTICLES, Category.ENTITIES, Category.PLAYERS, Category.SKY,
            Category.CLOUDS, Category.WEATHER));

    private Places() {}

    /** The word of a category in ids, texts and paths. */
    public static String id(Category c) {
        switch (c) {
            case BLOCK_ENTITIES: return "chests";
            case DECORATIONS: return "signs";
            case BLOCK_BREAKING: return "cracks";
            case ENTITIES: return "mobs";
            default: return c.key();
        }
    }

    /** The category with this word, or null. */
    public static Category byId(String id) {
        for (Category c : ALL) if (id(c).equals(id)) return c;
        return null;
    }

    public static String text(Category c) { return "albedo.place." + id(c); }

    /** The page of a category, such as ["blocks", "fluids"] for a tab of Blocks. */
    public static List<String> path(Category c) {
        switch (c) {
            case FLUIDS:
            case BLOCK_ENTITIES:
            case DECORATIONS:
            case BLOCK_BREAKING: return Arrays.asList("blocks", id(c));
            case CLOUDS:
            case WEATHER: return Arrays.asList(SkyPages.SKY, SkyPages.WEATHER);
            default: return Arrays.asList(id(c));
        }
    }

    /** The categories whose textures can be an exception of the page of {@code c}. */
    public static List<Category> together(Category c) {
        String first = path(c).get(0);
        return first.equals("blocks") ? ALL.subList(0, 5) : Collections.singletonList(c);
    }
}
