package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.Glob;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Converts {@link Config} to and from JSON such as the example below, where a setting that this version does not
 * understand is reported, so that a typo is found, and goes back into the file, so that a newer version still has it
 * ({@link Kept}), and where the encoder leaves out each key at its default or without meaning, so that an older version
 * of the mod can still read the file:
 * <pre>
 * {
 *   "enabled": true,
 *   "activeProfile": "my-profile",
 *   "keys": { "toggle": "F6", "cycleProfile": "F7", "settings": "F9" },
 *   "servers": { "play.example.com": "quake-black", "example.org": false },
 *   "profiles": {
 *     "my-profile": {
 *       "fullbright": true, "shading": true, "foliage": false,
 *       "blocks": { "mode": "solid", "color": "#FFFFFF", "removeTint": true,
 *                   "groups": [ { "name": "Ground", "match": ["dirt", "grass_block*", "gravel"], "color": "#7A5C3A" } ] },
 *       "sky":    { "mode": "solid", "color": "#FFFFFF" }
 *     }
 *   }
 * }
 * </pre>
 */
public final class ConfigCodec {
    /**
     * The number of this format at the root of the file, which is left out as long as it is 1, because version 1.0.1 of
     * the mod rejects each key that it does not know. A higher number is of a newer version of the mod.
     */
    static final int FORMAT = 1;
    static final String FORMAT_KEY = "format";
    private static final String BASE_KEY = "base";
    private static final String SKY_KEY = Category.SKY.key();
    private static final List<String> RECOLOR_KEYS = Arrays.asList("detail", "keepColors", "keepLight");
    private static final List<String> CHROMA_KEYS = Arrays.asList("chromaSpeed", "chromaSaturation", "chromaBrightness", "chromaEdge");
    private static final Map<String, Appearance.Field> FIELD_KEYS = fieldKeys();
    private static final List<String> LOOK_KEYS = Collections.unmodifiableList(new ArrayList<String>(FIELD_KEYS.keySet()));
    private static final List<String> ROOT_KEYS = Arrays.asList("enabled", "activeProfile", "keys", "servers", "profiles", FORMAT_KEY);
    private static final List<String> PROFILE_KEYS = profileKeys();
    private static final String TOGGLE_KEY = "toggle", CYCLE_KEY = "cycleProfile", MENU_KEY = "settings";
    private static final List<String> KEY_KEYS = Arrays.asList(TOGGLE_KEY, CYCLE_KEY, MENU_KEY);
    private static final List<String> CATEGORY_KEYS = plus(LOOK_KEYS, "removeTint", "onlyGroups", "groups");
    private static final List<String> SKY_CATEGORY_KEYS = plus(plus(CATEGORY_KEYS, SkyCodec.KEYS.toArray(new String[0])),
            SkyCodec.OWN, SkyCodec.OWN_AT);
    private static final List<String> PARTICLE_CATEGORY_KEYS = plus(CATEGORY_KEYS, "itemBits");
    private static final List<String> PLAYER_CATEGORY_KEYS = plus(CATEGORY_KEYS, TeamsCodec.KEY);
    private static final List<String> GROUP_KEYS = plus(LOOK_KEYS, "name", "match");
    private static final String PROFILE_FILE = "albedoProfile";
    private static final int PROFILE_FILE_VERSION = 1;
    private static final List<String> PROFILE_FILE_KEYS = Arrays.asList(PROFILE_FILE, "name", "profile");

    private ConfigCodec() {}

    private static Map<String, Appearance.Field> fieldKeys() {
        Map<String, Appearance.Field> out = new LinkedHashMap<String, Appearance.Field>();
        for (Appearance.Field f : Appearance.Field.values()) out.put(f.key, f);
        for (String key : CHROMA_KEYS) out.put(key, Appearance.Field.CHROMA);
        return Collections.unmodifiableMap(out);
    }

    private static List<String> profileKeys() {
        List<String> out = new ArrayList<String>();
        out.add(BASE_KEY);
        for (Toggle t : Toggle.values()) out.add(t.key);
        out.addAll(Fields.keys(Arrays.asList(Category.values())));
        return Collections.unmodifiableList(out);
    }

    public static String encodeProfileFile(Profile p) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put(PROFILE_FILE, PROFILE_FILE_VERSION);
        root.put("name", p.name());
        root.put("profile", encodeProfile(p));
        return Json.write(root);
    }

    /** Reads a profile file and throws at the first problem, for a file that must have none. */
    public static Profile decodeProfileFile(String json) {
        return decodeProfileFile(json, ConfigCodec::fail);
    }

    /** @param report gets each setting that this version does not understand, which the profile keeps */
    public static Profile decodeProfileFile(String json, Consumer<String> report) {
        // The config file has a profile one level deeper than its own file.
        Object parsed = Json.parse(json, 1);
        if (!(parsed instanceof Map) || !asMap(parsed).containsKey(PROFILE_FILE)) {
            throw new IllegalArgumentException("this is not an Albedo profile (no \"" + PROFILE_FILE + "\" key)");
        }
        Fields root = new Fields("", asMap(parsed), report);
        root.only(PROFILE_FILE_KEYS);
        Object version = root.get(PROFILE_FILE);
        if (!(version instanceof Number) || ((Number) version).doubleValue() < PROFILE_FILE_VERSION) {
            throw new IllegalArgumentException("profile file version " + version + " is not supported. Use version "
                    + PROFILE_FILE_VERSION);
        }
        if (((Number) version).doubleValue() > PROFILE_FILE_VERSION) report.accept(newer(PROFILE_FILE, version));
        String name = Config.normalizeName(root.string("name", ""));
        if (name.isEmpty()) throw new IllegalArgumentException("the profile file has no \"name\"");
        Object profile = root.get("profile");
        if (profile != null && !(profile instanceof Map)) throw new IllegalArgumentException("profile: use a JSON object");
        return decodeProfile(name, new Fields(name, profile == null ? Collections.<String, Object>emptyMap() : asMap(profile), report));
    }

    private static String newer(String key, Object number) {
        return key + ": " + number + " is the number of a newer version of the mod";
    }

    private static void fail(String problem) {
        throw new IllegalArgumentException(problem);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object object) {
        return (Map<String, Object>) object;
    }

    /** Reads a config and throws at the first problem, for a file that must have none. */
    public static Config decode(String json) {
        return decode(json, ConfigCodec::fail);
    }

    /**
     * Reads a config, where only text that is not JSON is an error.
     *
     * @param report gets each setting that this version does not understand, which the config keeps for {@link #encode}
     */
    public static Config decode(String json, Consumer<String> report) {
        Object parsed = Json.parse(json);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("root: use a JSON object");
        // The conversion of a file with an older format goes here, before the first value is read.
        Fields root = new Fields("", asMap(parsed), report);
        root.only(ROOT_KEYS);
        if (root.number(FORMAT_KEY, FORMAT, Integer.MAX_VALUE, FORMAT) > FORMAT) {
            Object number = root.get(FORMAT_KEY);
            root.keepWith(FORMAT_KEY, FORMAT_KEY, null);
            report.accept(newer(FORMAT_KEY, (int) ((Number) number).doubleValue()));
        }
        Fields keys = root.object("keys");
        if (keys != null) keys.only(KEY_KEYS);
        Config.KeyBinds binds = Config.KeyBinds.DEFAULT;
        if (keys != null) {
            binds = new Config.KeyBinds(keys.string(TOGGLE_KEY, binds.toggle), keys.string(CYCLE_KEY, binds.cycleProfile),
                    keys.string(MENU_KEY, binds.settings));
        }

        Map<String, Profile> profiles = new LinkedHashMap<String, Profile>();
        Fields rawProfiles = root.object("profiles");
        if (rawProfiles != null) {
            for (String name : rawProfiles.keys()) {
                Object p = rawProfiles.get(name);
                if (p instanceof Map) profiles.put(name, decodeProfile(name, new Fields(name, asMap(p), report)));
                else rawProfiles.refuse(name, "use a JSON object");
            }
        }
        Set<String> profileNames = new LinkedHashSet<String>(Presets.all().keySet());
        profileNames.addAll(profiles.keySet());
        Map<String, ServerRule> servers = new LinkedHashMap<String, ServerRule>();
        Fields rawServers = root.object("servers");
        if (rawServers != null) for (String server : rawServers.keys()) decodeServer(servers, rawServers, server, profileNames);
        String active = root.string("activeProfile", "");
        if (!active.isEmpty() && !profileNames.contains(active)) root.refuse("activeProfile", "use one of " + profileNames);
        Config c = new Config(root.bool("enabled", true), active, binds, profiles, servers.values());
        return c.withKept(c.profiles(), root.kept(encodeRoot(c)));
    }

    private static void decodeServer(Map<String, ServerRule> out, Fields servers, String server, Set<String> profiles) {
        Object value = servers.get(server);
        String host = ServerRule.host(server);
        if (host.isEmpty()) {
            servers.refuse(server, "the server name is empty");
        } else if (out.containsKey(host) || !server.equals(host) && servers.keys().contains(host)) {
            servers.keepWith(host, server, "the same server as '" + host + "' in another line");
        } else if (Boolean.FALSE.equals(value)) {
            out.put(host, new ServerRule(server, null));
        } else if (value instanceof String && profiles.contains(value)) {
            out.put(host, new ServerRule(server, (String) value));
        } else {
            servers.refuse(server, "set a profile name (" + profiles + ") or false");
        }
    }

    private static Profile decodeProfile(String name, Fields f) {
        Map<Category, CategorySettings> cats = new EnumMap<Category, CategorySettings>(Category.class);
        Set<Category> keeping = EnumSet.noneOf(Category.class);
        for (String key : f.keys()) {
            if (key.equals(BASE_KEY) || Toggle.byKey(key) != null) continue;
            Category c = Category.byKey(key);
            // Of "Blocks" and "blocks", the spelling of the encoder counts.
            if (c != null && !key.equals(c.key()) && f.keys().contains(c.key())) c = null;
            if (c == null) f.unknown(key, PROFILE_KEYS);
            Fields settings = c == null ? null : f.object(key, c.key());
            if (settings == null) continue;
            cats.put(c, decodeCategory(c, settings));
            if (!settings.keepsNothing()) keeping.add(c);
        }
        Set<Toggle> on = EnumSet.noneOf(Toggle.class);
        for (Toggle t : Toggle.values()) if (f.bool(t.key, t.defaultOn)) on.add(t);
        String base = f.string(BASE_KEY, "");
        Profile p = new Profile(name, cats, on).withBase(base.isEmpty() ? null : base);
        return p.withKept(f.kept(encodeSettings(p, keeping)));
    }

    private static List<String> categoryKeys(Category c) {
        switch (c) {
            case SKY: return SKY_CATEGORY_KEYS;
            case PARTICLES: return PARTICLE_CATEGORY_KEYS;
            case PLAYERS: return PLAYER_CATEGORY_KEYS;
            default: return CATEGORY_KEYS;
        }
    }

    private static CategorySettings decodeCategory(Category category, Fields f) {
        f.only(categoryKeys(category));
        Appearance appearance = decodeAppearance(category, f, Appearance.ORIGINAL, category.supportedModes());
        boolean onlyGroups = f.bool("onlyGroups", false);
        List<Fields> groups = f.list("groups");
        List<Rule> rules = new ArrayList<Rule>();
        for (Fields g : groups) rules.add(decodeGroup(category, g, appearance, onlyGroups));
        SkyDesign sky = category == Category.SKY ? SkyCodec.decode(f, appearance.mode() == Appearance.Mode.LAYERS) : SkyDesign.NONE;
        CategorySettings cs = new CategorySettings(appearance, f.bool("removeTint", false), onlyGroups, rules, sky)
                .withItemBits(f.bool("itemBits", false))
                .withTeams(TeamsCodec.decode(f.object(TeamsCodec.KEY)))
                .withOwnSkies(category == Category.SKY ? SkyCodec.decodeOwn(f) : OwnSkies.NONE);
        boolean keeps = !f.keepsNothing();
        for (Fields g : groups) keeps |= !g.keepsNothing();
        if (!keeps) return cs;
        Appearance written = writtenLook(cs, true);
        for (int i = 0; i < rules.size(); i++) {
            Fields g = groups.get(i);
            rules.set(i, rules.get(i).withKept(g.kept(encodeGroup(rules.get(i), written, true, !g.keepsNothing()))));
        }
        return cs.withRules(rules);
    }

    private static Rule decodeGroup(Category category, Fields f, Appearance categoryLook, boolean onlyGroups) {
        f.only(GROUP_KEYS);
        Object match = f.get("match");
        List<String> patterns = new ArrayList<String>();
        if (match instanceof String) patterns.add((String) match);
        else if (match instanceof List) for (Object p : (List<?>) match) if (p instanceof String) patterns.add((String) p);
        if (!(match instanceof String) && (!(match instanceof List) || patterns.size() != ((List<?>) match).size())) {
            f.refuse("match", "set it to \"pattern\" or [\"p1\", \"p2\"]");
        }
        for (String p : new ArrayList<String>(patterns)) {
            String problem = Glob.problem(p);
            if (problem == null) continue;
            f.refuse("match", "\"" + p + "\" is not a valid pattern: " + problem);
            patterns.remove(p);
        }
        Appearance look = decodeAppearance(category, f, categoryLook, category.supportedModes());
        EnumSet<Appearance.Field> own = EnumSet.noneOf(Appearance.Field.class);
        boolean refused = false;
        for (Map.Entry<String, Appearance.Field> e : FIELD_KEYS.entrySet()) {
            if (f.has(e.getKey())) own.add(e.getValue());
            refused |= f.refused(e.getKey());
        }
        // Chroma options left in a group whose Chroma is off are ignored, so they do not make Chroma its own field.
        if (!f.has(Appearance.Field.CHROMA.key) && !look.chroma().isOn()) own.remove(Appearance.Field.CHROMA);
        // No look fields means "the category's look": a live link under "only groups" or in place of a look that is not understood,
        // a plain copy otherwise.
        if (own.isEmpty() && !onlyGroups && !refused) own = EnumSet.allOf(Appearance.Field.class);
        return new Rule(f.string("name", ""), patterns, look, own);
    }

    /** @param parent the look that gives each value that is missing or not understood */
    static Appearance decodeAppearance(Category category, Fields f, Appearance parent, List<Appearance.Mode> modes) {
        if (!category.supportedModes().contains(Appearance.Mode.RECOLOR)) {
            refuse(f, RECOLOR_KEYS, "has no meaning here, because this category has no recolor style");
            refuse(f, CHROMA_KEYS, "has no meaning here, because this category has no recolor style");
            refuse(f, Collections.singletonList("chroma"), "has no meaning here, because this category has no recolor style");
        }
        if (!category.hasBevel()) refuse(f, Collections.singletonList("bevel"), "works only on blocks and fluids");
        if (!category.hasOutline()) refuse(f, Arrays.asList("outline", "chromaEdge"), "works only on blocks, fluids, items and signs");
        // Mobs and players cannot have Chroma; older files can, so drop it.
        Chroma chroma = category.hasChroma() ? decodeChroma(f, parent.chroma()) : Chroma.OFF;
        return new Appearance(f.choice("mode", parent.mode(), modes), f.color("color", parent.color()), f.choice("alpha", parent.alpha()),
                percent(f, "detail", parent.detail()), percent(f, "keepColors", parent.keepColors()),
                percent(f, "keepLight", parent.keepLight()), percent(f, "bevel", parent.bevel()),
                percent(f, "outline", parent.outline()), chroma);
    }

    private static void refuse(Fields f, List<String> keys, String problem) {
        for (String key : keys) if (f.has(key)) f.refuse(key, problem);
    }

    private static Chroma decodeChroma(Fields f, Chroma parent) {
        Chroma out = parent.withStrength(percent(f, "chroma", parent.strength()));
        // Options of a strength that is not understood can mean something else.
        if (f.refused("chroma")) for (String key : CHROMA_KEYS) f.keepWith("chroma", key, null);
        if (f.refused("chroma")) return out;
        return out.withOptions(percent(f, "chromaSpeed", parent.speed()), percent(f, "chromaSaturation", parent.saturation()),
                percent(f, "chromaBrightness", parent.brightness())).withEdge(f.bool("chromaEdge", parent.edge()));
    }

    private static int percent(Fields f, String key, int def) {
        return f.number(key, 0, 100, def);
    }

    /** The JSON of {@code config}, with all that {@link #decode(String, Consumer)} did not understand and the player did not change. */
    public static String encode(Config config) {
        Map<String, Object> root = encodeRoot(config);
        config.kept().addTo(root);
        return Json.write(root);
    }

    private static Map<String, Object> encodeRoot(Config config) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("enabled", config.enabled());
        root.put("activeProfile", config.activeProfileName());
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put(TOGGLE_KEY, config.keys().toggle);
        keys.put(CYCLE_KEY, config.keys().cycleProfile);
        keys.put(MENU_KEY, config.keys().settings);
        root.put("keys", keys);
        if (!config.servers().isEmpty()) {
            Map<String, Object> servers = new LinkedHashMap<String, Object>();
            for (ServerRule r : config.servers().values()) servers.put(r.server(), r.profile() == null ? (Object) false : r.profile());
            root.put("servers", servers);
        }
        Map<String, Object> profiles = new LinkedHashMap<String, Object>();
        for (Profile p : config.userProfiles().values()) profiles.put(p.name(), encodeProfile(p));
        root.put("profiles", profiles);
        return root;
    }

    private static Map<String, Object> encodeProfile(Profile p) {
        Map<String, Object> out = encodeSettings(p);
        Kept kept = p.kept(), sky = kept.in(SKY_KEY);
        if (p.get(Category.SKY).appearance().mode() != Appearance.Mode.LAYERS) {
            kept = kept.with(SKY_KEY, sky.without(SkyCodec.KEYS));
        } else if (!sky.in(SkyCodec.TURNING).isEmpty()) {
            // A turning object without values means a still sky, so the default one is written out around what it keeps.
            Map<String, Object> settings = Kept.child(out, SKY_KEY);
            if (!settings.containsKey(SkyCodec.TURNING)) settings.put(SkyCodec.TURNING, SkyCodec.encode(p.get(Category.SKY).sky().turning()));
        }
        kept.addTo(out);
        return out;
    }

    private static Map<String, Object> encodeSettings(Profile p) {
        Set<Category> keeping = EnumSet.noneOf(Category.class);
        for (Category c : p.configured().keySet()) if (!p.kept().in(c.key()).isEmpty()) keeping.add(c);
        return encodeSettings(p, keeping);
    }

    /** @param keeping the categories that keep something, where each value is written because an unknown one can need it */
    private static Map<String, Object> encodeSettings(Profile p, Set<Category> keeping) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (p.base() != null && !Config.isBuiltIn(p.name())) out.put(BASE_KEY, p.base());
        for (Toggle t : Toggle.values()) if (p.is(t) != t.defaultOn) out.put(t.key, p.is(t));
        for (Map.Entry<Category, CategorySettings> e : p.configured().entrySet()) {
            CategorySettings cs = e.getValue();
            boolean layers = cs.appearance().mode() == Appearance.Mode.LAYERS;
            if (!layers && cs.withSky(SkyDesign.NONE).equals(CategorySettings.UNTOUCHED)) continue;
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            boolean all = keeping.contains(e.getKey()) || groupsKeep(cs);
            Appearance written = writtenLook(cs, all);
            encodeAppearance(m, written, Appearance.ORIGINAL);
            if (layers) SkyCodec.encode(m, cs.sky());
            SkyCodec.encode(m, cs.ownSkies());
            if (cs.removeTint()) m.put("removeTint", true);
            if (cs.onlyGroups()) m.put("onlyGroups", true);
            if (cs.itemBits()) m.put("itemBits", true);
            if (!cs.teams().equals(Teams.OFF)) m.put(TeamsCodec.KEY, TeamsCodec.encode(cs.teams()));
            if (!cs.rules().isEmpty()) {
                List<Object> rules = new ArrayList<Object>();
                for (Rule r : cs.rules()) {
                    Map<String, Object> group = encodeGroup(r, written, all || uses(cs, Appearance::hasEffects), !r.kept().isEmpty());
                    r.kept().addTo(group);
                    // No look field means "the category's look", so an own look equal to it is written out.
                    if (!r.usesGlobalLook() && Collections.disjoint(group.keySet(), LOOK_KEYS)) {
                        group.put(Appearance.Field.MODE.key, cs.lookOf(r).mode().key());
                    }
                    rules.add(group);
                }
                m.put("groups", rules);
            }
            out.put(e.getKey().key(), m);
        }
        return out;
    }

    private static boolean groupsKeep(CategorySettings cs) {
        for (Rule r : cs.rules()) if (!r.kept().isEmpty()) return true;
        return false;
    }

    /** The look of a category as the file has it, without the values that no look uses, or with {@code all} values. */
    private static Appearance writtenLook(CategorySettings cs, boolean all) {
        return unused(cs.appearance(), Appearance.ORIGINAL, all || uses(cs, a -> a.mode() == Appearance.Mode.RECOLOR),
                all || uses(cs, Appearance::hasEffects));
    }

    private static Map<String, Object> encodeGroup(Rule r, Appearance written, boolean effects, boolean keeps) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (!r.name().isEmpty()) m.put("name", r.name());
        List<String> pats = r.patterns();
        m.put("match", pats.size() == 1 ? (Object) pats.get(0) : new ArrayList<Object>(pats));
        if (!r.usesGlobalLook()) {
            Appearance look = r.lookIn(written);
            // A group without effects still writes the 0 that turns off an effect of its category.
            encodeAppearance(m, unused(look, written, keeps || look.mode() == Appearance.Mode.RECOLOR, effects), written);
        }
        return m;
    }

    /** {@code config} after a save: it forgets the kept value of each setting that the player changed. */
    public static Config settled(Config config) {
        Map<String, Profile> profiles = new LinkedHashMap<String, Profile>(config.profiles());
        for (Profile p : config.userProfiles().values()) profiles.put(p.name(), settled(p));
        return config.withKept(profiles, config.kept().after(encodeRoot(config)));
    }

    private static Profile settled(Profile p) {
        Profile out = p;
        for (Map.Entry<Category, CategorySettings> e : p.configured().entrySet()) {
            CategorySettings cs = e.getValue();
            if (groupsKeep(cs)) {
                List<Rule> rules = new ArrayList<Rule>();
                Appearance written = writtenLook(cs, true);
                for (Rule r : cs.rules()) rules.add(r.withKept(r.kept().after(encodeGroup(r, written, true, !r.kept().isEmpty()))));
                cs = cs.withRules(rules);
            }
            out = out.with(e.getKey(), cs.withSky(SkyCodec.settled(cs.sky())));
        }
        return out.withKept(p.kept().after(encodeSettings(p)));
    }

    static void encodeAppearance(Map<String, Object> m, Appearance a, Appearance base) {
        if (a.mode() != base.mode()) m.put("mode", a.mode().key());
        if (a.color() != base.color()) m.put("color", Colors.format(a.color()));
        if (a.alpha() != base.alpha()) m.put("alpha", a.alpha().key());
        if (a.detail() != base.detail()) m.put("detail", a.detail());
        if (a.keepColors() != base.keepColors()) m.put("keepColors", a.keepColors());
        if (a.keepLight() != base.keepLight()) m.put("keepLight", a.keepLight());
        if (a.bevel() != base.bevel()) m.put("bevel", a.bevel());
        if (a.outline() != base.outline()) m.put("outline", a.outline());
        Chroma c = a.chroma(), b = base.chroma();
        // The options beside a 0 count only with the 0, also for version 1.0.1, which ignores them.
        if (c.strength() != b.strength() || !c.isOn() && !c.equals(b)) m.put("chroma", c.strength());
        if (c.speed() != b.speed()) m.put("chromaSpeed", c.speed());
        if (c.saturation() != b.saturation()) m.put("chromaSaturation", c.saturation());
        if (c.brightness() != b.brightness()) m.put("chromaBrightness", c.brightness());
        if (c.edge() != b.edge()) m.put("chromaEdge", c.edge());
    }

    private static boolean uses(CategorySettings cs, Predicate<Appearance> test) {
        if (test.test(cs.appearance())) return true;
        for (Rule r : cs.rules()) if (test.test(cs.lookOf(r))) return true;
        return false;
    }

    // Replace unused recolor/effect fields with base values so they are omitted from JSON.
    private static Appearance unused(Appearance a, Appearance from, boolean recolor, boolean effects) {
        Appearance out = recolor ? a : a.withRecolor(from.detail(), from.keepColors(), from.keepLight());
        return effects ? out : out.withEffects(from.bevel(), from.outline(), out.chroma().withStrength(from.chroma().strength()));
    }

    private static List<String> plus(List<String> base, String... more) {
        List<String> out = new ArrayList<String>(base);
        out.addAll(Arrays.asList(more));
        return Collections.unmodifiableList(out);
    }
}
