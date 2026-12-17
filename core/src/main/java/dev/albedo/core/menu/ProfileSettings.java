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

public final class ProfileSettings {
    private static final Toggle[] SWITCHES = {Toggle.FULLBRIGHT, Toggle.SHADING, Toggle.SHADOWS, Toggle.FOLIAGE, Toggle.ARMOR, Toggle.CAPE,
        Toggle.NAME_TAGS, Toggle.TITLES, Toggle.ACTION_BAR, Toggle.BOSS_BARS, Toggle.SCOREBOARD};

    private static final Map<String, Setting<?>> BY_ID = new LinkedHashMap<String, Setting<?>>();

    static {
        for (Category category : Places.ALL) {
            if (category == Category.CLOUDS) sky();
            if (category != Category.SKY) add(style(category));
            for (LookSetting<?> setting : LookSetting.of(category)) add(setting.in(category));
            if (category == Category.BLOCKS || category == Category.FLUIDS) {
                add(new Setting<Boolean>(Places.id(category) + ".biome_colors", "albedo.look.biome_colors",
                        profile -> !profile.get(category).removeTint(),
                        (profile, val) -> profile.with(category, profile.get(category).withRemoveTint(!val)), profile -> true));
            }
            if (category == Category.PARTICLES) {
                add(new Setting<Boolean>("particles.bits", "albedo.particles.bits",
                        profile -> profile.get(category).itemBits(),
                        (profile, val) -> profile.with(category, profile.get(category).withItemBits(val)), profile -> true));
            }
            if (category == Category.PLAYERS) teams();
        }
        for (Toggle toggle : SWITCHES) {
            boolean hides = toggle.defaultOn;
            add(new Setting<Boolean>("world." + toggle.key, "albedo.world." + (hides ? "hide_" : "") + toggle.name().toLowerCase(Locale.ROOT),
                    profile -> profile.is(toggle) != hides, (profile, val) -> profile.with(toggle, val != hides), profile -> true));
        }
    }

    private ProfileSettings() {}

    public static List<Setting<?>> all() { return Collections.unmodifiableList(new ArrayList<Setting<?>>(BY_ID.values())); }

    public static Setting<?> byId(String id) { return BY_ID.get(id); }

    private static void add(Setting<?> setting) {
        if (BY_ID.put(setting.id(), setting) != null) throw new IllegalStateException(setting.id());
    }

    private static Setting<Style> style(Category category) {
        String text = category == Category.CLOUDS || category == Category.WEATHER ? Places.text(category) : "albedo.look.style";
        return new Setting<Style>(Places.id(category) + ".style", text, profile -> Style.of(profile.get(category)),
                (profile, val) -> profile.with(category, val.in(profile.get(category))), profile -> true);
    }

    private static void teams() {
        Predicate<Profile> on = profile -> teams(profile).isOn();
        Predicate<Profile> tint = profile -> teams(profile).isOn() && teams(profile).look().mode() == Appearance.Mode.RECOLOR;
        team("on", Teams::isOn, Teams::withOn, profile -> true);
        team("who", Teams::who, Teams::withWho, on);
        for (TeamColor color : TeamColor.values()) {
            team(color.key() + ".color", Texts.team(color), teams -> teams.color(color), (teams, val) -> teams.withColor(color, val), on);
            team(color.key() + ".on", Texts.team(color), teams -> teams.has(color), (teams, val) -> teams.with(color, val), on);
        }
        team("style", teams -> Style.of(teams.look().mode()), (teams, val) -> teams.withLook(teams.look().withMode(
                val == Style.FLAT ? Appearance.Mode.SOLID : Appearance.Mode.RECOLOR)), on);
        for (LookSetting<Integer> setting : Arrays.asList(LookSetting.DETAIL, LookSetting.ORIGINAL_COLORS, LookSetting.ORIGINAL_SHADING)) {
            team(setting.id(), teams -> setting.get(teams.look()), (teams, val) -> teams.withLook(setting.with(teams.look(), val)), tint);
        }
        for (Teams.Part part : Teams.Part.values()) team(part.key(), teams -> teams.has(part), (teams, val) -> teams.with(part, val), on);
    }

    private static Teams teams(Profile profile) { return profile.get(Category.PLAYERS).teams(); }

    private static <T> void team(String id, Function<Teams, T> get, BiFunction<Teams, T, Teams> with, Predicate<Profile> works) {
        team(id, "albedo.teams." + id, get, with, works);
    }

    private static <T> void team(String id, String text, Function<Teams, T> get, BiFunction<Teams, T, Teams> with, Predicate<Profile> works) {
        add(new Setting<T>("teams." + id, text, profile -> get.apply(teams(profile)),
                (profile, val) -> profile.with(Category.PLAYERS, profile.get(Category.PLAYERS).withTeams(with.apply(teams(profile), val))), works));
    }

    private static void sky() {
        Predicate<Profile> layers = profile -> profile.get(Category.SKY).style() == Appearance.Mode.LAYERS;
        Predicate<Profile> sharp = profile -> layers.test(profile) && sky(profile).render() == SkyDesign.Render.SHARP;
        Predicate<Profile> turns = profile -> layers.test(profile) && sky(profile).turning().turns();
        Predicate<Profile> still = profile -> layers.test(profile) && !sky(profile).turning().turns();
        sky("celestial", SkyDesign::celestial, SkyDesign::withCelestial, layers);
        sky("light", SkyDesign::light, SkyDesign::withLight, layers);
        sky("below", SkyDesign::extent, SkyDesign::withExtent, still);
        sky("quality", SkyDesign::render, SkyDesign::withRender, layers);
        sky("rays", SkyDesign::spikes, SkyDesign::withSpikes, sharp);
        turning("turning", SkyTurning::turns, (turning, on) -> turning.withAmount(on ? SkyTurning.FULL_AMOUNT : 0), layers);
        turning("speed", turning -> turning.turns() ? turning.turnsPerDay() : turning.speed(),
                (turning, val) -> turning.turns() ? turning.withTurnsPerDay(val) : turning.withSpeed((int) Math.round(val)), turns);
        turning("direction", SkyTurning::direction, SkyTurning::withDirection, turns);
        turning("clock", SkyTurning::clock, SkyTurning::withClock, turns);
        turning("trails", SkyTurning::trails, SkyTurning::withTrails, turns);
        turning("trail_light", SkyTurning::trailLight, SkyTurning::withTrailLight,
                profile -> turns.test(profile) && sky(profile).turning().trails() > 0);
        turning("pole", SkyTurning::pole, SkyTurning::withPole, turns);
        turning("pole_height", SkyTurning::poleHeight, SkyTurning::withPoleHeight, turns);
    }

    private static SkyDesign sky(Profile profile) { return profile.get(Category.SKY).sky(); }

    static Profile withSky(Profile profile, SkyDesign sky) { return profile.with(Category.SKY, profile.get(Category.SKY).withSky(sky)); }

    private static <T> void turning(String id, Function<SkyTurning, T> get, BiFunction<SkyTurning, T, SkyTurning> with, Predicate<Profile> works) {
        sky(id, design -> get.apply(design.turning()), (design, val) -> design.withTurning(with.apply(design.turning(), val)), works);
    }

    private static <T> void sky(String id, Function<SkyDesign, T> get, BiFunction<SkyDesign, T, SkyDesign> with, Predicate<Profile> works) {
        add(new Setting<T>("sky." + id, "albedo.sky." + id, profile -> get.apply(sky(profile)),
                (profile, val) -> withSky(profile, with.apply(sky(profile), val)), works));
    }
}
