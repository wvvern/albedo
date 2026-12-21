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

final class TeamsCodec {
    static final String KEY = "teams";
    private static final List<String> KEYS = Arrays.asList("on", "mode", "detail", "keepColors", "keepLight", "who", "parts", "skip", "colors");
    private static final List<String> COLORS = Fields.keys(Arrays.asList(TeamColor.values()));

    private TeamsCodec() {}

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

    private static <E extends Enum<E> & FileKey> Set<E> set(Fields f, String key, Class<E> type, Set<E> def) {
        Object raw = f.get(key);
        if (raw == null) return def;
        Set<E> out = null;
        if (raw instanceof List) {
            List<?> list = (List<?>) raw;
            out = EnumSet.noneOf(type);
            for (E e : type.getEnumConstants()) if (list.contains(e.key())) out.add(e);
            if (list.size() == out.size()) return out;
        }
        // Not a list, or a wrong or repeated name left fewer values than the list has.
        f.refuse(key, "use a list of " + Fields.keys(Arrays.asList(type.getEnumConstants())));
        return out != null ? out : def;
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
