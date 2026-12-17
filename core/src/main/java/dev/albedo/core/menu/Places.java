package dev.albedo.core.menu;

import dev.albedo.core.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Places {
    public static final List<Category> ALL = Collections.unmodifiableList(Arrays.asList(Category.BLOCKS, Category.FLUIDS, Category.BLOCK_ENTITIES,
            Category.DECORATIONS, Category.BLOCK_BREAKING, Category.ITEMS, Category.PARTICLES, Category.ENTITIES, Category.PLAYERS, Category.SKY,
            Category.CLOUDS, Category.WEATHER));

    private Places() {}

    public static String id(Category c) {
        switch (c) {
            case BLOCK_ENTITIES: return "chests";
            case DECORATIONS: return "signs";
            case BLOCK_BREAKING: return "cracks";
            case ENTITIES: return "mobs";
            default: return c.key();
        }
    }

    public static Category byId(String id) {
        for (Category c : ALL) if (id(c).equals(id)) return c;
        return null;
    }

    public static String text(Category c) { return "albedo.place." + id(c); }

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

    public static List<Category> together(Category c) {
        String first = path(c).get(0);
        return first.equals("blocks") ? ALL.subList(0, 5) : Collections.singletonList(c);
    }
}
