package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/** Every setting of a profile except the exceptions, the choice of a sky, and its layers. */
public final class ProfileSettings {
    private static final List<String> TEAMS = Setting.path("players", "teams"), SKY = Setting.path("sky"), MOTION = Setting.path("sky", "motion"),
            WORLD = Setting.path("world");
    /** The switches in the order of the page World. */
    private static final Toggle[] SWITCHES = {Toggle.FULLBRIGHT, Toggle.SHADING, Toggle.FOLIAGE, Toggle.NAME_TAGS, Toggle.ARMOR, Toggle.CAPE,
        Toggle.SHADOWS, Toggle.SCOREBOARD, Toggle.TITLES, Toggle.ACTION_BAR, Toggle.BOSS_BARS};

    private static final Map<String, Setting<?>> BY_ID = new LinkedHashMap<String, Setting<?>>();

    static {
        for (Category c : Places.ALL) {
            if (c == Category.CLOUDS) sky();
            if (c != Category.SKY) add(style(c));
            for (LookSetting<?> s : LookSetting.of(c)) add(s.in(c));
            if (c == Category.BLOCKS || c == Category.FLUIDS) {
                add(new Setting<Boolean>(Places.path(c), Places.id(c) + ".biome_colors", "albedo.look.biome_colors",
                        p -> !p.get(c).removeTint(), (p, v) -> p.with(c, p.get(c).withRemoveTint(!v)), p -> true));
            }
            if (c == Category.PARTICLES) {
                add(new Setting<Boolean>(Places.path(c), "particles.bits", "albedo.particles.bits",
                        p -> p.get(c).itemBits(), (p, v) -> p.with(c, p.get(c).withItemBits(v)), p -> true));
            }
            if (c == Category.PLAYERS) teams();
        }
        for (Toggle t : SWITCHES) {
            add(new Setting<Boolean>(WORLD, "world." + t.key, "albedo.world." + t.name().toLowerCase(Locale.ROOT),
                    p -> p.is(t), (p, v) -> p.with(t, v), p -> true));
        }
    }

    private ProfileSettings() {}

    /** In the order of the menu. */
    public static List<Setting<?>> all() { return Collections.unmodifiableList(new ArrayList<Setting<?>>(BY_ID.values())); }

    public static List<Setting<?>> on(List<String> path) {
        List<Setting<?>> out = new ArrayList<Setting<?>>();
        for (Setting<?> s : BY_ID.values()) if (s.path().equals(path)) out.add(s);
        return out;
    }

    public static Setting<?> byId(String id) { return BY_ID.get(id); }

    private static void add(Setting<?> s) {
        if (BY_ID.put(s.id(), s) != null) throw new IllegalStateException(s.id());
    }

    private static Setting<Style> style(Category c) {
        String text = c == Category.CLOUDS || c == Category.WEATHER ? Places.text(c) : "albedo.look.style";
        return new Setting<Style>(Places.path(c), Places.id(c) + ".style", text, p -> Style.of(p.get(c)), (p, v) -> p.with(c, v.in(p.get(c))),
                p -> true);
    }

    private static void teams() {
        Predicate<Profile> on = p -> teams(p).isOn(), tint = p -> teams(p).isOn() && teams(p).look().mode() == Appearance.Mode.RECOLOR;
        team("on", Teams::isOn, Teams::withOn, p -> true);
        team("who", Teams::who, Teams::withWho, on);
        for (TeamColor c : TeamColor.values()) {
            team(c.key() + ".color", t -> t.color(c), (t, v) -> t.withColor(c, v), on);
            team(c.key() + ".on", t -> t.has(c), (t, v) -> t.with(c, v), on);
        }
        team("style", t -> Style.of(t.look().mode()), (t, v) -> t.withLook(t.look().withMode(
                v == Style.FLAT ? Appearance.Mode.SOLID : Appearance.Mode.RECOLOR)), on);
        for (LookSetting<Integer> s : Arrays.asList(LookSetting.DETAIL, LookSetting.ORIGINAL_COLORS, LookSetting.ORIGINAL_SHADING)) {
            team(s.id(), t -> s.get(t.look()), (t, v) -> t.withLook(s.with(t.look(), v)), tint);
        }
        for (Teams.Part part : Teams.Part.values()) team(part.key(), t -> t.has(part), (t, v) -> t.with(part, v), on);
    }

    private static Teams teams(Profile p) { return p.get(Category.PLAYERS).teams(); }

    private static <T> void team(String id, Function<Teams, T> get, BiFunction<Teams, T, Teams> with, Predicate<Profile> works) {
        add(new Setting<T>(TEAMS, "teams." + id, "albedo.teams." + id, p -> get.apply(teams(p)),
                (p, v) -> p.with(Category.PLAYERS, p.get(Category.PLAYERS).withTeams(with.apply(teams(p), v))), works));
    }

    private static void sky() {
        Predicate<Profile> layers = p -> p.get(Category.SKY).style() == Appearance.Mode.LAYERS;
        Predicate<Profile> sharp = p -> layers.test(p) && sky(p).render() == SkyDesign.Render.SHARP;
        Predicate<Profile> turns = p -> layers.test(p) && sky(p).turning().turns(), still = p -> layers.test(p) && !sky(p).turning().turns();
        sky(SKY, "celestial", SkyDesign::celestial, SkyDesign::withCelestial, layers);
        sky(SKY, "light", SkyDesign::light, SkyDesign::withLight, layers);
        sky(SKY, "quality", SkyDesign::render, SkyDesign::withRender, layers);
        sky(SKY, "rays", SkyDesign::spikes, SkyDesign::withSpikes, sharp);
        sky(SKY, "below", SkyDesign::extent, SkyDesign::withExtent, still);
        turning("turning", SkyTurning::amount, SkyTurning::withAmount, layers);
        turning("speed", SkyTurning::speed, SkyTurning::withSpeed, turns);
        turning("clock", SkyTurning::clock, SkyTurning::withClock, turns);
        turning("direction", SkyTurning::direction, SkyTurning::withDirection, turns);
        turning("trails", SkyTurning::trails, SkyTurning::withTrails, turns);
        turning("trail_light", SkyTurning::trailLight, SkyTurning::withTrailLight, p -> turns.test(p) && sky(p).turning().trails() > 0);
        turning("pole", SkyTurning::pole, SkyTurning::withPole, turns);
        turning("pole_height", SkyTurning::poleHeight, SkyTurning::withPoleHeight, turns);
    }

    private static SkyDesign sky(Profile p) { return p.get(Category.SKY).sky(); }

    static Profile withSky(Profile p, SkyDesign sky) { return p.with(Category.SKY, p.get(Category.SKY).withSky(sky)); }

    private static <T> void turning(String id, Function<SkyTurning, T> get, BiFunction<SkyTurning, T, SkyTurning> with, Predicate<Profile> works) {
        sky(MOTION, id, d -> get.apply(d.turning()), (d, v) -> d.withTurning(with.apply(d.turning(), v)), works);
    }

    private static <T> void sky(List<String> path, String id, Function<SkyDesign, T> get, BiFunction<SkyDesign, T, SkyDesign> with,
                                Predicate<Profile> works) {
        add(new Setting<T>(path, "sky." + id, "albedo.sky." + id, p -> get.apply(sky(p)), (p, v) -> withSky(p, with.apply(sky(p), v)), works));
    }
}
