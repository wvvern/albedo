package dev.albedo.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/**
 * One category's immutable global look, switches and ordered groups (first match wins), where a group overrides the
 * global look for its members and a group set to {@link Appearance.Mode#ORIGINAL} excludes them.
 */
public final class CategorySettings {
    public static final CategorySettings UNTOUCHED = new CategorySettings(Appearance.ORIGINAL, false, false, Collections.<Rule>emptyList());
    /** Colors handed to new groups in turn, so each new group stands out. */
    private static final int[] GROUP_COLORS = {0xFF6D4C41, 0xFF43A047, 0xFF1E88E5, 0xFFE53935, 0xFFFDD835, 0xFF8E24AA};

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

    /** The style of each texture without a group: that of the category, or vanilla while only the groups change. */
    public Appearance.Mode style() {
        return onlyGroups ? Appearance.Mode.ORIGINAL : appearance.mode();
    }

    /** Sets {@link #style}, where vanilla keeps the look of the category for the groups that take some of it. */
    public CategorySettings withStyle(Appearance.Mode mode) {
        if (mode == style()) return this;
        if (mode == Appearance.Mode.ORIGINAL && !rules.isEmpty()) return withOnlyGroups(true);
        return withOnlyGroups(false).withAppearance(appearance.withMode(mode));
    }

    /** Takes all groups away and changes no other texture. */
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

    /** Preserved even when another sky mode is active so switching back restores the layers. */
    public SkyDesign sky() { return sky; }

    public CategorySettings withSky(SkyDesign value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, value, itemBits, teams, ownSkies);
    }

    /** Whether the bits of items and blocks (snowball hits, crumbs, block breaking) take the look of this category, for particles only. */
    public boolean itemBits() { return itemBits; }

    public CategorySettings withItemBits(boolean value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, value, teams, ownSkies);
    }

    /** The look of players by the color of their team, for players only. */
    public Teams teams() { return teams; }

    public CategorySettings withTeams(Teams value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, itemBits, value, ownSkies);
    }

    /** The custom skies that do not show now, for the sky only. */
    public OwnSkies ownSkies() { return ownSkies; }

    public CategorySettings withOwnSkies(OwnSkies value) {
        return new CategorySettings(appearance, removeTint, onlyGroups, rules, sky, itemBits, teams, value);
    }

    public Rule newGroup(String name, List<String> patterns) {
        if (onlyGroups) return new Rule(name, patterns, appearance, true);
        Appearance look = appearance.withMode(Appearance.Mode.SOLID).withColor(GROUP_COLORS[rules.size() % GROUP_COLORS.length]);
        return new Rule(name, patterns, look, EnumSet.of(Appearance.Field.MODE, Appearance.Field.COLOR));
    }

    public CategorySettings withRule(int index, Rule r) {
        List<Rule> next = new ArrayList<Rule>(rules);
        next.set(index, r);
        return withRules(next);
    }

    /** Inserts at {@code index}; earlier groups win, so 0 is the highest priority. */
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

    public CategorySettings withRuleMoved(int index, int by) {
        List<Rule> next = new ArrayList<Rule>(rules);
        Collections.swap(next, index, index + by);
        return withRules(next);
    }

    /** Adds {@code pattern} to group {@code index}; the same pattern in any other group moves here. */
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

    /**
     * A group whose look would mean nothing under the other scope ("vanilla" when only groups change, "global look"
     * when everything changes) blocks switching scope; returns it, or null if switching is safe.
     */
    public Rule blocksScopeSwitch() {
        for (Rule r : rules) {
            if (onlyGroups ? r.usesGlobalLook() : !r.usesGlobalLook() && r.lookIn(appearance).isOriginal()) return r;
        }
        return null;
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
