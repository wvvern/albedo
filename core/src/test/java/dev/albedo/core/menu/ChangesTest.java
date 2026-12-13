package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.SkyTurning;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChangesTest {
    private static final Profile WHITE = Presets.all().get("quake-white").renamed("mine"), HOUR = Presets.all().get("blue-hour").renamed("mine");

    private static List<String> ids(List<Change> changes) {
        List<String> out = new ArrayList<String>();
        for (Change c : changes) out.add(c.id());
        return out;
    }

    private static List<String> ids(Profile p) { return ids(Changes.of(p)); }

    @SuppressWarnings("unchecked")
    private static <T> Profile with(Profile p, String id, T value) { return ((Setting<T>) ProfileSettings.byId(id)).with(p, value); }

    private static Profile withRules(Profile p, List<Rule> rules) {
        return p.with(Category.BLOCKS, p.get(Category.BLOCKS).withRules(rules));
    }

    @Test
    void aCopyOfABuiltInProfileHasNoChanges() {
        for (Profile p : Presets.all().values()) {
            assertEquals(Collections.<String>emptyList(), ids(p));
            assertEquals(Collections.<String>emptyList(), ids(p.renamed("mine")));
        }
    }

    @Test
    void eachSettingIsOneChangeThatGoesBackAlone() {
        Profile p = with(with(with(WHITE, "blocks.outline", 30), "world.scoreboard", false), "teams.on", true);
        p = with(p, "teams.red.color", 0xFF123456);
        assertEquals(Arrays.asList("blocks.outline", "teams.on", "teams.red.color", "world.scoreboard"), ids(p));
        Profile all = p;
        for (Change c : Changes.of(p)) {
            List<String> left = ids(p);
            left.remove(c.id());
            if (c.id().equals("teams.on")) left.remove("teams.red.color"); // without teams their colors change nothing
            assertEquals(left, ids(c.reset(p)));
            all = c.reset(all);
        }
        assertEquals(WHITE, all);
    }

    @Test
    void aSettingWithoutEffectIsNoChange() {
        assertEquals(Arrays.asList("blocks.style"), ids(with(with(WHITE, "blocks.color", 0xFF000000), "blocks.style", Style.VANILLA)));
    }

    @Test
    void aReadySkyIsOneChangeAndBringsItsOwnSettings() {
        Profile p = WHITE;
        for (Skies.Choice c : Skies.of(WHITE)) if ("nebula".equals(c.name())) p = Skies.choose(WHITE, c);
        assertEquals(Arrays.asList("sky"), ids(p));
        Profile turned = with(p, "sky.speed", 3);
        assertEquals(Arrays.asList("sky", "sky.speed"), ids(turned));
        assertEquals(p, Changes.of(turned).get(1).reset(turned));
        assertEquals(WHITE, Changes.of(turned).get(0).reset(turned));
    }

    @Test
    void theSkyOfTheBaseHasOnlyTheSettingsThatDiffer() {
        Profile p = with(HOUR, "sky.turning", HOUR.get(Category.SKY).sky().turning().amount() == 50 ? 60 : 50);
        assertEquals(Arrays.asList("sky.turning"), ids(p));
        Profile layers = p.with(Category.SKY, p.get(Category.SKY).withSky(p.get(Category.SKY).sky().withoutLayer(0)));
        assertEquals(Arrays.asList("sky", "sky.turning"), ids(layers));
        Profile back = Changes.of(layers).get(0).reset(layers);
        assertEquals(1, back.get(Category.SKY).ownSkies().skies().size(), "the own layers stay as a sky to choose");
        assertEquals(Collections.<String>emptyList(), ids(back));
        assertEquals(SkyTurning.class, Changes.base(ProfileSettings.byId("sky.clock"), p).getClass().getEnclosingClass());
    }

    @Test
    void exceptionsAreNewChangedRemovedOrInAnotherOrder() {
        List<Rule> base = HOUR.get(Category.BLOCKS).rules();
        CategorySettings cs = HOUR.get(Category.BLOCKS);
        Exceptions.At added = Exceptions.withTexture(Exceptions.added(HOUR, Category.BLOCKS), Category.BLOCKS, "dirt", "minecraft:dirt", 0xFF777777);
        assertEquals(Arrays.asList(Change.Kind.NEW_EXCEPTION), kinds(added.profile()));
        assertEquals("Dirt", Changes.of(added.profile()).get(0).name());

        Rule red = LookSetting.COLOR.with(cs, base.get(0), 0xFFFF0000);
        Profile changed = withRules(HOUR, replaced(base, 0, red));
        assertEquals(Arrays.asList(Change.Kind.EXCEPTION), kinds(changed));

        List<Rule> less = new ArrayList<Rule>(base);
        less.remove(1);
        assertEquals(Arrays.asList(Change.Kind.REMOVED_EXCEPTIONS), kinds(withRules(HOUR, less)));
        assertEquals(base.get(1).displayName(), Changes.of(withRules(HOUR, less)).get(0).name());

        List<Rule> order = new ArrayList<Rule>(base);
        Collections.swap(order, 0, 2);
        assertEquals(Arrays.asList(Change.Kind.ORDER), kinds(withRules(HOUR, order)));

        List<Rule> mixed = new ArrayList<Rule>(order);
        mixed.remove(1);
        mixed.add(1, ExceptionsTest.rule("Mine", "mine"));
        for (Profile p : new Profile[]{added.profile(), changed, withRules(HOUR, less), withRules(HOUR, order), withRules(HOUR, mixed),
            HOUR.with(Category.BLOCKS, cs.withoutRules())}) {
            Profile all = p;
            for (Change c : Changes.of(p)) all = c.reset(all);
            for (Change c : Changes.of(all)) all = c.reset(all); // an index can move when another one goes
            assertEquals(HOUR, all);
            assertEquals(HOUR, Changes.resetAll(p));
        }
        Change gone = Changes.of(HOUR.with(Category.BLOCKS, cs.withoutRules())).get(0);
        assertEquals(base.size(), gone.count());
    }

    private static List<Change.Kind> kinds(Profile p) {
        List<Change.Kind> out = new ArrayList<Change.Kind>();
        for (Change c : Changes.of(p)) out.add(c.kind());
        return out;
    }

    private static List<Rule> replaced(List<Rule> rules, int at, Rule next) {
        List<Rule> out = new ArrayList<Rule>(rules);
        out.set(at, next);
        return out;
    }

    @Test
    void theNewestChangeIsFirst() {
        ChangeLog log = new ChangeLog();
        Profile old = with(with(WHITE, "blocks.outline", 30), "fluids.outline", 30), next = old;
        assertEquals(Arrays.asList("blocks.outline", "fluids.outline"), ids(log.of(old)));
        for (String id : new String[]{"world.titles", "world.cape"}) {
            Profile before = next;
            next = with(next, id, false);
            log.note(before, next);
        }
        Profile again = with(next, "fluids.outline", 40);
        log.note(next, again);
        assertEquals(Arrays.asList("fluids.outline", "world.cape", "world.titles", "blocks.outline"), ids(log.of(again)));
        log.note(again, again.renamed("other"));
        assertEquals(Arrays.asList("fluids.outline", "world.cape", "world.titles", "blocks.outline"), ids(log.of(again.renamed("other"))));
        Profile undone = with(again, "world.cape", true);
        log.note(again, undone);
        assertEquals(Arrays.asList("fluids.outline", "world.titles", "blocks.outline"), ids(log.of(undone)));
    }

    @Test
    void theFirstChangeOfABuiltInProfileMakesACopyWithOneChange() {
        ChangeLog log = new ChangeLog();
        Profile white = Presets.all().get("quake-white"), copy = with(white.renamed("quake-white-custom"), "blocks.color", 0xFFEEEEEE);
        log.note(white, copy);
        assertEquals(Arrays.asList("blocks.color"), ids(log.of(copy)));
        assertEquals(Appearance.Mode.SOLID, copy.get(Category.BLOCKS).style());
    }
}
