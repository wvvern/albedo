package dev.albedo.core.config;

import dev.albedo.core.sky.SkyScale;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Config {
    public static final String DEFAULT_PROFILE = "blue-hour";
    public static final int MOST_NAME = 32;

    public static final class KeyBinds {
        public enum Action { TOGGLE, CYCLE_PROFILE }

        public static final KeyBinds DEFAULT = new KeyBinds("F6", "F7");

        public final String toggle;
        public final String cycleProfile;

        public KeyBinds(String toggle, String cycleProfile) {
            this.toggle = toggle;
            this.cycleProfile = cycleProfile;
        }

        public String get(Action action) { return action == Action.TOGGLE ? toggle : cycleProfile; }

        public KeyBinds with(Action action, String keyName) {
            return action == Action.TOGGLE ? new KeyBinds(keyName, cycleProfile) : new KeyBinds(toggle, keyName);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof KeyBinds)) return false;
            KeyBinds k = (KeyBinds) o;
            return k.toggle.equals(toggle) && k.cycleProfile.equals(cycleProfile);
        }

        @Override
        public int hashCode() { return toggle.hashCode() * 31 + cycleProfile.hashCode(); }
    }

    public static final class State {
        public final boolean enabled;
        public final String profile;

        public State(boolean enabled, String profile) {
            this.enabled = enabled;
            this.profile = profile;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof State && ((State) o).enabled == enabled && ((State) o).profile.equals(profile);
        }

        @Override
        public int hashCode() { return profile.hashCode() * 2 + (enabled ? 1 : 0); }

        @Override
        public String toString() { return enabled ? profile : "off"; }
    }

    private final boolean enabled;
    private final String activeProfile;
    private final KeyBinds keys;
    private final Map<String, Profile> profiles;
    private final Map<String, ServerRule> servers;
    private final SkyRender skyRender;
    private final int skyScale;
    private final Kept kept;

    public Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles) {
        this(enabled, activeProfile, keys, profiles, Collections.<ServerRule>emptyList());
    }

    public Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles, Collection<ServerRule> servers) {
        this(enabled, activeProfile, keys, profiles, servers, SkyRender.DEFAULT);
    }

    public Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles, Collection<ServerRule> servers,
                  SkyRender skyRender) {
        this(enabled, activeProfile, keys, profiles, servers, skyRender, SkyScale.FULL, Kept.NONE);
    }

    private Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles, Collection<ServerRule> servers,
                   SkyRender skyRender, int skyScale, Kept kept) {
        Map<String, Profile> presets = Presets.all();
        Map<String, Profile> all = new LinkedHashMap<String, Profile>(presets);
        for (Profile p : profiles.values()) if (!presets.containsKey(p.name())) all.put(p.name(), p);
        Map<String, String> copies = withChangedBuiltInsCopied(all, presets, profiles.values());
        String active = copies.containsKey(activeProfile) ? copies.get(activeProfile) : activeProfile;
        Collection<ServerRule> rules = servers;
        for (Map.Entry<String, String> c : copies.entrySet()) rules = moved(rules, c.getKey(), c.getValue());
        this.enabled = enabled;
        this.keys = keys;
        this.profiles = Collections.unmodifiableMap(all);
        this.activeProfile = all.containsKey(active) ? active : DEFAULT_PROFILE;
        this.servers = validRules(rules, all);
        this.skyRender = skyRender;
        this.skyScale = SkyScale.clamp(skyScale);
        this.kept = kept;
    }

    private static Map<String, String> withChangedBuiltInsCopied(Map<String, Profile> all, Map<String, Profile> presets,
                                                                 Collection<Profile> profiles) {
        // Run after user profiles are inserted so generated -custom names never collide with them.
        Map<String, String> copies = new LinkedHashMap<String, String>();
        for (Profile p : profiles) {
            // A file has no base for a built-in name, and what the mod does not understand would be lost without a copy.
            if (presets.containsKey(p.name()) && !(p.withBase(p.name()).equals(presets.get(p.name())) && p.kept().isEmpty())) {
                String copy = freeName(all.keySet(), p.name() + "-custom");
                all.put(copy, p.renamed(copy));
                copies.put(p.name(), copy);
            }
        }
        return copies;
    }

    private static Map<String, ServerRule> validRules(Collection<ServerRule> rules, Map<String, Profile> profiles) {
        Map<String, ServerRule> byServer = new LinkedHashMap<String, ServerRule>();
        for (ServerRule r : rules) {
            if (!r.server().isEmpty() && (r.profile() == null || profiles.containsKey(r.profile()))) byServer.put(r.server(), r);
        }
        return Collections.unmodifiableMap(byServer);
    }

    public static Config defaults() {
        return new Config(false, DEFAULT_PROFILE, KeyBinds.DEFAULT, Collections.<String, Profile>emptyMap());
    }

    public static boolean isBuiltIn(String name) {
        return Presets.all().containsKey(name);
    }

    public Map<String, Profile> customProfiles() {
        Map<String, Profile> out = new LinkedHashMap<String, Profile>(profiles);
        out.keySet().removeAll(Presets.all().keySet());
        return out;
    }

    public boolean enabled() { return enabled; }
    public String activeProfileName() { return activeProfile; }
    public Profile activeProfile() { return profiles.get(activeProfile); }
    public KeyBinds keys() { return keys; }
    public Map<String, Profile> profiles() { return profiles; }
    public Map<String, ServerRule> servers() { return servers; }
    public SkyRender skyRender() { return skyRender; }
    public int skyScale() { return skyScale; }
    public State state() { return new State(enabled, activeProfile); }

    public Config withEnabled(boolean value) {
        return withState(new State(value, activeProfile));
    }

    public Config withKeys(KeyBinds value) {
        return new Config(enabled, activeProfile, value, profiles, servers.values(), skyRender, skyScale, kept);
    }

    public Config withSkyRender(SkyRender value) {
        return new Config(enabled, activeProfile, keys, profiles, servers.values(), value, skyScale, kept);
    }

    public Config withSkyScale(int percent) {
        return new Config(enabled, activeProfile, keys, profiles, servers.values(), skyRender, percent, kept);
    }

    public Config withActiveProfile(String name) {
        return withState(new State(enabled, name));
    }

    public Config withState(State s) {
        return new Config(s.enabled, s.profile, keys, profiles, servers.values(), skyRender, skyScale, kept);
    }

    Kept kept() { return kept; }

    Config withKept(Map<String, Profile> nextProfiles, Kept k) {
        return new Config(enabled, activeProfile, keys, nextProfiles, servers.values(), skyRender, skyScale, k);
    }

    public int format() {
        Object n = kept.get(ConfigCodec.FORMAT_KEY);
        return n instanceof Number ? (int) ((Number) n).doubleValue() : ConfigCodec.FORMAT;
    }

    public Config withProfile(Profile p) {
        Map<String, Profile> next = new LinkedHashMap<String, Profile>(profiles);
        next.put(p.name(), p);
        return new Config(enabled, activeProfile, keys, next, servers.values(), skyRender, skyScale, kept);
    }

    public ServerRule serverRule(String address) {
        String host = ServerRule.host(address);
        if (host.isEmpty()) return null;
        boolean ipAddress = ServerRule.isIpAddress(host);
        ServerRule best = null;
        for (ServerRule r : servers.values()) {
            if (r.matches(host, ipAddress) && (best == null || r.server().length() > best.server().length())) best = r;
        }
        return best;
    }

    public Config withServer(ServerRule rule) {
        Map<String, ServerRule> next = new LinkedHashMap<String, ServerRule>(servers);
        next.put(rule.server(), rule);
        return new Config(enabled, activeProfile, keys, profiles, next.values(), skyRender, skyScale, kept);
    }

    public Config withoutServer(String server) {
        Map<String, ServerRule> next = new LinkedHashMap<String, ServerRule>(servers);
        next.remove(ServerRule.host(server));
        return new Config(enabled, activeProfile, keys, profiles, next.values(), skyRender, skyScale, kept);
    }

    public static String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", "-").toLowerCase(Locale.ROOT);
    }

    public Config withRenamedProfile(String from, String newName) {
        String clean = normalizeName(newName);
        if (!profiles.containsKey(from) || isBuiltIn(from) || clean.isEmpty() || clean.equals(from)) return this;
        String to = freeProfileName(clean);
        Map<String, Profile> next = new LinkedHashMap<String, Profile>();
        for (Profile p : profiles.values()) next.put(p.name().equals(from) ? to : p.name(), p.name().equals(from) ? p.renamed(to) : p);
        return new Config(enabled, activeProfile.equals(from) ? to : activeProfile, keys, next, moved(servers.values(), from, to), skyRender,
                skyScale, kept);
    }

    private static List<ServerRule> moved(Collection<ServerRule> rules, String from, String to) {
        List<ServerRule> out = new ArrayList<ServerRule>();
        for (ServerRule r : rules) out.add(from.equals(r.profile()) ? r.withProfile(to) : r);
        return out;
    }

    public Config withImportedProfile(Profile p) {
        String name = freeProfileName(normalizeName(p.name()));
        // The file of a built-in profile has no base, so that an older version can read it, but its whole look proves where it is from.
        Profile builtIn = Presets.all().get(p.name()), own = p.withBase(p.name());
        return withProfile((own.equals(builtIn) ? own : p).renamed(name)).withActiveProfile(name);
    }

    public Config withoutProfile(String name) {
        if (isBuiltIn(name)) return this;
        Map<String, Profile> next = new LinkedHashMap<String, Profile>(profiles);
        next.remove(name);
        return new Config(enabled, activeProfile, keys, next, servers.values(), skyRender, skyScale, kept);
    }

    public String profileNameAt(int step) {
        List<String> names = new ArrayList<String>(profiles.keySet());
        int i = names.indexOf(activeProfile);
        return names.get(((i + step) % names.size() + names.size()) % names.size());
    }

    public String freeProfileName(String base) {
        Set<String> taken = new HashSet<String>(profiles.keySet());
        taken.addAll(kept.in("profiles").keys());
        return freeName(taken, base);
    }

    private static String freeName(Set<String> taken, String base) {
        if (!taken.contains(base)) return base;
        for (int i = 2; ; i++) if (!taken.contains(base + "-" + i)) return base + "-" + i;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Config)) return false;
        Config c = (Config) o;
        return c.enabled == enabled && c.activeProfile.equals(activeProfile) && c.keys.equals(keys)
                && c.skyRender == skyRender && c.skyScale == skyScale && c.profiles.equals(profiles) && c.servers.equals(servers);
    }

    @Override
    public int hashCode() { return ((profiles.hashCode() * 31 + activeProfile.hashCode()) * 31 + skyRender.ordinal()) * 31 + skyScale; }
}
