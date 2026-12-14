package dev.albedo.core.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The look of players whose team has a color, as an immutable value: one look in the color of each team, and whom it changes. */
public final class Teams {
    public enum Who implements FileKey { ALL, ENEMIES, OTHERS }

    /** What a player wears, where the elytra belongs to the armor as in {@link Toggle#ARMOR}. */
    public enum Part implements FileKey { SKIN, ARMOR, CAPE }

    public static final List<Appearance.Mode> MODES = Collections.unmodifiableList(
            Arrays.asList(Appearance.Mode.RECOLOR, Appearance.Mode.SOLID));
    static final Appearance DEFAULT_LOOK = Appearance.of(Appearance.Mode.RECOLOR);
    public static final Teams OFF = new Teams(false, DEFAULT_LOOK, Who.ALL, EnumSet.allOf(Part.class),
            Collections.<TeamColor>emptySet(), Collections.<TeamColor, Integer>emptyMap());

    private final boolean on;
    private final Appearance look;
    private final Who who;
    private final Set<Part> parts;
    private final Set<TeamColor> skipped;
    /** Only the colors that differ from the color of the game. */
    private final Map<TeamColor, Integer> colors;

    Teams(boolean on, Appearance look, Who who, Set<Part> parts, Set<TeamColor> skipped, Map<TeamColor, Integer> colors) {
        this.on = on;
        this.look = look;
        this.who = who;
        this.parts = Collections.unmodifiableSet(parts);
        this.skipped = Collections.unmodifiableSet(skipped);
        EnumMap<TeamColor, Integer> own = new EnumMap<TeamColor, Integer>(TeamColor.class);
        for (Map.Entry<TeamColor, Integer> c : colors.entrySet()) if (c.getValue() != c.getKey().argb) own.put(c.getKey(), c.getValue());
        this.colors = Collections.unmodifiableMap(own);
    }

    public boolean isOn() { return on; }

    /** The look of all teams, whose color has no meaning. */
    public Appearance look() { return look; }

    public Who who() { return who; }

    public boolean has(Part part) { return parts.contains(part); }

    public boolean has(TeamColor team) { return !skipped.contains(team); }

    public int color(TeamColor team) {
        Integer own = colors.get(team);
        return own == null ? team.argb : own;
    }

    public Appearance lookOf(TeamColor team) { return look.withColor(color(team)); }

    /**
     * The team color whose look a player gets, or null for the normal look.
     *
     * @param team the color of the player's team, or null
     * @param own the color of the team of the player at this computer, or null
     * @param self whether both are the same player
     */
    public TeamColor shown(TeamColor team, TeamColor own, boolean self) {
        if (!on || team == null || !has(team) || self && who != Who.ALL) return null;
        // Servers make many teams of one color to sort the player list, so the color tells the sides apart.
        return who == Who.ENEMIES && team == own ? null : team;
    }

    public Teams withOn(boolean value) { return new Teams(value, look, who, parts, skipped, colors); }

    public Teams withLook(Appearance value) { return new Teams(on, value, who, parts, skipped, colors); }

    public Teams withWho(Who value) { return new Teams(on, look, value, parts, skipped, colors); }

    public Teams with(Part part, boolean value) { return new Teams(on, look, who, with(Part.class, parts, part, value), skipped, colors); }

    public Teams with(TeamColor team, boolean value) {
        return new Teams(on, look, who, parts, with(TeamColor.class, skipped, team, !value), colors);
    }

    public Teams withColor(TeamColor team, int argb) {
        Map<TeamColor, Integer> next = new EnumMap<TeamColor, Integer>(TeamColor.class);
        next.putAll(colors);
        next.put(team, argb);
        return new Teams(on, look, who, parts, skipped, next);
    }

    private static <E extends Enum<E>> Set<E> with(Class<E> type, Set<E> set, E value, boolean in) {
        EnumSet<E> next = EnumSet.noneOf(type);
        next.addAll(set);
        if (in) next.add(value);
        else next.remove(value);
        return next;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Teams)) return false;
        Teams t = (Teams) o;
        return t.on == on && t.look.equals(look) && t.who == who && t.parts.equals(parts) && t.skipped.equals(skipped)
                && t.colors.equals(colors);
    }

    @Override
    public int hashCode() { return Objects.hash(on, look, who, parts, skipped, colors); }
}
