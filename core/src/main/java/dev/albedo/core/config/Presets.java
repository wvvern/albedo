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

public final class Presets {
    static final List<String> THEMES = Collections.unmodifiableList(Arrays.asList("blue-hour", "bedwars", "woodblock", "october", "totality"));
    private static final Pattern COPY_NAME = Pattern.compile("(.+)-custom(-[0-9]+)?");
    private static final Map<String, Profile> ALL;

    static {
        Map<String, Profile> m = new LinkedHashMap<String, Profile>();
        for (Profile p : new Profile[]{quake(true), quake(false), minimal(), pastel(), prismatic()}) m.put(p.name(), p.withBase(p.name()));
        for (String name : THEMES) m.put(name, theme(name).withBase(name));
        ALL = Collections.unmodifiableMap(m);
    }

    private Presets() {}

    public static Map<String, Profile> all() {
        return ALL;
    }

    public static Profile baseOf(Profile p) {
        if (p.base() != null) return ALL.get(p.base());
        Matcher copy = COPY_NAME.matcher(p.name());
        return copy.matches() ? ALL.get(copy.group(1)) : null;
    }

    static Profile quake(boolean white) {
        int block = white ? 0xFFFFFFFF : 0xFF141414;
        int fluid = white ? 0xFFD0D0D0 : 0xFF0A0A0A;
        int sky = white ? 0xFFFFFFFF : 0xFF000000;
        // Signs, banners and maps are toned, not lost: their text and patterns stay readable on them.
        int decoration = white ? 0xFFD4D4D4 : 0xFF6A6A6A;
        Map<Category, CategorySettings> c = new EnumMap<Category, CategorySettings>(Category.class);
        // Solid leaves hide the darker back faces behind their holes.
        Rule solidLeaves = new Rule(white ? "Solid leaves (Quake White)" : "Solid leaves (Quake Black)",
                Collections.singletonList("*leaves*"), Appearance.ORIGINAL.withAlpha(Appearance.Alpha.OPAQUE),
                EnumSet.of(Appearance.Field.ALPHA));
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

    static Profile pastel() {
        Map<Category, CategorySettings> c = new EnumMap<Category, CategorySettings>(Category.class);
        // Half-strength Chroma keeps the colors soft, and one turn takes about 13 s.
        Chroma pastel = new Chroma(55, 54, Chroma.DEFAULT_SATURATION, Chroma.DEFAULT_BRIGHTNESS);
        Appearance blocks = recolor(0xFFF1E6F6, 60, 0, 35).withEffects(30, 0, pastel);
        Rule solidLeaves = new Rule("Solid leaves (Pastel)", Collections.singletonList("*leaves*"),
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

    static Profile prismatic() {
        Profile white = quake(true);
        CategorySettings blocks = white.get(Category.BLOCKS);
        blocks = blocks.withRule(0, blocks.rules().get(0).withName("Solid leaves (Prismatic)"));
        Chroma edges = new Chroma(47, Chroma.MAX_SPEED, 59, Chroma.DEFAULT_BRIGHTNESS, true);
        return white.renamed("prismatic")
                .with(Category.BLOCKS, blocks.withAppearance(blocks.appearance().withEffects(0, 0, edges)))
                .with(Category.SKY, plain(Appearance.of(Appearance.Mode.LAYERS), false).withSky(SkyPresets.METEORS));
    }

    private static Profile theme(String name) {
        try {
            return ConfigCodec.decodeProfileFile(ModFiles.read("profiles/" + name + ".json"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Appearance recolor(int color, int detail, int keepColors, int keepLight) {
        return Appearance.of(Appearance.Mode.RECOLOR).withColor(color).withRecolor(detail, keepColors, keepLight);
    }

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
