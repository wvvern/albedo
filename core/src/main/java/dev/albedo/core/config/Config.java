package dev.albedo.core.config;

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
    /** Key names (see {@link dev.albedo.core.Keys}); "NONE" disables a key. */
    public static final class KeyBinds {
        public enum Action { TOGGLE, CYCLE_PROFILE }

        /** The key of the menu until version 1.0.1. The menu that all mods share has the same one. */
        private static final String MENU = "F9";
        public static final KeyBinds DEFAULT = new KeyBinds("F6", "F7", MENU);

        public final String toggle;
        public final String cycleProfile;
        /** The key of the menu for version 1.0.1 and older. It stays in the file, and another one than F9 moves once to the shared menu. */
        public final String settings;

        public KeyBinds(String toggle, String cycleProfile, String settings) {
            this.toggle = toggle;
            this.cycleProfile = cycleProfile;
            this.settings = settings;
        }

        public String get(Action action) { return action == Action.TOGGLE ? toggle : cycleProfile; }

        /** @param keyName a name for {@link dev.albedo.core.Keys#idOf}, or "NONE" */
        public KeyBinds with(Action action, String keyName) {
            return action == Action.TOGGLE ? new KeyBinds(keyName, cycleProfile, settings) : new KeyBinds(toggle, keyName, settings);
        }

        public boolean hasOwnMenuKey() { return !settings.equalsIgnoreCase(MENU); }

        public KeyBinds withoutOwnMenuKey() { return new KeyBinds(toggle, cycleProfile, MENU); }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof KeyBinds)) return false;
            KeyBinds k = (KeyBinds) o;
            return k.toggle.equals(toggle) && k.cycleProfile.equals(cycleProfile) && k.settings.equals(settings);
        }

        @Override
        public int hashCode() { return (toggle.hashCode() * 31 + cycleProfile.hashCode()) * 31 + settings.hashCode(); }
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
    private final Kept kept;

    public Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles) {
        this(enabled, activeProfile, keys, profiles, Collections.<ServerRule>emptyList());
    }

    /**
     * A profile with a built-in name that differs from the built-in one is kept as a new profile
     * ("quake-white-custom"), which becomes active if the built-in one was and takes its server rules.
     *
     * @param servers server rules, where the last rule of a server wins and a rule for an unknown profile is dropped
     */
    public Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles, Collection<ServerRule> servers) {
        this(enabled, activeProfile, keys, profiles, servers, Kept.NONE);
    }

    private Config(boolean enabled, String activeProfile, KeyBinds keys, Map<String, Profile> profiles, Collection<ServerRule> servers,
                   Kept kept) {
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
        this.activeProfile = all.containsKey(active) ? active : all.keySet().iterator().next();
        this.servers = validRules(rules, all);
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
        return new Config(true, "quake-white", KeyBinds.DEFAULT, Collections.<String, Profile>emptyMap());
    }

    public static boolean isBuiltIn(String name) {
        return Presets.all().containsKey(name);
    }

    public Map<String, Profile> userProfiles() {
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
    public State state() { return new State(enabled, activeProfile); }

    public Config withEnabled(boolean value) {
        return withState(new State(value, activeProfile));
    }

    public Config withKeys(KeyBinds value) {
        return new Config(enabled, activeProfile, value, profiles, servers.values(), kept);
    }

    public Config withActiveProfile(String name) {
        return withState(new State(enabled, name));
    }

    public Config withState(State s) {
        return new Config(s.enabled, s.profile, keys, profiles, servers.values(), kept);
    }

    Kept kept() { return kept; }

    Config withKept(Map<String, Profile> nextProfiles, Kept k) {
        return new Config(enabled, activeProfile, keys, nextProfiles, servers.values(), k);
    }

    /** The format number of the file that the config comes from, which is above {@link ConfigCodec#FORMAT} for a newer version of the mod. */
    public int format() {
        Object n = kept.get(ConfigCodec.FORMAT_KEY);
        return n instanceof Number ? (int) ((Number) n).doubleValue() : ConfigCodec.FORMAT;
    }

    public Config withProfile(Profile p) {
        Map<String, Profile> next = new LinkedHashMap<String, Profile>(profiles);
        next.put(p.name(), p);
        return new Config(enabled, activeProfile, keys, next, servers.values(), kept);
    }

    /** Longest matching server rule for {@code address}, or null. */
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
        return new Config(enabled, activeProfile, keys, profiles, next.values(), kept);
    }

    public Config withoutServer(String server) {
        Map<String, ServerRule> next = new LinkedHashMap<String, ServerRule>(servers);
        next.remove(ServerRule.host(server));
        return new Config(enabled, activeProfile, keys, profiles, next.values(), kept);
    }

    /** Profile names are lower-case words joined by "-", e.g. "my-profile". */
    public static String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", "-").toLowerCase(Locale.ROOT);
    }

    /**
     * Renames in place, keeping the profile's position and active state, and adds a number to a name already in use
     * ("quake-white-2").
     */
    public Config withRenamedProfile(String from, String newName) {
        String clean = normalizeName(newName);
        if (!profiles.containsKey(from) || isBuiltIn(from) || clean.isEmpty() || clean.equals(from)) return this;
        String to = freeProfileName(clean);
        Map<String, Profile> next = new LinkedHashMap<String, Profile>();
        for (Profile p : profiles.values()) next.put(p.name().equals(from) ? to : p.name(), p.name().equals(from) ? p.renamed(to) : p);
        return new Config(enabled, activeProfile.equals(from) ? to : activeProfile, keys, next, moved(servers.values(), from, to), kept);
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
        return new Config(enabled, activeProfile, keys, next, servers.values(), kept);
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
                && c.profiles.equals(profiles) && c.servers.equals(servers);
    }

    @Override
    public int hashCode() { return profiles.hashCode() * 31 + activeProfile.hashCode(); }
}
