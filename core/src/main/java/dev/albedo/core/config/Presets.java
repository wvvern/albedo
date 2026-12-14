package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.ModFiles;
import dev.albedo.core.sky.SkyPresets;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The built-in profiles, which come from the mod and not from the config file so that they cannot change and an update
 * can improve them.
 */
public final class Presets {
    /** The profiles in {@code assets/albedo/profiles/}, each in the format of an exported profile. */
    static final List<String> THEMES = Collections.unmodifiableList(Arrays.asList("blue-hour", "bedwars", "woodblock", "october"));
    private static final Pattern COPY_NAME = Pattern.compile("(.+)-custom(-[0-9]+)?");
    private static final Map<String, Profile> ALL;

    static {
        Map<String, Profile> m = new LinkedHashMap<String, Profile>();
        for (Profile p : new Profile[]{quake(true), quake(false), minimal(), pastel(), prismatic()}) m.put(p.name(), p.withBase(p.name()));
        for (String name : THEMES) m.put(name, theme(name).withBase(name));
        ALL = Collections.unmodifiableMap(m);
    }

    private Presets() {}

    /** In menu order. */
    public static Map<String, Profile> all() {
        return ALL;
    }

    /**
     * The built-in profile that {@code p} began as a copy of, or null when it is not known or gone. Copies of 1.0 have no note of it, but
     * the name that the mod gave them, such as "quake-white-custom-2".
     */
    public static Profile baseOf(Profile p) {
        if (p.base() != null) return ALL.get(p.base());
        String from = copiedFrom(p.name());
        return from == null ? null : ALL.get(from);
    }

    /** The built-in profile whose name is in the one that the mod gives to a changed copy, or null for any other name. */
    public static String copiedFrom(String name) {
        Matcher copy = COPY_NAME.matcher(name);
        return copy.matches() && ALL.containsKey(copy.group(1)) ? copy.group(1) : null;
    }

    /** Everything static is one flat color, evenly lit, without plants; anything that moves keeps its texture. */
    static Profile quake(boolean white) {
        int block = white ? 0xFFFFFFFF : 0xFF141414;
        int fluid = white ? 0xFFD0D0D0 : 0xFF0A0A0A;
        int sky = white ? 0xFFFFFFFF : 0xFF000000;
        // Signs, banners and maps are toned, not lost: their text and patterns stay readable on them.
        int decoration = white ? 0xFFD4D4D4 : 0xFF6A6A6A;
        Map<Category, CategorySettings> c = new EnumMap<Category, CategorySettings>(Category.class);
        // Solid leaves hide the darker back faces behind their holes.
        Rule solidLeaves = new Rule("Leaves", Collections.singletonList("*leaves*"),
                Appearance.ORIGINAL.withAlpha(Appearance.Alpha.OPAQUE), EnumSet.of(Appearance.Field.ALPHA));
        c.put(Category.BLOCKS, new CategorySettings(Appearance.solid(block), true, Collections.singletonList(solidLeaves)));
        c.put(Category.BLOCK_ENTITIES, flat(block, false));
        c.put(Category.DECORATIONS, flat(decoration, false));
        c.put(Category.FLUIDS, flat(fluid, true));
        c.put(Category.SKY, flat(sky, false));
        c.put(Category.CLOUDS, hidden());
        c.put(Category.WEATHER, hidden());
        // Shading stays on: with everything one color, it's what keeps block shapes readable.
        Set<Toggle> on = Profile.defaultToggles();
        on.add(Toggle.FULLBRIGHT);
        on.remove(Toggle.FOLIAGE);
        return new Profile(white ? "quake-white" : "quake-black", c, on);
    }

    /** Each block becomes its own average color: detail gone, still readable. */
    static Profile minimal() {
        Map<Category, CategorySettings> c = new EnumMap<Category, CategorySettings>(Category.class);
        CategorySettings avg = plain(Appearance.of(Appearance.Mode.AVERAGE), false);
        c.put(Category.BLOCKS, avg);
        c.put(Category.BLOCK_ENTITIES, avg);
        c.put(Category.DECORATIONS, avg);
        c.put(Category.FLUIDS, avg);
        c.put(Category.CLOUDS, hidden());
        return new Profile("minimal", c, Profile.defaultToggles());
    }

    /** A soft world where each kind of block has its own pastel color that drifts slowly and mobs and players keep their textures. */
    static Profile pastel() {
        Map<Category, CategorySettings> c = new EnumMap<Category, CategorySettings>(Category.class);
        // Half-strength Chroma keeps the colors soft, and one turn takes about 13 s.
        Chroma pastel = new Chroma(55, 54, Chroma.DEFAULT_SATURATION, Chroma.DEFAULT_BRIGHTNESS);
        Appearance blocks = recolor(0xFFF1E6F6, 60, 0, 35).withEffects(30, 0, pastel);
        Rule solidLeaves = new Rule("Leaves", Collections.singletonList("*leaves*"),
                blocks.withAlpha(Appearance.Alpha.OPAQUE), EnumSet.of(Appearance.Field.ALPHA));
        c.put(Category.BLOCKS, new CategorySettings(blocks, true, Collections.singletonList(solidLeaves)));
        // Only the 1.21 versions keep the chests in an atlas that the GPU pass can move, so the block entities get no Chroma.
        c.put(Category.BLOCK_ENTITIES, plain(blocks.withEffects(0, 0, Chroma.OFF), false));
        c.put(Category.DECORATIONS, plain(recolor(0xFFE8DCEF, 85, 40, 30), false));
        c.put(Category.FLUIDS, plain(recolor(0xFFA6D8EE, 70, 0, 0), true));
        c.put(Category.SKY, flat(0xFFF9D4E6, false));
        Set<Toggle> on = Profile.defaultToggles();
        on.add(Toggle.FULLBRIGHT);
        return new Profile("pastel", c, on);
    }

    /** The white world of quake-white with a rainbow that runs fast along the edges of the blocks, under the Dusk sky. */
    static Profile prismatic() {
        Profile white = quake(true);
        CategorySettings blocks = white.get(Category.BLOCKS);
        Chroma edges = new Chroma(47, Chroma.MAX_SPEED, 59, Chroma.DEFAULT_BRIGHTNESS, true);
        return white.renamed("prismatic")
                .with(Category.BLOCKS, blocks.withAppearance(blocks.appearance().withEffects(0, 0, edges)))
                .with(Category.SKY, plain(Appearance.of(Appearance.Mode.LAYERS), false).withSky(SkyPresets.DUSK));
    }

    private static Profile theme(String name) {
        try {
            return ConfigCodec.decodeProfileFile(ModFiles.read("profiles/" + name + ".json"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A Recolor look that keeps the alpha, with no effects. */
    private static Appearance recolor(int color, int detail, int keepColors, int keepLight) {
        return Appearance.of(Appearance.Mode.RECOLOR).withColor(color).withRecolor(detail, keepColors, keepLight);
    }

    /** A category with one look and no groups. */
    private static CategorySettings plain(Appearance look, boolean removeTint) {
        return new CategorySettings(look, removeTint, Collections.<Rule>emptyList());
    }

    private static CategorySettings flat(int color, boolean removeTint) {
        return plain(Appearance.solid(color), removeTint);
    }

    private static CategorySettings hidden() {
        return plain(Appearance.of(Appearance.Mode.HIDDEN), false);
    }
}
