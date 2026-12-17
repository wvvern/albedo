package dev.albedo.core.config;

import dev.albedo.core.Glob;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class Rule {
    private final String name;
    private final List<String> patterns;
    private final List<Glob> globs;
    private final Appearance values;
    private final Set<Appearance.Field> own;
    private final Kept kept;

    public Rule(String name, List<String> patterns, Appearance appearance, boolean globalLook) {
        this(name, patterns, appearance, globalLook ? EnumSet.noneOf(Appearance.Field.class) : EnumSet.allOf(Appearance.Field.class));
    }

    public Rule(String name, List<String> patterns, Appearance values, Set<Appearance.Field> own) {
        this(name, Collections.unmodifiableList(new ArrayList<String>(patterns)), compile(patterns), values, own, Kept.NONE);
    }

    private Rule(String name, List<String> patterns, List<Glob> globs, Appearance values, Set<Appearance.Field> own, Kept kept) {
        this.name = name;
        this.patterns = patterns;
        this.globs = globs;
        this.values = values;
        this.own = Collections.unmodifiableSet(own.isEmpty() ? EnumSet.noneOf(Appearance.Field.class) : EnumSet.copyOf(own));
        this.kept = kept;
    }

    private static List<Glob> compile(List<String> patterns) {
        List<Glob> globs = new ArrayList<Glob>();
        for (String p : patterns) globs.add(Glob.compile(p));
        return globs;
    }

    public boolean matches(String id) {
        for (Glob g : globs) if (g.matches(id)) return true;
        return false;
    }

    public String displayName() {
        return !name.isEmpty() ? name : patterns.isEmpty() ? "Group" : patterns.get(0);
    }

    public String name() { return name; }

    public List<String> patterns() { return patterns; }

    public Set<Appearance.Field> ownFields() { return own; }

    public Appearance lookIn(Appearance category) {
        return category.with(own, values);
    }

    public boolean usesGlobalLook() { return own.isEmpty(); }

    public Rule withName(String n) { return new Rule(n, patterns, globs, values, own, kept); }

    public Rule withPatterns(List<String> p) { return new Rule(name, p, values, own).withKept(kept); }

    public Rule withLook(Appearance look, Appearance category) {
        EnumSet<Appearance.Field> next = look.differences(lookIn(category));
        next.addAll(own);
        return new Rule(name, patterns, globs, look, next, kept);
    }

    public Rule withFieldOf(Appearance.Field field, Rule from) {
        EnumSet<Appearance.Field> one = EnumSet.of(field), next = EnumSet.noneOf(Appearance.Field.class);
        next.addAll(own);
        next.remove(field);
        if (from == null || !from.own.contains(field)) return new Rule(name, patterns, globs, values, next, kept);
        next.add(field);
        return new Rule(name, patterns, globs, values.with(one, from.values), next, kept);
    }

    public Rule withGlobalLook() { return new Rule(name, patterns, globs, values, EnumSet.noneOf(Appearance.Field.class), kept); }

    Kept kept() { return kept; }

    Rule withKept(Kept k) { return new Rule(name, patterns, globs, values, own, k); }

    @Override
    public boolean equals(Object o) {
        if (o == this) return true;
        if (!(o instanceof Rule)) return false;
        Rule r = (Rule) o;
        return r.name.equals(name) && r.patterns.equals(patterns) && r.own.equals(own)
                && Appearance.ORIGINAL.with(own, r.values).equals(Appearance.ORIGINAL.with(own, values));
    }

    @Override
    public int hashCode() {
        return ((name.hashCode() * 31 + patterns.hashCode()) * 31 + own.hashCode()) * 31 + Appearance.ORIGINAL.with(own, values).hashCode();
    }
}
