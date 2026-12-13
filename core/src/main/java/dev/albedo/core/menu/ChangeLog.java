package dev.albedo.core.menu;

import dev.albedo.core.config.Profile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Remembers until the game quits what the player changed last, so that the list of changes has the newest one first. */
public final class ChangeLog {
    private final Map<String, Long> times = new HashMap<String, Long>();
    private long time;

    /** Takes one finished change of a profile, where a new name or a new copy is still the same profile. */
    public void note(Profile before, Profile after) {
        if (before.equals(after)) return;
        Map<String, Object> old = new HashMap<String, Object>();
        for (Change c : Changes.of(before)) old.put(c.id(), c.value());
        if (!before.name().equals(after.name())) {
            for (Map.Entry<String, Long> e : new ArrayList<Map.Entry<String, Long>>(times.entrySet())) {
                String start = key(before, "");
                if (e.getKey().startsWith(start)) times.put(key(after, e.getKey().substring(start.length())), e.getValue());
            }
        }
        time++;
        for (Change c : Changes.of(after)) if (!c.value().equals(old.get(c.id()))) times.put(key(after, c.id()), time);
    }

    /** Another number after each change. */
    long time() { return time; }

    /** The changes of a profile with the newest first, and then those of before the start of the game in the order of the menu. */
    public List<Change> of(Profile p) {
        Map<Change, Long> found = new LinkedHashMap<Change, Long>();
        for (Change c : Changes.of(p)) {
            Long at = times.get(key(p, c.id()));
            found.put(c, at == null ? 0L : at);
        }
        List<Change> out = new ArrayList<Change>(found.keySet());
        out.sort((a, b) -> Long.compare(found.get(b), found.get(a)));
        return out;
    }

    private static String key(Profile p, String id) { return p.name() + "\n" + id; }
}
