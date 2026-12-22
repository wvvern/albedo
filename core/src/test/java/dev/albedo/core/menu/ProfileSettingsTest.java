package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyPresets;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileSettingsTest {
    private static final Profile VANILLA = new Profile("x", new java.util.EnumMap<>(Category.class), Profile.defaultToggles());

    private static List<String> working(Profile p, String place) {
        List<String> out = new ArrayList<String>();
        for (Setting<?> s : ProfileSettings.all()) if (s.id().startsWith(place + ".") && s.works(p)) out.add(s.id());
        return out;
    }

    @SuppressWarnings("unchecked")
    private static <T> T other(T value) {
        if (value instanceof Boolean) return (T) (Boolean) !(Boolean) value;
        if (value instanceof Integer) return (T) (Integer) ((Integer) value == 7 ? 8 : 7);
        if (value instanceof Double) return (T) (Double) ((Double) value == 7 ? 8.0 : 7.0);
        Object[] all = value == Style.VANILLA ? new Object[]{Style.HIDE} : value == Style.TINT ? new Object[]{Style.FLAT}
                : value instanceof Style ? new Object[]{Style.VANILLA} : value.getClass().getEnumConstants();
        for (Object o : all) if (o != value) return (T) o;
        throw new AssertionError(value);
    }

    private static <T> void goesThrough(Setting<T> s, Profile p) {
        T before = s.get(p), next = other(before);
        Profile changed = s.with(p, next);
        assertEquals(next, s.get(changed), s.id());
        assertEquals(p, s.with(changed, before), s.id() + " changes only itself");
        for (Setting<?> o : ProfileSettings.all()) {
            if (o != s && !isOpacityOf(o, s) && !isOpacityOf(s, o)) assertEquals(o.get(p), o.get(changed), s.id() + " and " + o.id());
        }
    }

    private static boolean isOpacityOf(Setting<?> opacity, Setting<?> color) {
        return opacity.id().endsWith(".opacity") && color.id().equals(opacity.id().replace(".opacity", ".color"));
    }

    @Test
    void eachSettingReadsAndChangesOnlyItsOwnValue() {
        for (Profile p : Presets.all().values()) for (Setting<?> s : ProfileSettings.all()) if (!s.id().endsWith(".style")) goesThrough(s, p);
        for (Setting<?> s : ProfileSettings.all()) goesThrough(s, Presets.all().get("minimal"));
    }

    @Test
    void aSwitchThatHidesKeepsTheMeaningOfTheFile() {
        for (Toggle t : Toggle.values()) {
            if (!t.defaultOn) continue;
            @SuppressWarnings("unchecked")
            Setting<Boolean> hide = (Setting<Boolean>) ProfileSettings.byId("world." + t.key);
            assertFalse(hide.get(VANILLA), t.key);
            Profile old = ConfigCodec.decode("{\"activeProfile\": \"x\", \"profiles\": {\"x\": {\"" + t.key + "\": false}}}").activeProfile();
            assertFalse(old.is(t), t.key);
            assertTrue(hide.get(old), t.key);
            assertTrue(hide.with(old, false).is(t), t.key);
            assertTrue(ConfigCodec.encodeProfileFile(hide.with(VANILLA, true)).contains("\"" + t.key + "\": false"), t.key);
        }
    }

    @Test
    void everySwitchHasASetting() {
        assertEquals(Toggle.values().length, working(VANILLA, "world").size());
    }

    @Test
    void aPageHasOnlyTheSettingsThatChangeSomething() {
        assertEquals(Arrays.asList("blocks.style", "blocks.biome_colors"), working(VANILLA, "blocks"));
        Profile flat = Presets.all().get("quake-white");
        assertEquals(Arrays.asList("blocks.style", "blocks.color", "blocks.opacity", "blocks.outline", "blocks.raised_edge", "blocks.see_through",
                "blocks.rainbow", "blocks.biome_colors"), working(flat, "blocks"));
        Profile mobs = flat.with(Category.ENTITIES, flat.get(Category.ENTITIES).withStyle(Appearance.Mode.RECOLOR));
        assertEquals(Arrays.asList("mobs.style", "mobs.color", "mobs.opacity", "mobs.detail", "mobs.original_colors", "mobs.original_shading",
                "mobs.see_through"), working(mobs, "mobs"));
        assertEquals(Arrays.asList("sky.color"), working(flat, "sky"));
        assertEquals(Arrays.asList("clouds.style"), working(flat, "clouds"));
        assertEquals(Arrays.asList("teams.on"), working(flat, "teams"));
        Profile prismatic = Presets.all().get("prismatic");
        assertTrue(working(prismatic, "blocks").contains("blocks.rainbow_on"));
        assertTrue(working(prismatic, "sky").contains("sky.turning"));
        assertTrue(working(prismatic, "sky").contains("sky.speed"), "Meteors turns by default");
    }

    private static Skies.Choice choice(Profile p, Skies.Kind kind, String name) {
        for (Skies.Choice c : Skies.of(p)) if (c.kind() == kind && (name == null || name.equals(c.name()))) return c;
        throw new AssertionError(kind + " " + name);
    }

    private static Profile choose(Profile p, Skies.Kind kind, String name) { return Skies.choose(p, choice(p, kind, name)); }

    private static Profile withLayers(Profile p, SkyDesign sky) { return p.with(Category.SKY, p.get(Category.SKY).withSky(sky)); }

    private static List<String> own(Profile p) {
        List<String> out = new ArrayList<String>();
        for (Skies.Choice c : Skies.of(p)) if (c.kind() == Skies.Kind.OWN) out.add(c.design().layers().size() + (c.chosen() ? "*" : ""));
        return out;
    }

    @Test
    void theSkyOfThePlayerIsNeverLost() {
        Profile p = choose(Presets.all().get("quake-white").renamed("mine"), Skies.Kind.READY, "dusk");
        assertEquals(SkyPresets.DUSK, p.get(Category.SKY).sky());
        assertTrue(choice(p, Skies.Kind.READY, "dusk").chosen());
        assertEquals(Arrays.asList(), own(p));
        p = withLayers(p, p.get(Category.SKY).sky().withoutLayer(0));
        assertEquals(Arrays.asList("3*"), own(p));
        p = choose(p, Skies.Kind.VANILLA, null);
        assertEquals(Arrays.asList("3"), own(p));
        p = choose(p, Skies.Kind.READY, "trails");
        p = withLayers(p, p.get(Category.SKY).sky().withoutLayer(1));
        assertEquals(Arrays.asList("3", "1*"), own(p));
        Profile first = choose(p, Skies.Kind.OWN, null);
        assertEquals(Arrays.asList("3*", "1"), own(first), "each keeps its number");
        assertEquals(Arrays.asList("3", "1"), own(choose(first, Skies.Kind.ONE_COLOR, null)));
        assertEquals(first, Skies.choose(first, choice(first, Skies.Kind.OWN, null)));
    }

    @Test
    void theSkyOfTheBaseHasItsNameAndAReadySkyItsOwnTurning() {
        Profile mine = Presets.all().get("blue-hour").renamed("mine");
        Skies.Choice base = choice(mine, Skies.Kind.BASE, "blue-hour");
        assertTrue(base.chosen());
        assertFalse(Skies.isOwn(mine));
        Profile still = withLayers(mine, mine.get(Category.SKY).sky().withTurning(SkyTurning.DEFAULT.withAmount(40)));
        assertFalse(Skies.isOwn(still), "the same layers are the same sky");
        for (SkyPresets.Preset before : SkyPresets.all()) {
            for (SkyPresets.Preset sky : SkyPresets.all()) {
                Profile p = choose(choose(still, Skies.Kind.READY, before.key()), Skies.Kind.READY, sky.key());
                assertEquals(sky.design(), p.get(Category.SKY).sky(), sky.key() + " after " + before.key());
            }
        }
        for (String name : new String[]{"prismatic", "totality"}) {
            Profile p = Presets.all().get(name);
            assertEquals(Skies.Kind.READY, Skies.chosen(p).kind(), name);
            for (Skies.Choice c : Skies.of(p)) assertNotEquals(Skies.Kind.BASE, c.kind(), "the sky of " + name + " is there once");
        }
    }
}
