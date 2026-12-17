package dev.albedo.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CategorySettings {
    public static final CategorySettings UNTOUCHED = new CategorySettings(Appearance.ORIGINAL, false, false, Collections.<Rule>emptyList());

    private final Appearance appearance;
    private final boolean removeTint;
    private final boolean onlyGroups;
    private final List<Rule> rules;
    private final SkyDesign sky;
    private final boolean itemBits;
    private final Teams teams;
    private final OwnSkies ownSkies;

    private CategorySettings(Appearance appearance, boolean removeTint, boolean onlyGroups, List<Rule> rules, SkyDesign sky, boolean itemBits,
                             Teams teams, OwnSkies ownSkies) {
        this.appearance = appearance;
        this.removeTint = removeTint;
        this.onlyGroups = onlyGroups;
        this.rules = Collections.unmodifiableList(new ArrayList<Rule>(rules));
        this.sky = sky;
        this.itemBits = itemBits;
        this.teams = teams;
        this.ownSkies = ownSkies;
    }

    public CategorySettings(Appearance appearance, boolean removeTint, boolean onlyGroups, List<Rule> rules, SkyDesign sky) {
        this(appearance, removeTint, onlyGroups, rules, sky, false, Teams.OFF, OwnSkies.NONE);
    }

    public CategorySettings(Appearance appearance, boolean removeTint, boolean onlyGroups, List<Rule> rules) {
        this(appearance, removeTint, onlyGroups, rules, SkyDesign.NONE);
    }

    public CategorySettings(Appearance appearance, boolean removeTint, List<Rule> rules) {
        this(appearance, removeTint, false, rules);
    }

    public Rule ruleFor(String id) {
        for (Rule r : rules) if (r.matches(id)) return r;
        return null;
    }

    public Appearance lookOf(Rule group) {
        if (group != null) return group.lookIn(appearance);
        return onlyGroups ? Appearance.ORIGINAL : appearance;
    }

    public Appearance appearance() { return appearance; }

    public boolean removeTint() { return removeTint; }

    public boolean onlyGroups() { return onlyGroups; }

    public List<Rule> rules() { return rules; }

    public CategorySettings withAppearance(Appearance a) {
        return new CategorySettings(a, removeTint, onlyGroups, rules, sky, itemBits, teams, ownSkies);
    }

    public Appearance.Mode style() {
        return onlyGroups ? Appearance.Mode.ORIGINAL : appearance.mode();
    }

    public CategorySettings withStyle(Appearance.Mode mode) {
        if (mode == style()) return this;
        if (mode == Appearance.Mode.ORIGINAL && !rules.isEmpty()) return withOnlyGroups(true);
        return withOnlyGroups(false).withAppearance(appearance.withMode(mode));
    }

    public CategorySettings withoutRules() {
        return withAppearance(appearance.withMode(style())).withOnlyGroups(false).withRules(Collections.<Rule>emptyList());
    }

    public CategorySettings withRemoveTint(boolean value) {
        return new CategorySettings(appearance, value, onlyGroups, rules, sky, itemBits, teams, ownSkies);
    }

    public CategorySettings withOnlyGroups(boolean value) {
        return new CategorySettings(appearance, removeTint, value, rules, sky, itemBits, teams, ownSkies);
    }

    public CategorySettings withRules(List<Rule> value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, value, sky, itemBits, teams, ownSkies);
    }

    public SkyDesign sky() { return sky; }

    public CategorySettings withSky(SkyDesign value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, value, itemBits, teams, ownSkies);
    }

    public boolean itemBits() { return itemBits; }

    public CategorySettings withItemBits(boolean value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, value, teams, ownSkies);
    }

    public Teams teams() { return teams; }

    public CategorySettings withTeams(Teams value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, itemBits, value, ownSkies);
    }

    public OwnSkies ownSkies() { return ownSkies; }

    public CategorySettings withOwnSkies(OwnSkies value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, itemBits, teams, value);
    }

    public CategorySettings withRule(int index, Rule r) {
        List<Rule> next = new ArrayList<Rule>(rules);
        next.set(index, r);
        return withRules(next);
    }

    public CategorySettings withRuleAt(int index, Rule r) {
        List<Rule> next = new ArrayList<Rule>(rules);
        next.add(index, r);
        return withRules(next);
    }

    public CategorySettings withoutRule(int index) {
        List<Rule> next = new ArrayList<Rule>(rules);
        next.remove(index);
        return withRules(next);
    }

    public CategorySettings withPatternIn(int index, String pattern) {
        List<Rule> next = new ArrayList<Rule>();
        for (int i = 0; i < rules.size(); i++) {
            List<String> p = new ArrayList<String>(rules.get(i).patterns());
            p.remove(pattern);
            if (i == index) p.add(pattern);
            next.add(rules.get(i).withPatterns(p));
        }
        return withRules(next);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof CategorySettings)) return false;
        CategorySettings c = (CategorySettings) o;
        return c.removeTint == removeTint && c.onlyGroups == onlyGroups && c.appearance.equals(appearance) && c.rules.equals(rules)
                && c.sky.equals(sky) && c.itemBits == itemBits && c.teams.equals(teams) && c.ownSkies.equals(ownSkies);
    }

    @Override
    public int hashCode() {
        return (((appearance.hashCode() * 31 + rules.hashCode()) * 31 + sky.hashCode()) * 31 + teams.hashCode()) * 31
                + (removeTint ? 1 : 0) + (onlyGroups ? 2 : 0) + (itemBits ? 4 : 0) + ownSkies.hashCode() * 8;
    }
}
