package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.SkyDesign;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the player changed in a profile, each thing once: the settings that have an effect, the sky, and the exceptions. */
public final class Changes {
    /** So many exceptions that are gone have a line each; more have one line together. */
    private static final int SINGLY = 3;

    private Changes() {}

    /** The changes against the built-in profile that {@code now} began as, in the order of the menu; none when that is not known. */
    public static List<Change> of(Profile now) {
        Profile base = Presets.baseOf(now);
        return base == null ? Collections.<Change>emptyList() : of(now, base);
    }

    static List<Change> of(Profile now, Profile base) {
        List<Change> out = new ArrayList<Change>();
        if (now.equals(base)) return out;
        Profile sky = skyBase(now, base);
        for (Setting<?> s : ProfileSettings.all()) {
            boolean details = s.id().startsWith("sky.") && !s.id().equals("sky.color");
            if (s.id().equals("sky.color") && Skies.changed(now, base)) {
                out.add(new Change(Change.Kind.SKY, "sky", Setting.path("sky"), null, null, -1, 0, null, now.get(Category.SKY).sky().layers(),
                        p -> Skies.reset(p, base)));
            }
            Profile from = details ? sky : base;
            if (from != null && s.changed(now, from)) {
                out.add(new Change(Change.Kind.SETTING, s.id(), s.path(), s, null, -1, 0, null, s.get(now), p -> withoutHidden(p, s.reset(p, from))));
            }
        }
        for (Category c : Places.ALL) exceptions(out, c, now.get(c).rules(), base.get(c).rules());
        return out;
    }

    static <T> Profile reset(Setting<T> s, Profile now) {
        T base = base(s, now);
        return base == null ? now : withoutHidden(now, s.with(now, base));
    }

    /** Also takes back what the style of before hid, such as a color, because no page could show that as a change. */
    private static Profile withoutHidden(Profile before, Profile after) {
        Set<String> known = new HashSet<String>();
        for (Change c : of(before)) known.add(c.id());
        Profile out = after;
        for (Change c : of(after)) if (!known.contains(c.id())) out = c.reset(out);
        return out;
    }

    /** The profile that the settings of the sky are compared with, because a ready-made sky brings its own. */
    static Profile skyBase(Profile now, Profile base) {
        SkyDesign from = now.get(Category.SKY).style() == Appearance.Mode.LAYERS ? Skies.started(now, base) : null;
        return from == null ? null : ProfileSettings.withSky(base, from);
    }

    /** What Reset brings back for a setting of {@code now}, or null when there is no base. */
    public static <T> T base(Setting<T> s, Profile now) {
        Profile base = Presets.baseOf(now);
        if (base != null && s.id().startsWith("sky.") && !s.id().equals("sky.color")) base = skyBase(now, base);
        return base == null ? null : s.get(base);
    }

    private static void exceptions(List<Change> out, Category c, List<Rule> now, List<Rule> base) {
        if (now.equals(base)) return;
        List<String> page = new ArrayList<String>(Setting.path(Places.path(c).get(0), "exceptions"));
        String id = Places.id(c) + ".exception.";
        int[] pairs = Exceptions.pairs(now, base);
        boolean[] there = new boolean[base.size()];
        boolean sorted = true;
        Set<String> added = new HashSet<String>();
        int last = -1, found = 0;
        for (int i = 0; i < pairs.length; i++) {
            Rule rule = now.get(i);
            int b = pairs[i], at = i;
            if (b < 0) {
                String same = id + "new." + rule.name() + rule.patterns(), own = same;
                for (int n = 2; !added.add(own); n++) own = same + n;
                out.add(new Change(Change.Kind.NEW_EXCEPTION, own, page, null, c, i, 0, rule.displayName(),
                        rule, p -> has(p, c, at, rule) ? p.with(c, p.get(c).withoutRule(at)) : p));
                continue;
            }
            there[b] = true;
            found++;
            sorted &= b > last;
            last = b;
            Rule was = base.get(b);
            if (!rule.equals(was)) {
                out.add(new Change(Change.Kind.EXCEPTION, id + b, page, null, c, i, 0, rule.displayName(), rule,
                        p -> has(p, c, at, rule) ? p.with(c, p.get(c).withRule(at, was)) : p));
            }
        }
        List<Integer> gone = new ArrayList<Integer>();
        for (int b = 0; b < there.length; b++) if (!there[b]) gone.add(b);
        if (gone.size() > SINGLY) out.add(removed(id + "gone", page, c, gone, base));
        else for (int b : gone) out.add(removed(id + b, page, c, Collections.singletonList(b), base));
        if (!sorted) {
            out.add(new Change(Change.Kind.ORDER, id + "order", page, null, c, -1, found, null, now, p -> p.with(c, sorted(p.get(c), base))));
        }
    }

    private static boolean has(Profile p, Category c, int at, Rule rule) {
        List<Rule> rules = p.get(c).rules();
        return at < rules.size() && rules.get(at).equals(rule);
    }

    private static Change removed(String id, List<String> page, Category c, List<Integer> gone, List<Rule> base) {
        String name = gone.size() == 1 ? base.get(gone.get(0)).displayName() : null;
        return new Change(Change.Kind.REMOVED_EXCEPTIONS, id, page, null, c, -1, gone.size(), name, gone, p -> {
            CategorySettings cs = p.get(c);
            for (int b : gone) cs = cs.withRuleAt(placeFor(b, cs.rules(), base), base.get(b));
            return p.with(c, cs);
        });
    }

    /** Right after the last exception that stood above it in the base. */
    private static int placeFor(int b, List<Rule> now, List<Rule> base) {
        int[] pairs = Exceptions.pairs(now, base);
        int above = -1, at = 0;
        for (int i = 0; i < pairs.length; i++) {
            if (pairs[i] < 0 || pairs[i] > b || pairs[i] < above) continue;
            above = pairs[i];
            at = i + 1;
        }
        return at;
    }

    /** The exceptions of the base in their old order, where the new ones stay at their places. */
    private static CategorySettings sorted(CategorySettings cs, List<Rule> base) {
        int[] pairs = Exceptions.pairs(cs.rules(), base);
        int[] order = Arrays.stream(pairs).filter(b -> b >= 0).sorted().toArray();
        List<Rule> out = new ArrayList<Rule>(cs.rules());
        int next = 0;
        for (int i = 0; i < pairs.length; i++) {
            if (pairs[i] < 0) continue;
            int b = order[next++];
            for (int j = 0; j < pairs.length; j++) if (pairs[j] == b) out.set(i, cs.rules().get(j));
        }
        return cs.withRules(out);
    }
}
