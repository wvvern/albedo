package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** {@link Teams} as the {@code teams} object of the players category, without the keys at their defaults. */
final class TeamsCodec {
    static final String KEY = "teams";
    private static final List<String> KEYS = Arrays.asList("on", "mode", "detail", "keepColors", "keepLight", "who", "parts", "skip", "colors");
    private static final List<String> COLORS = Fields.keys(Arrays.asList(TeamColor.values()));

    private TeamsCodec() {}

    /** @param f the {@code teams} object, or null for none */
    static Teams decode(Fields f) {
        if (f == null) return Teams.OFF;
        f.only(KEYS);
        Appearance look = ConfigCodec.decodeAppearance(Category.PLAYERS, f, Teams.DEFAULT_LOOK, Teams.MODES);
        Map<TeamColor, Integer> colors = new EnumMap<TeamColor, Integer>(TeamColor.class);
        Fields written = f.object("colors");
        if (written != null) {
            written.only(COLORS);
            // The textures of players have no partly transparent pixels, so the alpha of a color has no meaning.
            for (TeamColor t : TeamColor.values()) if (written.has(t.key())) colors.put(t, 0xFF000000 | written.color(t.key(), t.argb));
        }
        return new Teams(f.bool("on", false), look, f.choice("who", Teams.Who.ALL),
                set(f, "parts", Teams.Part.class, EnumSet.allOf(Teams.Part.class)),
                set(f, "skip", TeamColor.class, EnumSet.noneOf(TeamColor.class)), colors);
    }

    /** The values that the list names, without a name that is not understood. */
    private static <E extends Enum<E> & FileKey> Set<E> set(Fields f, String key, Class<E> type, Set<E> def) {
        if (!f.has(key)) return def;
        Object list = f.get(key);
        Set<E> out = EnumSet.noneOf(type);
        for (E e : type.getEnumConstants()) if (list instanceof List && ((List<?>) list).contains(e.key())) out.add(e);
        // A wrong or repeated name leaves fewer values than the list has.
        if (!(list instanceof List) || ((List<?>) list).size() != out.size()) {
            f.refuse(key, "use a list of " + Fields.keys(Arrays.asList(type.getEnumConstants())));
        }
        return list instanceof List ? out : def;
    }

    static Map<String, Object> encode(Teams t) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (t.isOn()) m.put("on", true);
        ConfigCodec.encodeAppearance(m, t.look(), Teams.DEFAULT_LOOK);
        if (t.who() != Teams.Who.ALL) m.put("who", t.who().key());
        List<Teams.Part> parts = new ArrayList<Teams.Part>(Arrays.asList(Teams.Part.values()));
        if (parts.removeIf(p -> !t.has(p))) m.put("parts", Fields.keys(parts));
        List<TeamColor> skip = new ArrayList<TeamColor>(Arrays.asList(TeamColor.values()));
        skip.removeIf(t::has);
        if (!skip.isEmpty()) m.put("skip", Fields.keys(skip));
        Map<String, Object> colors = new LinkedHashMap<String, Object>();
        for (TeamColor c : TeamColor.values()) if (t.color(c) != c.argb) colors.put(c.key(), Colors.format(t.color(c)));
        if (!colors.isEmpty()) m.put("colors", colors);
        return m;
    }
}
