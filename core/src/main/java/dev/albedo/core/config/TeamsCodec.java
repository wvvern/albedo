package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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
    private static final List<String> COLORS = JsonFields.keys(Arrays.asList(TeamColor.values()));

    private TeamsCodec() {}

    static Teams decode(String where, Object json) {
        Map<String, Object> m = JsonFields.object(json, where, KEYS);
        Appearance look = ConfigCodec.decodeAppearance(Category.PLAYERS, where, m, Teams.DEFAULT_LOOK);
        if (!Teams.MODES.contains(look.mode())) {
            throw new IllegalArgumentException(where + ": 'mode': use one of " + JsonFields.keys(Teams.MODES));
        }
        Map<TeamColor, Integer> colors = new EnumMap<TeamColor, Integer>(TeamColor.class);
        if (m.containsKey("colors")) {
            String at = where + ".colors";
            Map<String, Object> written = JsonFields.object(m.get("colors"), at, COLORS);
            // The textures of players have no partly transparent pixels, so the alpha of a color has no meaning.
            for (TeamColor t : TeamColor.values()) {
                if (written.containsKey(t.key())) colors.put(t, 0xFF000000 | JsonFields.color(written, t.key(), at + "." + t.key()));
            }
        }
        return new Teams(m.containsKey("on") && JsonFields.bool(m, "on", where + ".on"), look,
                JsonFields.choice(m, "who", Teams.Who.ALL, where + ".who"),
                set(m, "parts", Teams.Part.class, EnumSet.allOf(Teams.Part.class), where),
                set(m, "skip", TeamColor.class, EnumSet.noneOf(TeamColor.class), where), colors);
    }

    private static <E extends Enum<E> & FileKey> Set<E> set(Map<String, Object> m, String key, Class<E> type, Set<E> def, String where) {
        if (!m.containsKey(key)) return def;
        Object list = m.get(key);
        Set<E> out = EnumSet.noneOf(type);
        for (E e : type.getEnumConstants()) if (list instanceof List && ((List<?>) list).contains(e.key())) out.add(e);
        // A wrong or repeated name leaves fewer values than the list has.
        if (!(list instanceof List) || ((List<?>) list).size() != out.size()) {
            throw new IllegalArgumentException(where + "." + key + ": use a list of " + JsonFields.keys(Arrays.asList(type.getEnumConstants())));
        }
        return out;
    }

    static Map<String, Object> encode(Teams t) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (t.isOn()) m.put("on", true);
        ConfigCodec.encodeAppearance(m, t.look(), Teams.DEFAULT_LOOK);
        if (t.who() != Teams.Who.ALL) m.put("who", t.who().key());
        List<Teams.Part> parts = new ArrayList<Teams.Part>(Arrays.asList(Teams.Part.values()));
        if (parts.removeIf(p -> !t.has(p))) m.put("parts", keys(parts));
        List<TeamColor> skip = new ArrayList<TeamColor>(Arrays.asList(TeamColor.values()));
        skip.removeIf(t::has);
        if (!skip.isEmpty()) m.put("skip", keys(skip));
        Map<String, Object> colors = new LinkedHashMap<String, Object>();
        for (TeamColor c : TeamColor.values()) if (t.color(c) != c.argb) colors.put(c.key(), Colors.format(t.color(c)));
        if (!colors.isEmpty()) m.put("colors", colors);
        return m;
    }

    private static List<Object> keys(Collection<? extends FileKey> values) {
        return new ArrayList<Object>(JsonFields.keys(values));
    }
}
