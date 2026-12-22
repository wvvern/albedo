package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.Glob;
import dev.albedo.core.sky.SkyScale;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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

public final class ConfigCodec {
    static final int FORMAT = 1;
    static final String FORMAT_KEY = "format";
    private static final String BASE_KEY = "base";
    private static final String SKY_KEY = Category.SKY.key();
    private static final List<String> RECOLOR_KEYS = Arrays.asList("detail", "keepColors", "keepLight");
    private static final List<String> CHROMA_KEYS = Arrays.asList("chromaSpeed", "chromaSaturation", "chromaBrightness", "chromaEdge");
    private static final Map<String, Appearance.Field> FIELD_KEYS = fieldKeys();
    private static final List<String> LOOK_KEYS = Collections.unmodifiableList(new ArrayList<String>(FIELD_KEYS.keySet()));
    private static final List<String> ROOT_KEYS = Arrays.asList("enabled", "activeProfile", "skyRender", "skyScale", "keys", "servers", "profiles",
            FORMAT_KEY);
    private static final List<String> PROFILE_KEYS = profileKeys();
    private static final String TOGGLE_KEY = "toggle", CYCLE_KEY = "cycleProfile";
    private static final List<String> KEY_KEYS = Arrays.asList(TOGGLE_KEY, CYCLE_KEY);
    private static final List<String> CATEGORY_KEYS = plus(LOOK_KEYS, "removeTint", "onlyGroups", "groups");
    private static final List<String> SKY_CATEGORY_KEYS = plus(plus(CATEGORY_KEYS, SkyCodec.KEYS.toArray(new String[0])),
            SkyCodec.OWN, SkyCodec.OWN_AT);
    private static final List<String> PARTICLE_CATEGORY_KEYS = plus(CATEGORY_KEYS, "itemBits");
    private static final List<String> PLAYER_CATEGORY_KEYS = plus(CATEGORY_KEYS, TeamsCodec.KEY);
    private static final List<String> GROUP_KEYS = plus(LOOK_KEYS, "name", "match");
    private static final String PROFILE_FILE = "albedoProfile";
    private static final int PROFILE_FILE_VERSION = 1;
    private static final List<String> PROFILE_FILE_KEYS = Arrays.asList(PROFILE_FILE, "name", "profile");

    // Limits for a shared profile, far above the built-in ones, which have up to 160 entries and 694 letters.
    private static final int MOST_ENTRIES = 2000, LONGEST_TEXT = 2000;

    private ConfigCodec() {}

    private static Map<String, Appearance.Field> fieldKeys() {
        Map<String, Appearance.Field> out = new LinkedHashMap<String, Appearance.Field>();
        for (Appearance.Field field : Appearance.Field.values()) out.put(field.key, field);
        for (String key : CHROMA_KEYS) out.put(key, Appearance.Field.CHROMA);
        return Collections.unmodifiableMap(out);
    }

    private static List<String> profileKeys() {
        List<String> out = new ArrayList<String>();
        out.add(BASE_KEY);
        for (Toggle toggle : Toggle.values()) out.add(toggle.key);
        out.addAll(Fields.keys(Arrays.asList(Category.values())));
        return Collections.unmodifiableList(out);
    }

    public static String encodeProfileFile(Profile profile) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put(PROFILE_FILE, PROFILE_FILE_VERSION);
        root.put("name", profile.name());
        root.put("profile", encodeProfile(profile));
        return Json.write(root);
    }

    public static Profile decodeProfileFile(String json) {
        return decodeProfileFile(json, ConfigCodec::fail);
    }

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
        checkSize(asMap(parsed), 0);
        String name = Config.normalizeName(root.string("name", "").replaceAll("\\p{Cntrl}", " "));
        if (name.length() > Config.MOST_NAME) name = name.substring(0, Config.MOST_NAME);
        if (name.isEmpty()) throw new IllegalArgumentException("the profile file has no \"name\"");
        Object profile = root.get("profile");
        if (profile != null && !(profile instanceof Map)) throw new IllegalArgumentException("profile: use a JSON object");
        return decodeProfile(name, new Fields(name, profile == null ? Collections.<String, Object>emptyMap() : asMap(profile), report), r -> {});
    }

    private static int checkSize(Object value, int entries) {
        if (value instanceof String && ((String) value).length() > LONGEST_TEXT) throw new IllegalArgumentException("a text is too long");
        Collection<?> inside = value instanceof Map ? ((Map<?, ?>) value).values() : value instanceof List ? (List<?>) value
                : Collections.emptyList();
        if (value instanceof List) entries += inside.size();
        if (entries > MOST_ENTRIES) throw new IllegalArgumentException("the profile has too many list entries");
        for (Object each : inside) entries = checkSize(each, entries);
        return entries;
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

    public static Config decode(String json) {
        return decode(json, ConfigCodec::fail);
    }

    public static Config decode(String json, Consumer<String> report) {
        Object parsed = Json.parse(json);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("root: use a JSON object");
        Fields root = new Fields("", asMap(parsed), report);
        root.only(ROOT_KEYS);
        if (root.number(FORMAT_KEY, FORMAT, Integer.MAX_VALUE, FORMAT) > FORMAT) {
            Object number = root.get(FORMAT_KEY);
            root.keepWith(FORMAT_KEY, FORMAT_KEY, null);
            report.accept(newer(FORMAT_KEY, (int) ((Number) number).doubleValue()));
        }
        boolean hasSkyRender = root.has("skyRender");
        SkyRender skyRender = root.choice("skyRender", SkyRender.DEFAULT);
        Fields keys = root.object("keys");
        Config.KeyBinds binds = Config.KeyBinds.DEFAULT;
        if (keys != null) {
            keys.only(KEY_KEYS);
            binds = new Config.KeyBinds(keys.string(TOGGLE_KEY, binds.toggle), keys.string(CYCLE_KEY, binds.cycleProfile));
        }

        Map<String, Profile> profiles = new LinkedHashMap<String, Profile>();
        Map<String, SkyRender> legacyRenders = new LinkedHashMap<String, SkyRender>();
        Fields rawProfiles = root.object("profiles");
        if (rawProfiles != null) {
            for (String name : rawProfiles.keys()) {
                Object rawProfile = rawProfiles.get(name);
                if (rawProfile instanceof Map) {
                    profiles.put(name, decodeProfile(name, new Fields(name, asMap(rawProfile), report), r -> legacyRenders.put(name, r)));
                } else {
                    rawProfiles.refuse(name, "use a JSON object");
                }
            }
        }
        Set<String> profileNames = new LinkedHashSet<String>(Presets.all().keySet());
        profileNames.addAll(profiles.keySet());
        Map<String, ServerRule> servers = new LinkedHashMap<String, ServerRule>();
        Fields rawServers = root.object("servers");
        if (rawServers != null) for (String server : rawServers.keys()) decodeServer(servers, rawServers, server, profileNames);
        String active = root.string("activeProfile", "");
        if (!active.isEmpty() && !profileNames.contains(active)) root.refuse("activeProfile", "use one of " + profileNames);
        if (!hasSkyRender && !legacyRenders.isEmpty()) {
            skyRender = migratedSkyRender(active, profileNames, profiles, legacyRenders);
        }
        Config config = new Config(root.bool("enabled", true), active, binds, profiles, servers.values(), skyRender)
                .withSkyScale(root.number("skyScale", SkyScale.MIN, SkyScale.FULL, SkyScale.FULL));
        return config.withKept(config.profiles(), root.kept(encodeRoot(config)));
    }

    private static SkyRender migratedSkyRender(String active, Set<String> profileNames, Map<String, Profile> profiles,
                                               Map<String, SkyRender> legacy) {
        String key = active.isEmpty() || !profileNames.contains(active) ? Config.DEFAULT_PROFILE : active;
        SkyRender activeLegacy = legacy.get(key);
        if (activeLegacy != null) return activeLegacy;
        Profile activeProf = profiles.getOrDefault(key, Presets.all().get(key));
        if (activeProf != null && activeProf.get(Category.SKY).style() == Appearance.Mode.LAYERS) return SkyRender.DEFAULT;
        for (SkyRender r : legacy.values()) if (r != SkyRender.DEFAULT) return r;
        return SkyRender.DEFAULT;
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

    private static Profile decodeProfile(String name, Fields fields, Consumer<SkyRender> legacyRender) {
        Map<Category, CategorySettings> cats = new EnumMap<Category, CategorySettings>(Category.class);
        Set<Category> keeping = EnumSet.noneOf(Category.class);
        for (String key : fields.keys()) {
            if (key.equals(BASE_KEY) || Toggle.byKey(key) != null) continue;
            Category category = Category.byKey(key);
            // Canonical encoder casing wins if both "Blocks" and "blocks" appear.
            if (category != null && !key.equals(category.key()) && fields.keys().contains(category.key())) category = null;
            if (category == null) fields.unknown(key, PROFILE_KEYS);
            Fields settings = category == null ? null : fields.object(key, category.key());
            if (settings == null) continue;
            cats.put(category, decodeCategory(category, settings, legacyRender));
            if (!settings.keepsNothing()) keeping.add(category);
        }
        Set<Toggle> on = EnumSet.noneOf(Toggle.class);
        for (Toggle toggle : Toggle.values()) if (fields.bool(toggle.key, toggle.defaultOn)) on.add(toggle);
        String base = fields.string(BASE_KEY, "");
        Profile profile = new Profile(name, cats, on).withBase(base.isEmpty() ? null : base);
        return profile.withKept(fields.kept(encodeSettings(profile, keeping)));
    }

    private static List<String> categoryKeys(Category category) {
        switch (category) {
            case SKY: return SKY_CATEGORY_KEYS;
            case PARTICLES: return PARTICLE_CATEGORY_KEYS;
            case PLAYERS: return PLAYER_CATEGORY_KEYS;
            default: return CATEGORY_KEYS;
        }
    }

    private static CategorySettings decodeCategory(Category category, Fields fields, Consumer<SkyRender> legacyRender) {
        fields.only(categoryKeys(category));
        Appearance appearance = decodeAppearance(category, fields, Appearance.ORIGINAL, category.supportedModes());
        boolean onlyGroups = fields.bool("onlyGroups", false);
        List<Fields> groups = fields.list("groups");
        List<Rule> rules = new ArrayList<Rule>();
        for (Fields group : groups) rules.add(decodeGroup(category, group, appearance, onlyGroups));
        SkyDesign sky = category == Category.SKY ? SkyCodec.decode(fields, appearance.mode() == Appearance.Mode.LAYERS, legacyRender)
                : SkyDesign.NONE;
        CategorySettings cs = new CategorySettings(appearance, fields.bool("removeTint", false), onlyGroups, rules, sky)
                .withItemBits(fields.bool("itemBits", false))
                .withTeams(TeamsCodec.decode(fields.object(TeamsCodec.KEY)))
                .withOwnSkies(category == Category.SKY ? SkyCodec.decodeOwn(fields) : OwnSkies.NONE);
        boolean keeps = !fields.keepsNothing();
        for (Fields group : groups) keeps |= !group.keepsNothing();
        if (!keeps) return cs;
        for (int i = 0; i < rules.size(); i++) {
            Fields group = groups.get(i);
            rules.set(i, rules.get(i).withKept(group.kept(encodeGroup(rules.get(i), cs.appearance(), true, !group.keepsNothing()))));
        }
        return cs.withRules(rules);
    }

    private static Rule decodeGroup(Category category, Fields f, Appearance categoryLook, boolean onlyGroups) {
        f.only(GROUP_KEYS);
        List<String> patterns = decodePatterns(f);
        Appearance look = decodeAppearance(category, f, categoryLook, category.supportedModes());
        EnumSet<Appearance.Field> own = EnumSet.noneOf(Appearance.Field.class);
        boolean refused = false;
        for (Map.Entry<String, Appearance.Field> e : FIELD_KEYS.entrySet()) {
            if (f.has(e.getKey())) own.add(e.getValue());
            refused |= f.refused(e.getKey());
        }
        // Chroma options left in a group whose Chroma is off are ignored, so they do not make Chroma its own field.
        if (!f.has(Appearance.Field.CHROMA.key) && !look.chroma().isOn()) own.remove(Appearance.Field.CHROMA);
        // No look fields inherits the category look (live link under onlyGroups or refused look; plain copy otherwise).
        if (own.isEmpty() && !onlyGroups && !refused) own = EnumSet.allOf(Appearance.Field.class);
        return new Rule(f.string("name", ""), patterns, look, own);
    }

    private static List<String> decodePatterns(Fields f) {
        Object match = f.get("match");
        List<?> raw = match instanceof String ? Collections.singletonList(match) : match instanceof List ? (List<?>) match : null;
        boolean bad = raw == null;
        if (raw != null) {
            for (Object item : raw) {
                if (!(item instanceof String)) {
                    bad = true;
                    break;
                }
            }
        }
        if (bad) f.refuse("match", "set it to \"pattern\" or [\"p1\", \"p2\"]");
        if (raw == null) return Collections.emptyList();
        List<String> patterns = new ArrayList<String>();
        for (Object item : raw) {
            if (!(item instanceof String)) continue;
            String p = (String) item;
            String problem = Glob.problem(p);
            if (problem != null) f.refuse("match", "\"" + p + "\" is not a valid pattern: " + problem);
            else patterns.add(p);
        }
        return patterns;
    }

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
        if (f.refused("chroma")) {
            for (String key : CHROMA_KEYS) f.keepWith("chroma", key, null);
            return out;
        }
        return out.withOptions(percent(f, "chromaSpeed", parent.speed()), percent(f, "chromaSaturation", parent.saturation()),
                percent(f, "chromaBrightness", parent.brightness())).withEdge(f.bool("chromaEdge", parent.edge()));
    }

    private static int percent(Fields f, String key, int def) {
        return f.number(key, 0, 100, def);
    }

    public static String encode(Config config) {
        Map<String, Object> root = encodeRoot(config);
        config.kept().addTo(root);
        return Json.write(root);
    }

    private static Map<String, Object> encodeRoot(Config config) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("enabled", config.enabled());
        root.put("activeProfile", config.activeProfileName());
        if (config.skyRender() != SkyRender.DEFAULT) root.put("skyRender", config.skyRender().key());
        if (config.skyScale() != SkyScale.FULL) root.put("skyScale", config.skyScale());
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put(TOGGLE_KEY, config.keys().toggle);
        keys.put(CYCLE_KEY, config.keys().cycleProfile);
        root.put("keys", keys);
        if (!config.servers().isEmpty()) {
            Map<String, Object> servers = new LinkedHashMap<String, Object>();
            for (ServerRule r : config.servers().values()) servers.put(r.server(), r.profile() == null ? (Object) false : r.profile());
            root.put("servers", servers);
        }
        Map<String, Object> profiles = new LinkedHashMap<String, Object>();
        for (Profile p : config.customProfiles().values()) profiles.put(p.name(), encodeProfile(p));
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

    private static Map<String, Object> encodeSettings(Profile p, Set<Category> keeping) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (p.base() != null && !Config.isBuiltIn(p.name())) out.put(BASE_KEY, p.base());
        for (Toggle t : Toggle.values()) if (p.is(t) != t.defaultOn) out.put(t.key, p.is(t));
        for (Map.Entry<Category, CategorySettings> e : p.configured().entrySet()) {
            CategorySettings cs = e.getValue();
            if (cs.appearance().mode() != Appearance.Mode.LAYERS && cs.withSky(SkyDesign.NONE).equals(CategorySettings.UNTOUCHED)) continue;
            out.put(e.getKey().key(), encodeCategory(cs, keeping.contains(e.getKey()) || groupsKeep(cs)));
        }
        return out;
    }

    private static Map<String, Object> encodeCategory(CategorySettings cs, boolean all) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        boolean effects = all || uses(cs, Appearance::hasEffects);
        Appearance written = unused(cs.appearance(), Appearance.ORIGINAL, all || uses(cs, a -> a.mode() == Appearance.Mode.RECOLOR), effects);
        encodeAppearance(m, written, Appearance.ORIGINAL);
        if (cs.appearance().mode() == Appearance.Mode.LAYERS) SkyCodec.encode(m, cs.sky());
        SkyCodec.encode(m, cs.ownSkies());
        if (cs.removeTint()) m.put("removeTint", true);
        if (cs.onlyGroups()) m.put("onlyGroups", true);
        if (cs.itemBits()) m.put("itemBits", true);
        if (!cs.teams().equals(Teams.OFF)) m.put(TeamsCodec.KEY, TeamsCodec.encode(cs.teams()));
        if (!cs.rules().isEmpty()) {
            List<Object> rules = new ArrayList<Object>();
            for (Rule r : cs.rules()) {
                Map<String, Object> group = encodeGroup(r, written, effects, !r.kept().isEmpty());
                r.kept().addTo(group);
                // No look field means "the category's look", so an own look equal to it is written out.
                if (!r.usesGlobalLook() && Collections.disjoint(group.keySet(), LOOK_KEYS)) {
                    group.put(Appearance.Field.MODE.key, cs.lookOf(r).mode().key());
                }
                rules.add(group);
            }
            m.put("groups", rules);
        }
        return m;
    }

    private static boolean groupsKeep(CategorySettings cs) {
        for (Rule r : cs.rules()) if (!r.kept().isEmpty()) return true;
        return false;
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

    public static Config settled(Config config) {
        Map<String, Profile> profiles = new LinkedHashMap<String, Profile>(config.profiles());
        for (Profile p : config.customProfiles().values()) profiles.put(p.name(), settled(p));
        return config.withKept(profiles, config.kept().after(encodeRoot(config)));
    }

    private static Profile settled(Profile p) {
        Profile out = p;
        for (Map.Entry<Category, CategorySettings> e : p.configured().entrySet()) {
            CategorySettings cs = e.getValue();
            if (groupsKeep(cs)) {
                List<Rule> rules = new ArrayList<Rule>();
                for (Rule r : cs.rules()) rules.add(r.withKept(r.kept().after(encodeGroup(r, cs.appearance(), true, !r.kept().isEmpty()))));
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
