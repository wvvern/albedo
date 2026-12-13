package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.CoreFixture;
import dev.albedo.core.FakePlatform;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.ServerRule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.config.Transform;
import dev.albedo.settingsui.testing.TestMenu;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlbedoPagesTest {
    private static final String WORD = "albedo.", MORE = "albedo.ui.more";
    /** The name of a texture can be longer than a column; the whole one shows under the mouse. */
    private static final String LONG_TEXTURE = "Grass block side overlay";
    private static final int RED = 0xFFE53935;

    private static Albedo albedo;
    private static FakePlatform platform;

    @TempDir Path folder;
    private TestMenu menu;

    @BeforeAll
    static void start() {
        albedo = CoreFixture.albedo();
        platform = CoreFixture.platform();
        CoreFixture.load("minecraft:block/glass", 0x40FFFFFF);
        CoreFixture.load("minecraft:block/white_wool", 0xFFE0E0E0);
        CoreFixture.load("minecraft:block/red_wool", 0xFFA12722);
    }

    @AfterAll
    static void forget() {
        for (String name : new String[]{"glass", "white_wool", "red_wool"}) Albedo.forgetTexture("minecraft:block/" + name);
    }

    @BeforeEach
    void open() {
        CoreFixture.reset();
        open(960, 540, 1);
    }

    @AfterEach
    void leave() {
        albedo.left();
        assertEquals(Collections.emptyList(), menu.log);
    }

    private void open(int width, int height, int scale) {
        menu = new TestMenu(folder, width, height, scale, new AlbedoMenu(albedo, in -> new PixelBuffer.Heap(16, 9)));
        menu.open(Albedo.MOD_ID);
    }

    private AlbedoPagesTest go(String path) {
        menu.menu().open(Arrays.asList(path.split("/")));
        menu.frame();
        return this;
    }

    private AlbedoPagesTest click(String... ids) {
        for (String id : ids) menu.click(id.startsWith("~") ? WORD + id.substring(1) : id);
        return this;
    }

    private String path() { return String.join("/", menu.menu().path()); }

    private boolean has(String id) { return menu.menu().parts().containsKey(id); }

    /** The id of the part that the narrator calls by a text with these words. */
    private String part(String row, String words) {
        for (Map.Entry<String, String> e : menu.menu().parts().entrySet()) {
            if (e.getKey().startsWith(row) && e.getValue().contains(words)) return e.getKey();
        }
        throw new AssertionError("no " + words + " in " + menu.menu().parts());
    }

    private static Profile now() { return albedo.config().activeProfile(); }

    private static Rule rule(int i) { return now().get(Category.BLOCKS).rules().get(i); }

    private static SkyDesign sky() { return now().get(Category.SKY).sky(); }

    private static void use(String profile) { albedo.settings().edit(c -> c.withActiveProfile(profile)); }

    // ---- looks

    @Test
    void aChangeOfABuiltInProfileMakesACopyAndUndoTakesItAway() {
        go("blocks").click("blocks.style/2");
        assertEquals("quake-white-custom", albedo.config().activeProfileName());
        assertEquals("New profile: quake-white-custom", menu.menu().notice());
        assertEquals(Appearance.Mode.RECOLOR, now().get(Category.BLOCKS).style());
        click("undo");
        assertEquals("quake-white", albedo.config().activeProfileName());
        assertEquals(Config.defaults(), albedo.config());
    }

    @Test
    void aDragIsOneStepAndTheWorldWaitsForTheEndOfTheMenu() {
        go("blocks").click("blocks.style/2");
        platform.resetCounters();
        menu.press("blocks.detail#track").drag(0, 300).release();
        assertEquals(0, now().get(Category.BLOCKS).appearance().detail());
        assertEquals(0, platform.uploads);
        menu.menu().left();
        assertTrue(platform.uploads > 0);
    }

    @Test
    void onlyRowsThatDoSomethingAreThere() {
        go("blocks");
        assertTrue(has("blocks.color#hex"));
        click("blocks.style/0");
        assertFalse(has("blocks.color#hex"));
        assertFalse(has("blocks.see_through/0"));
        click("blocks.style/1");
        assertTrue(has("blocks.see_through/0"), "glass has see-through parts");
        go("blocks/fluids").click("fluids.style/1");
        assertFalse(has("fluids.see_through/0"));
        go("items").click("items.style/1");
        assertTrue(has("items.rainbow#track"));
        assertFalse(has("items.raised_edge#track"));
    }

    @Test
    void theSettingsOfTheTeamsShowWhileTheyAreOn() {
        go("players/teams");
        assertFalse(has("teams.who/0"));
        click("teams.on");
        assertTrue(has("teams.who/0"));
        click("~teams/" + TeamColor.BLUE.ordinal()).click("teams.blue.on");
        assertFalse(now().get(Category.PLAYERS).teams().has(TeamColor.BLUE));
        float[] players = menu.menu().middleOf("picture");
        menu.move(players[0], players[1]).click("picture");
        assertFalse(has("teams.blue.on"));
    }

    // ---- exceptions

    @Test
    void aNewExceptionGetsItsNameFromItsFirstTexture() {
        go("blocks").click("~exceptions").click("~exception.new/0");
        assertEquals("blocks/exceptions/blocks/0", path());
        menu.type("wool");
        click("~exception.textures/0");
        assertEquals("Wool", rule(0).name());
        assertEquals(Collections.singletonList("*wool*"), rule(0).patterns());
        assertTrue(has("filter/0"), "more textures can be chosen at once");
        click(part("albedo.exception.textures/", "wool"));
        assertEquals(Collections.emptyList(), rule(0).patterns());
        menu.click("undo");
        menu.click("tool/remove");
        assertEquals("blocks/exceptions", path());
        menu.click("undo");
        assertEquals("Wool", rule(0).name());
    }

    @Test
    void aTextureOfATabTakesTheNewExceptionWithIt() {
        go("blocks/exceptions").click("~exception.new/0");
        menu.type("water_still").keys("enter");
        assertEquals("blocks/exceptions/fluids/0", path());
        assertEquals("Water still", now().get(Category.FLUIDS).rules().get(0).name());
    }

    @Test
    void anExceptionMovesAndTakesTheLookOfItsPlace() {
        use("bedwars");
        go("blocks/exceptions/blocks/0");
        String first = rule(0).name();
        click("tool/down");
        assertEquals("blocks/exceptions/blocks/1", path());
        assertEquals(first, rule(1).name());
        click("~look.style/0");
        assertTrue(rule(1).usesGlobalLook());
        click("~look.style#word");
        assertFalse(rule(1).usesGlobalLook());
    }

    @Test
    void anExpressionThatIsNotValidIsSaid() {
        go("blocks/exceptions").click("~exception.new/0");
        menu.type("/(/");
        assertFalse(has("albedo.exception.textures/0"));
        assertTrue(menu.log.isEmpty(), menu.log.toString());
    }

    // ---- sky

    @Test
    void aReadyMadeSkyBecomesCustomAndCanGoAgain() {
        go("sky").click(part(WORD + "sky.skies/", "Galaxy"));
        assertFalse(has("tool/remove"));
        int layers = sky().layers().size();
        go("sky/layers").click("~layer.add/0").click(part(WORD + "layer.add/", "Glow"));
        assertEquals(layers + 1, sky().layers().size());
        assertEquals(SkyLayer.Blend.ADD, sky().layers().get(layers).blend());
        assertEquals("sky/layers/" + sky().layers().get(layers).id(), path());
        go("sky");
        SkyDesign mine = sky();
        click("tool/remove");
        assertEquals(Appearance.Mode.SOLID, now().get(Category.SKY).style(), "the sky of quake-white");
        assertFalse(has("tool/remove"));
        click("undo");
        assertEquals(mine, sky());
    }

    @Test
    void aClickOnThePictureMovesALayer() {
        use("blue-hour");
        go("sky/layers").click("~layer.add/0").click(part(WORD + "layer.add/", "Galaxy"));
        menu.click("picture");
        assertEquals(180, sky().layers().get(sky().layers().size() - 1).transform().get(Transform.Axis.YAW));
    }

    @Test
    void aMaskNeverPointsUp() {
        use("blue-hour");
        go("sky/layers").click("~layer.add/0").click(part(WORD + "layer.add/", "Noise"));
        int top = sky().layers().size() - 1;
        go(path()).click(part(WORD + "layer.where/", "bright"));
        String id = path();
        assertFalse(sky().layers().get(top).mask().isNone());
        for (int i = top; i > 0; i--) click("tool/down");
        assertEquals(id, path());
        assertTrue(sky().layers().get(0).mask().isNone());
    }

    @Test
    void motionIsStillOrTurns() {
        use("blue-hour");
        go("sky/motion");
        menu.press("sky.turning#track").drag(0, 200).release();
        assertFalse(sky().turning().turns());
        assertFalse(has("sky.speed#track"));
        assertFalse(has("picture"));
        go("sky").click(WORD + "sky.skies/0");
        go("sky/motion");
        assertEquals("profiles", path(), "a sky of the game has no motion");
    }

    // ---- profiles, servers, keys

    @Test
    void aProfileIsCopiedRenamedAndDeletedWithItsServers() {
        go("profiles").click("~profile.copy/0");
        assertEquals("quake-white-copy", albedo.config().activeProfileName());
        click("albedo.profile.name/0");
        menu.keys("ctrl a").type("My one").keys("enter");
        assertEquals("my-one", albedo.config().activeProfileName());
        albedo.settings().edit(c -> c.withServer(new ServerRule("test.net", "my-one")));
        menu.tick();
        click("~profile.copy/1");
        assertEquals("quake-white", albedo.config().activeProfileName());
        assertEquals("quake-white", albedo.config().servers().get("test.net").profile());
        assertFalse(albedo.config().profiles().containsKey("my-one"));
    }

    @Test
    void anExportedProfileCanBeImported() {
        use("pastel");
        go("profiles").click("foot/0");
        assertEquals("Saved and copied", menu.menu().notice());
        click("foot/1");
        assertEquals("Imported as pastel-2", menu.menu().notice());
        platform.clipboard = "hello";
        click("foot/1");
        assertEquals("No profile on the clipboard", menu.menu().notice());
        assertEquals("pastel-2", albedo.config().activeProfileName());
    }

    @Test
    void aServerGetsAProfileOrNoAlbedo() {
        menu.menu().left();
        CoreFixture.playOn("play.example.com");
        open(960, 540, 1);
        go("profiles/servers").click("server/1");
        assertEquals("quake-white", albedo.storedConfig().servers().get("play.example.com").profile());
        click("server/play.example.com");
        menu.wheel(99);
        click("list/" + albedo.config().profiles().size());
        assertNull(albedo.storedConfig().servers().get("play.example.com").profile());
        assertFalse(albedo.config().enabled());
        click("server/0");
        menu.type("Other.example.com:25565").keys("enter");
        assertTrue(albedo.config().servers().containsKey("other.example.com"));
        click("server/other.example.com#remove");
        assertEquals(1, albedo.config().servers().size());
    }

    @Test
    void undoOfARemovedRuleAlsoBringsTheProfileThatWasChosenThere() {
        albedo.apply(Config.defaults().withServer(new ServerRule("a.net", "minimal")));
        CoreFixture.playOn("a.net");
        open(960, 540, 1);
        use("quake-white");
        Config before = albedo.config();
        go("profiles/servers").click("server/a.net#remove");
        assertEquals("quake-white", albedo.config().activeProfileName());
        click("undo");
        assertEquals(before, albedo.config());
        click("undo");
        assertEquals("minimal", albedo.config().activeProfileName());
    }

    @Test
    void undoBringsTheRuleOfTheServerBack() {
        for (int step = 0; step < 4; step++) {
            leave();
            CoreFixture.reset();
            albedo.apply(Config.defaults().withServer(new ServerRule("a.net", "pastel")));
            CoreFixture.playOn("a.net");
            open(960, 540, 1);
            go("blocks").click("blocks.style/2");
            Config before = albedo.config();
            go("profiles/servers");
            if (step == 0) click("server/a.net#remove");
            else click("server/a.net", "list/" + (step == 1 ? 2 : step == 2 ? 0 : 1));
            assertNotEquals(before, albedo.config());
            assertEquals(step == 0 ? "quake-white" : step == 1 ? "minimal" : step == 2 ? "quake-white" : "quake-black",
                    albedo.config().activeProfileName(), "it shows at once");
            click("undo");
            assertEquals(before, albedo.config());
            click("undo");
            assertEquals("pastel", albedo.config().activeProfileName());
            assertEquals("quake-white", albedo.storedConfig().activeProfileName());
        }
    }

    @Test
    void undoOfADeletedProfileAlsoBringsItBackForTheOtherServers() throws IOException {
        leave();
        Config c = Config.defaults();
        albedo.apply(c.withProfile(c.activeProfile().renamed("mine")).withActiveProfile("mine").withServer(new ServerRule("a.net", "pastel")));
        CoreFixture.playOn("a.net");
        open(960, 540, 1);
        use("mine");
        menu.frame();
        go("profiles").click("albedo.profile.copy/1");
        assertFalse(albedo.config().profiles().containsKey("mine"));
        click("undo");
        assertEquals("mine", CoreFixture.saved().activeProfileName());
        menu.menu().left();
        CoreFixture.playOn(null);
        assertEquals("mine", albedo.config().activeProfileName());
    }

    @Test
    void aTextureThatIsNotLoadedCanBeTyped() {
        for (String name : new String[]{"creeper/creeper", "othermod:block/thing", "/flame/"}) {
            go("mobs/exceptions").click("~exception.new/0");
            assertFalse(has("not_loaded"));
            menu.type(name);
            assertTrue(menu.menu().parts().toString().contains("filter"));
            menu.keys("enter");
            assertEquals(Collections.singletonList(name), now().get(Category.ENTITIES).rules().get(0).patterns());
        }
    }

    @Test
    void twoNewExceptionsAreTwoChanges() {
        for (int i = 0; i < 2; i++) go("blocks/exceptions").click("~exception.new/0");
        go("changes");
        assertEquals(2, Changes.of(now()).stream().map(Change::id).distinct().count());
    }

    @Test
    void resetOfAStyleAlsoTakesBackWhatItHid() {
        go("blocks/signs").click("signs.color#p5", "signs.style/5");
        go("changes").click("reset_all/0");
        assertEquals(Collections.emptyList(), Changes.of(now()));
    }

    @Test
    void aNewLayerGoesBackToThePlaceWhereItBegan() {
        use("blue-hour");
        go("sky/layers").click("~layer.add/0").click(part(WORD + "layer.add/", "Galaxy"));
        SkyLayer began = sky().layers().get(sky().layers().size() - 1);
        click("picture");
        assertNotEquals(began.transform(), sky().layers().get(sky().layers().size() - 1).transform());
        go("changes");
        go("sky/layers/" + began.id());
        menu.wheel(9);
        for (String axis : new String[]{"yaw", "pitch"}) {
            menu.move(WORD + "axis." + axis + "#track");
            click("~axis." + axis + "#word");
        }
        assertEquals(began.transform(), sky().layers().get(sky().layers().size() - 1).transform());
    }

    @Test
    void theKeysAreSavedByTheirNames() throws IOException {
        go("keys").click("~key.cycle_profile");
        menu.keys("k");
        assertEquals("K", CoreFixture.saved().keys().cycleProfile);
        assertEquals("F6", CoreFixture.saved().keys().toggle);
        assertTrue(new AlbedoMenu(albedo, in -> null).keys().containsValue("key.keyboard.k"));
    }

    @Test
    void undoTakesBackAlsoWhatAKeyOfTheModDid() throws IOException {
        Config before = CoreFixture.saved();
        albedo.toggle();
        menu.tick().click("undo");
        assertEquals(before, albedo.config());
        assertEquals(before, CoreFixture.saved());
    }

    // ---- changes

    @Test
    void theNewestChangeIsTheFirstAndEachCanBeTakenBack() {
        go("world").click("world." + Toggle.CAPE.key);
        go("blocks").click("blocks.style/2");
        go("blocks/exceptions").click("~exception.new/0");
        menu.type("wool");
        click("~exception.textures/0");
        go("changes");
        List<String> ids = new ArrayList<String>(new LinkedHashSet<String>(menu.menu().parts().keySet()));
        ids.removeIf(id -> !id.endsWith("#word"));
        assertEquals(4, ids.size() + (ids.stream().anyMatch(id -> id.startsWith("blocks.color#hex")) ? 0 : 1), ids.toString());
        assertTrue(ids.get(0).startsWith("blocks.exception.new."), ids.toString());
        assertEquals("world." + Toggle.CAPE.key + "#word", ids.get(ids.size() - 1));
        click(ids.get(0));
        assertEquals(Presets.baseOf(now()).get(Category.BLOCKS).rules(), now().get(Category.BLOCKS).rules());
        click("reset_all/0");
        assertEquals(Collections.emptyList(), Changes.of(now()));
    }

    @Test
    void resetAllBringsEveryExceptionBack() {
        use("bedwars");
        albedo.settings().edit(c -> {
            Profile p = Exceptions.withTexture(Exceptions.added(c.activeProfile(), Category.BLOCKS), Category.BLOCKS, "stone", null, 0).profile();
            p = new Exceptions.At(p, Category.BLOCKS, 3).removed();
            p = LookSetting.OUTLINE.in(Category.BLOCKS).with(p, 70);
            p = p.with(Category.BLOCKS, p.get(Category.BLOCKS).withRule(2, p.get(Category.BLOCKS).rules().get(2).withName("Other")));
            return c.withProfile(new Exceptions.At(p, Category.BLOCKS, 4).moved(1).profile());
        });
        go("changes").click("reset_all/0");
        assertEquals(Collections.emptyList(), Changes.of(now()));
    }

    // ---- sizes

    @ParameterizedTest
    @CsvSource({"320,240,2", "427,240,2", "480,270,2", "640,360,2", "960,540,1"})
    void allFits(int width, int height, int scale) {
        albedo.settings().edit(c -> {
            Profile p = c.withActiveProfile("blue-hour").activeProfile();
            p = p.with(Category.PLAYERS, p.get(Category.PLAYERS).withTeams(p.get(Category.PLAYERS).teams().withOn(true)));
            p = Exceptions.added(p, Category.BLOCKS).profile();
            p = p.with(Category.WEATHER, p.get(Category.WEATHER).withAppearance(Appearance.solid(RED)));
            p = LookSetting.RAINBOW.in(Category.BLOCKS).with(p, 40);
            return c.withActiveProfile("blue-hour").withProfile(p.with(Toggle.SCOREBOARD, !p.is(Toggle.SCOREBOARD)))
                    .withServer(new ServerRule("mc.example.com", null)).withServer(new ServerRule("play.example.com", "pastel"));
        });
        menu.menu().left();
        open(width, height, scale);
        Set<String> problems = new TreeSet<String>();
        List<String> pages = new ArrayList<String>();
        for (List<String> place : menu.menu().paths()) {
            go(String.join("/", place));
            pages.add(String.join("/", place));
            for (List<String> tab : menu.menu().paths()) if (!pages.contains(String.join("/", tab))) pages.add(String.join("/", tab));
        }
        pages.addAll(Arrays.asList("blocks/exceptions", "blocks/exceptions/blocks/0", "blocks/exceptions/blocks/1", "mobs/exceptions",
                "sky/layers/add"));
        for (SkyLayer layer : sky().layers()) pages.add("sky/layers/" + layer.id());
        assertTrue(pages.size() > 25, pages.toString());
        for (String page : pages) {
            go(page);
            assertEquals(page, path());
            check(page.replace('/', '-'), width, problems);
            if (menu.menu().middleOf(MORE) == null) menu.wheel(99);
            if (menu.menu().middleOf(MORE) == null || width == 960) continue;
            click(MORE).check(page.replace('/', '-') + "-more", width, problems);
        }
        go("profiles/servers").click("server/play.example.com").check("profiles-servers-open", width, problems);
        assertEquals(Collections.emptySet(), problems);
        assertEquals(Collections.emptyList(), menu.log);
    }

    private void check(String name, int width, Set<String> problems) {
        menu.tick().move(-1, -1);
        Set<String> before = null;
        while (!menu.menu().parts().keySet().equals(before)) {
            before = new TreeSet<String>(menu.menu().parts().keySet());
            for (String overlap : menu.menu().overlaps()) problems.add(width + " " + name + ": " + overlap);
            for (String cut : menu.menu().cuts()) if (!cut.equals(LONG_TEXTURE)) problems.add(width + " " + name + ": cut: " + cut);
            menu.wheel(3);
        }
        menu.wheel(-9999);
    }
}
