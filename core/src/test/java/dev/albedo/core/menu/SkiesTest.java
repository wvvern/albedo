package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkiesTest {
    private static final Profile BLUE = Presets.all().get("blue-hour").renamed("mine"), PASTEL = Presets.all().get("pastel").renamed("mine");

    private static Profile choose(Profile p, Skies.Kind kind, String name, int own) {
        for (Skies.Choice c : Skies.of(p)) {
            if (c.kind() == kind && c.own() == own && (name == null || name.equals(c.name()))) return Skies.choose(p, c);
        }
        throw new AssertionError(kind + " " + name);
    }

    private static Profile more(Profile p, SkyLayer.Kind kind) {
        return ProfileSettings.withSky(p, p.get(Category.SKY).sky().withAdded(kind));
    }

    private static List<SkyDesign> own(Profile p) {
        List<SkyDesign> own = new ArrayList<SkyDesign>();
        for (Skies.Choice c : Skies.of(p)) if (c.kind() == Skies.Kind.OWN) own.add(c.design());
        return own;
    }

    @Test
    void onlyAChangeOfAReadyMadeSkyMakesAnotherCustomOne() {
        Profile p = more(choose(BLUE, Skies.Kind.READY, "galaxy", 0), SkyLayer.Kind.GLOW);
        p = more(choose(p, Skies.Kind.READY, "dusk", 0), SkyLayer.Kind.GLOW);
        assertEquals(2, own(p).size());
        SkyDesign second = own(p).get(1);
        p = more(choose(p, Skies.Kind.OWN, null, 0), SkyLayer.Kind.BLUR);
        assertEquals(2, own(p).size());
        assertEquals(p.get(Category.SKY).sky(), own(p).get(0));
        assertEquals(second, own(p).get(1));
    }

    @Test
    void choosingTheShownReadyMadeSkyAgainGivesItsLightBack() {
        Profile p = choose(BLUE, Skies.Kind.READY, "dusk", 0);
        SkyDesign dusk = p.get(Category.SKY).sky();
        assertSame(p, choose(p, Skies.Kind.READY, "dusk", 0));
        Profile dark = ProfileSettings.withSky(p, dusk.withLight(SkyDesign.Light.DAY_NIGHT));
        assertEquals(p, choose(dark, Skies.Kind.READY, "dusk", 0));
    }

    @Test
    void theSkyOfTheBaseComesAfterACustomOneThatIsTakenAway() {
        Profile p = more(choose(BLUE, Skies.Kind.READY, "galaxy", 0), SkyLayer.Kind.GLOW);
        p = more(choose(p, Skies.Kind.READY, "dusk", 0), SkyLayer.Kind.GLOW);
        SkyDesign second = own(p).get(1);
        p = Skies.removed(choose(p, Skies.Kind.OWN, null, 0));
        assertEquals(BLUE.get(Category.SKY).sky(), p.get(Category.SKY).sky());
        assertEquals(1, own(p).size());
        assertEquals(second, own(p).get(0));
        assertFalse(Skies.isOwn(p));
        assertSame(p, Skies.removed(p), "a ready-made sky stays");
    }

    @Test
    void withoutASkyOfTheBaseTheGameHasItsOwnAgain() {
        Profile alone = new Profile("alone", PASTEL.configured(), Profile.defaultToggles());
        Profile p = more(choose(alone, Skies.Kind.READY, "galaxy", 0), SkyLayer.Kind.GLOW);
        assertTrue(Skies.isOwn(p));
        p = Skies.removed(p);
        assertEquals(Appearance.Mode.ORIGINAL, p.get(Category.SKY).style());
        assertTrue(own(p).isEmpty());
    }

    @Test
    void namedSkiesRoundTripThroughConfigAndMarkBaseChanged() {
        Profile base = Presets.all().get("blue-hour");
        Profile copied = Skies.copied(BLUE, "Night Ops");
        assertTrue(Skies.isOwn(copied));
        assertTrue(Skies.changed(copied, base), "renaming/copying base sky marks it changed for Reset");
        assertEquals("Night Ops", copied.get(Category.SKY).sky().name());
        assertEquals("", copied.get(Category.SKY).sky().baked().name(), "renaming never triggers GPU rebake");
        Config saved = Config.defaults().withProfile(copied).withActiveProfile(copied.name());
        Config loaded = ConfigCodec.decode(ConfigCodec.encode(saved));
        assertEquals("Night Ops", loaded.activeProfile().get(Category.SKY).sky().name());
    }
}
