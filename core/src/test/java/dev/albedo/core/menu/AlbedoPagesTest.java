package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.CoreFixture;
import dev.albedo.core.FakePlatform;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.ServerRule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyRender;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Toggle;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.internal.page.ControlData;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlbedoPagesTest {
    private static Albedo albedo;
    private static FakePlatform platform;

    private OpenMenu menu;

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
        menu = new OpenMenu(albedo, "blocks");
    }

    @AfterEach
    void leave() { albedo.left(); }

    private static Profile now() { return albedo.config().activeProfile(); }

    private static Rule rule(int i) { return now().get(Category.BLOCKS).rules().get(i); }

    private static SkyDesign sky() { return now().get(Category.SKY).sky(); }

    private static SkyLayer top() { return sky().layers().get(sky().layers().size() - 1); }

    private static void use(String profile) { albedo.settings().edit(c -> c.withEnabled(true).withActiveProfile(profile)); }

    private List<String> ids() { return ids(menu); }

    @Test
    void aChangeOfABuiltInProfileMakesACopyAndUndoTakesItAway() {
        menu.choose("blocks.style", "Flat");
        assertTrue(albedo.config().enabled());
        assertEquals("blue-hour-custom", albedo.config().activeProfileName());
        assertEquals("New profile: My Blue Hour", menu.said);
        assertEquals(Appearance.Mode.SOLID, now().get(Category.BLOCKS).style());
        menu.undo();
        assertEquals(Config.defaults(), albedo.config());
    }

    @Test
    void theWorldWaitsForTheEndOfTheMenu() {
        use("quake-white");
        menu.choose("blocks.style", "Tint");
        platform.resetCounters();
        menu.set("blocks.detail", 0.0);
        assertEquals(0, now().get(Category.BLOCKS).appearance().detail());
        assertEquals(0, platform.uploads);
        albedo.left();
        assertTrue(platform.uploads > 0);
    }

    @Test
    void onlyRowsThatDoSomethingAreThere() {
        use("quake-white");
        assertTrue(menu.has("blocks.color") && menu.has("blocks.opacity") && menu.has("blocks.see_through"), "glass has see-through parts");
        assertEquals(Arrays.asList("blocks.style", "blocks.biome_colors"), ids(menu.choose("blocks.style", "Vanilla")), "they are off");
        assertEquals(Arrays.asList("blocks.style"), ids(menu.set("blocks.biome_colors", true)));
        assertEquals(Arrays.asList("blocks.style"), ids(menu.choose("blocks.style", "Hide")));
        menu.open("blocks/fluids").choose("fluids.style", "Flat");
        assertFalse(menu.has("fluids.see_through"));
        menu.open("items").choose("items.style", "Flat");
        assertTrue(menu.has("items.rainbow_switch"));
        assertFalse(menu.has("items.raised_edge"));
    }

    private static List<String> ids(OpenMenu menu) { return menu.rows().stream().map(row -> row.id).collect(Collectors.toList()); }

    @Test
    void theOpacityIsThatOfTheColor() {
        menu.set("blocks.opacity", 50.0).set("blocks.color", 0xFF102030);
        assertEquals(0xFF102030, now().get(Category.BLOCKS).appearance().color());
        menu.set("blocks.opacity", 50.0);
        assertEquals(0x80102030, now().get(Category.BLOCKS).appearance().color());
        assertEquals("50%", menu.control("blocks.opacity").words());
    }

    @Test
    void theRainbowKeepsItsStrengthWhileItIsOff() {
        assertFalse(menu.has("blocks.rainbow"));
        menu.set("blocks.rainbow_switch", true).set("blocks.rainbow", 35.0).set("blocks.rainbow_switch", false);
        assertFalse(now().get(Category.BLOCKS).appearance().chroma().isOn());
        assertFalse(menu.has("blocks.rainbow_speed"));
        menu.set("blocks.rainbow_switch", true);
        assertEquals(35, LookSetting.RAINBOW.get(now().get(Category.BLOCKS).appearance()));
        assertTrue(menu.has("blocks.rainbow_on"));
    }

    @Test
    void theSettingsOfTheTeamsShowWhileTheyAreOn() {
        menu.open("players/teams");
        assertEquals(Arrays.asList("teams.on"), ids());
        menu.set("teams.on", true);
        assertTrue(menu.has("teams.who"));
        RowData blue = menu.row("teams.blue");
        ((ControlData) blue.controls.get(1)).value().set(false);
        assertFalse(now().get(Category.PLAYERS).teams().has(TeamColor.BLUE));
        assertTrue(menu.row("teams.blue").quiet);
        menu.set("teams.blue", 0xFF010203);
        assertEquals(0xFF010203, now().get(Category.PLAYERS).teams().color(TeamColor.BLUE));
    }

    @Test
    void aNewExceptionGetsItsNameFromItsFirstTexture() {
        menu.open("profiles").press("albedo.profile.add", "New profile").open("blocks/exceptions").press("empty", "Add group");
        assertEquals("blocks/exceptions/blocks.0", menu.path());
        assertEquals("albedo.name_hint", menu.editing);
        menu.set("albedo.exception.search", "wool");
        assertEquals(new HashSet<String>(Arrays.asList("White wool", "Red wool")), new HashSet<String>(menu.tiles()));
        menu.press("albedo.exception.search", "Add all (2)");
        assertEquals("Wool", rule(0).name());
        assertEquals(Collections.singletonList("*wool*"), rule(0).patterns());
        assertEquals(Arrays.asList("All with \"wool\"*"), menu.tiles());
        menu.press("albedo.exception.search", "Remove all");
        assertEquals(Collections.emptyList(), rule(0).patterns());
        menu.tile("Red wool");
        assertEquals(Collections.singletonList("red_wool"), rule(0).patterns());
        menu.press("albedo.exceptions", "Delete");
        assertEquals("blocks/exceptions", menu.path());
        assertEquals("Wool deleted", menu.said);
        menu.undo();
        assertEquals("Wool", rule(0).name());
    }

    @Test
    void anExceptionWithoutTexturesOpensOnThem() {
        menu.open("blocks/exceptions/blocks.0");
        assertTrue(menu.has("blocks.style"));
        menu.choose("albedo.exceptions", "Textures");
        assertTrue(menu.has("albedo.exception.search"));
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group");
        assertTrue(menu.has("albedo.exception.search"));
        menu.choose("albedo.exceptions", "Look");
        assertTrue(menu.has("blocks.style"));
        menu.set("albedo.exceptions", "Mine");
        assertEquals("Mine", rule(0).name());
        assertEquals("Mine", menu.page().title.get());
    }

    @Test
    void theTexturesOfAnExceptionLeadToItsLook() {
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group");
        assertTrue(menu.button("albedo.exception.edit_look", "Edit look").isOff(), "there is nothing to edit without a texture");
        menu.set("albedo.exception.search", "wool").tile("Red wool").set("albedo.exception.search", "[");
        menu.press("albedo.exception.edit_look", "Edit look");
        assertTrue(menu.has("blocks.style"));
        assertFalse(menu.has("albedo.exception.search"));
    }

    @Test
    void aTextureOfATabTakesTheNewExceptionWithIt() {
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group")
                .set("albedo.exception.search", "water_still").tile("Water still");
        assertEquals("blocks/exceptions/fluids.0", menu.path());
        assertEquals("Water still", now().get(Category.FLUIDS).rules().get(0).name());
        assertEquals(Arrays.asList("Water still*"), menu.tiles());
    }

    @Test
    void exceptionsHaveAnOrderAndCanBeCopied() {
        use("bedwars");
        menu.open("blocks/exceptions");
        Rule first = rule(0), second = rule(1);
        List<String> rows = ids().stream().filter(s -> s.startsWith("blocks/")).collect(Collectors.toList());
        String id = rows.get(0);
        menu.press(id, "Move down");
        assertEquals(Arrays.asList(second, first), Arrays.asList(rule(0), rule(1)));
        rows = ids().stream().filter(s -> s.startsWith("blocks/")).collect(Collectors.toList());
        menu.press(rows.get(0), "Copy");
        assertEquals(Arrays.asList(second, second, first), Arrays.asList(rule(0), rule(1), rule(2)));
        Set<String> all = new HashSet<String>(ids());
        assertEquals(ids().size(), all.size(), "each row has its own id");
        rows = ids().stream().filter(s -> s.startsWith("blocks/")).collect(Collectors.toList());
        menu.press(rows.get(2), "Edit");
        assertEquals("blocks/exceptions/blocks.2", menu.path());
    }

    @Test
    void anExceptionCanTakeTheLookOfItsPlace() {
        menu.open("blocks/exceptions/blocks.0").choose("blocks.style", "As Blocks");
        assertTrue(rule(0).usesGlobalLook());
        assertTrue(menu.control("blocks.style").value().isChanged());
        menu.control("blocks.style").value().reset();
        assertFalse(rule(0).usesGlobalLook());
    }

    @Test
    void anExpressionThatIsNotValidIsSaid() {
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group").set("albedo.exception.search", "/(/");
        assertEquals(Collections.emptyList(), menu.tiles());
        assertTrue(menu.page().blocks.get(0).text.get().startsWith("Invalid pattern: "), menu.page().blocks.get(0).text.get());
    }

    @Test
    void exceptionsShowCoverageOrderAndReverseSearch() {
        menu.open("profiles").press("albedo.profile.add", "New profile");
        menu.open("blocks/exceptions").press("empty", "Add group").set("albedo.exception.search", "wool");
        menu.press("albedo.exception.search", "Add all (2)");
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group").set("albedo.exception.search", "red_wool").tile("Red wool");
        menu.open("blocks/exceptions");
        assertEquals(1, menu.page().top.size(), "search and add stay pinned at top");
        assertNull(menu.page().bottom, "toolbar does not move below the list");
        assertTrue(menu.page().tabs.get(menu.page().tabs.size() - 1).aside, "Groups is separated from block tabs");
        assertEquals("Groups (2)", menu.tabs().get(menu.tabs().size() - 1));
        RowData top = menu.row("blocks/Red wool"), bottom = menu.row("blocks/Wool");
        assertEquals("1 texture", top.subtitle.get());
        assertEquals("1 texture (1 covered)", bottom.subtitle.get());
        assertEquals("1 texture claimed by Red wool above. Move higher to win.", bottom.tip.get());
        menu.open("blocks/exceptions").set("albedo.exception.add", "mine");
        assertEquals("No group matches that search", menu.page().blocks.get(0).text.get(), "minecraft: prefix must not false-match");
        menu.press("empty", "Clear search");
        menu.press("blocks/Wool", "Move up");
        RowData covered = menu.row("blocks/Red wool");
        assertEquals("Covered by Wool", covered.subtitle.get());
        assertTrue(covered.quiet);
        menu.open("blocks/exceptions/blocks.1");
        assertEquals("Covered by Wool", menu.page().blocks.get(0).text.get());
        menu.press("albedo.exception.covered", "Move to top");
        assertEquals("blocks/exceptions/blocks.0", menu.path());
        menu.open("blocks/exceptions").set("albedo.exception.add", "white wool");
        assertEquals(Arrays.asList("albedo.exception.add", "blocks/Wool"), ids());
        menu.open("blocks/exceptions").press("albedo.exception.add", "Add group");
        menu.open("blocks/exceptions");
        assertTrue(menu.has("blocks/Red wool") && menu.has("blocks/Wool"), "adding clears stale search filter");
        menu.open("blocks/exceptions/blocks.0").set("albedo.exception.search", "white_wool").tile("White wool");
        menu.open("blocks/exceptions");
        assertEquals("Covered by White wool and others", menu.row("blocks/Wool").subtitle.get());
    }

    @Test
    void emptyUnloadedCategoryDoesNotOfferBlankPatternAdd() {
        use("quake-white");
        menu.open("mobs/exceptions").press("empty", "Add group");
        assertEquals("No loaded textures", menu.page().blocks.get(0).text.get());
        assertTrue(menu.row("empty").controls.isEmpty());
    }

    @Test
    void playerExceptionsWarnWhenTeamsAreOn() {
        menu.open("players/teams").set("teams.on", true).open("players/exceptions");
        assertEquals("Team colors override matching players", menu.page().blocks.get(0).text.get());
        menu.press("albedo.exception.teams", "Teams");
        assertEquals("players/teams", menu.path());
    }

    @Test
    void aTextureThatIsNotLoadedCanBeTyped() {
        for (String name : new String[]{"creeper/creeper", "othermod:block/thing", "/flame/"}) {
            String button = menu.open("mobs/exceptions").has("empty") ? "empty" : "albedo.exception.add";
            menu.press(button, "Add group").set("albedo.exception.search", name).press("empty", "Add " + name);
            assertEquals(Collections.singletonList(name), now().get(Category.ENTITIES).rules().get(0).patterns());
        }
    }

    @Test
    void anExceptionThatIsGoneHasNoPage() {
        assertNotNull(menu.open("blocks/exceptions/blocks.0").page());
        assertNull(menu.open("blocks/exceptions/blocks.99").page());
        assertNull(menu.open("blocks/exceptions/x").page());
        assertNull(menu.open("blocks/x").page());
    }

    @Test
    void aReadyMadeSkyBecomesNamedCustomAndCanBeRenamedAndDeleted() {
        use("quake-white");
        menu.open("sky").choose("sky.style", "Custom");
        assertEquals(Arrays.asList("Sky", "Sun and horizon", "Turning", "Clouds and rain"), menu.tabs());
        menu.press("sky.design", "Galaxy");
        int layers = sky().layers().size();
        menu.press("albedo.layer.add", "Glow");
        assertEquals(layers + 1, sky().layers().size());
        assertEquals("My Galaxy", sky().name(), "customizing a preset auto-names it");
        assertEquals(SkyLayer.Blend.ADD, top().blend());
        assertTrue(menu.row("layer/" + top().id()).chosen);
        assertNull(menu.button("sky.design", "Rename").popup().get().check().apply("Bedwars Night"));
        assertEquals("Bedwars Night", sky().name());
        assertNotNull(menu.button("sky.design", "Rename").popup().get().check().apply("   "));
        SkyDesign mine = sky();
        menu.press("sky.design", "Delete this sky");
        assertEquals(Appearance.Mode.SOLID, now().get(Category.SKY).style(), "the sky of quake-white");
        assertEquals(Arrays.asList("Sky", "Clouds and rain"), menu.tabs());
        menu.undo();
        assertEquals(mine, sky());
        menu.choose("sky.style", "Vanilla").choose("sky.style", "Custom");
        assertEquals(mine, sky(), "the sky before comes back");
    }

    @Test
    void theTopLayerIsTheFirstRow() {
        use("blue-hour");
        menu.open("sky");
        int first = top().id(), second = sky().layers().get(sky().layers().size() - 2).id();
        menu.move("layer/" + first, 1);
        assertEquals(second, top().id());
        menu.move("layer/" + first, 0);
        assertEquals(first, top().id());
        SkyLayer before = top();
        menu.press("layer/" + before.id(), "Copy");
        assertNotEquals(before.id(), top().id());
        assertEquals(before.withId(top().id()), top());
        menu.press("layer/" + top().id(), "Hide");
        assertTrue(menu.row("layer/" + top().id()).quiet);
        menu.press("layer/" + top().id(), "Delete");
        assertEquals(before, top());
    }

    @Test
    void theOtherMoonsOfAnEclipseAreARowThatStaysWithIt() {
        use("totality");
        menu.open("sky");
        int eclipse = top().id(), stars = sky().layers().get(1).id();
        String row = "layer/" + eclipse, moons = row + "/moons";
        assertTrue(menu.row(moons).quiet, "hidden at first");
        assertFalse(menu.has("phases"));
        menu.press(moons, "Show");
        assertEquals(100, top().param(SkyLayer.Param.PHASES));
        menu.row(moons).open.run();
        assertTrue(menu.row(moons).chosen && !menu.row(row).chosen);
        menu.set("phases", 40.0);
        assertEquals(40, top().param(SkyLayer.Param.PHASES));
        assertFalse(menu.has("amount"), "the corona belongs to the eclipse");
        menu.press(moons, "Hide");
        assertEquals(0, top().param(SkyLayer.Param.PHASES));
        menu.row(row).open.run();
        assertTrue(menu.has("amount") && menu.has("brightness") && menu.row(row).chosen);
        menu.move(row, 1);
        assertEquals(Arrays.asList(stars, eclipse), Arrays.asList(top().id(), sky().layers().get(1).id()), "one step goes past its moons");
        menu.move(moons, 0);
        assertEquals(eclipse, top().id(), "the moons take their eclipse along");
        menu.move("layer/" + stars, 1);
        assertEquals(stars, top().id());
        menu.move("layer/" + stars, 3);
        assertEquals(stars, sky().layers().get(0).id());
        menu.press(row, "Copy");
        String copy = "layer/" + top().id();
        menu.row(copy + "/moons").open.run();
        menu.press(copy, "Delete");
        assertTrue(menu.row(row).chosen, "not the moons of another eclipse");
    }

    @Test
    void aMaskNeverPointsUp() {
        use("blue-hour");
        menu.open("sky").press("albedo.layer.add", "Noise");
        int id = top().id(), last = sky().layers().size() - 1;
        menu.choose("albedo.layer.where", menu.options("albedo.layer.where").get(1));
        assertFalse(top().mask().isNone());
        menu.move("layer/" + id, last);
        assertEquals(id, sky().layers().get(0).id());
        assertTrue(sky().layers().get(0).mask().isNone());
        assertFalse(menu.has("albedo.layer.where"), "nothing is below it");
    }

    @Test
    void aNewLayerGoesBackToThePlaceWhereItBegan() {
        use("blue-hour");
        menu.open("sky").press("albedo.layer.add", "Galaxy");
        SkyLayer began = top();
        for (String axis : new String[]{"yaw", "pitch"}) {
            String id = "place/albedo.axis." + axis;
            menu.set(id, 33.0);
            assertNotEquals(began, top());
            menu.control(id).value().reset();
        }
        assertEquals(began, top());
    }

    @Test
    void theSkyIsStillOrTurns() {
        use("blue-hour");
        menu.open("sky/turning").set("sky.turning", false);
        assertFalse(sky().turning().turns());
        assertEquals(Arrays.asList("sky.turning"), ids());
        assertTrue(menu.open("sky/lights").has("sky.below"));
        menu.open("sky").choose("sky.style", "Vanilla");
        assertNull(menu.open("sky/turning").page(), "a sky of the game has no turning");
    }

    @Test
    void theSpeedOfTheSkyIsOneNumber() {
        use("blue-hour");
        menu.open("sky/turning").set("sky.turning", true);
        for (double[] each : new double[][]{{1, 1, 10}, {5, 1, 50}, {10, 1, 100}, {12, 3, 100}, {19, 10, 100}}) {
            menu.set("sky.speed", each[0]);
            assertEquals(each[1], sky().turning().speed());
            assertEquals(each[2], sky().turning().amount());
            assertEquals(each[0], menu.control("sky.speed").value().get());
        }
        menu.set("sky.speed", 5.0).set("sky.turning", false).page();
        menu.set("sky.turning", true);
        assertEquals(0.5, sky().turning().turnsPerDay(), "the speed from before");
        SkyDesign faster = sky().withTurning(sky().turning().withSpeed(3));
        albedo.settings().edit(c -> c.withProfile(ProfileSettings.withSky(c.activeProfile(), faster)));
        assertEquals(10.5, menu.control("sky.speed").value().get(), "half of three turns, which only a file has");
        assertEquals(50, sky().turning().amount(), "and it stays until the slider moves");
    }

    @Test
    void aCopyThatTheModMadeHasTheNameOfItsProfile() {
        assertEquals("Blue Hour", ProfileNames.of("blue-hour").get());
        assertEquals("My Blue Hour", ProfileNames.of("blue-hour-custom").get());
        assertEquals("My Blue Hour 2", ProfileNames.of("blue-hour-custom-2").get());
        assertEquals("my-custom", ProfileNames.of("my-custom").get(), "a name that the player typed");
        assertEquals("Blue Hour copy", ProfileNames.of("blue-hour-copy").get());
        assertEquals("My Blue Hour copy 2", ProfileNames.of("blue-hour-custom-copy-2").get());
        assertEquals("mine copy", ProfileNames.of("mine-copy").get());
    }

    @Test
    void aProfileIsCopiedRenamedAndDeletedWithItsServers() {
        menu.open("profiles").press("profile/quake-white", "Copy");
        assertEquals("quake-white-copy", albedo.config().activeProfileName());
        assertNull(menu.button("profile/quake-white-copy", "Rename").popup().get().check().apply("My one"));
        assertEquals("my-one", albedo.config().activeProfileName());
        assertNotNull(menu.button("profile/my-one", "Rename").popup().get().check().apply("  "));
        albedo.settings().edit(c -> c.withServer(new ServerRule("test.net", "my-one")));
        menu.press("profile/my-one", "Delete");
        assertEquals("quake-white", albedo.config().activeProfileName());
        assertEquals("quake-white", albedo.config().servers().get("test.net").profile());
        assertFalse(albedo.config().profiles().containsKey("my-one"));
        menu.press("albedo.profile.add", "New profile");
        assertEquals("my-profile", albedo.config().activeProfileName());
        menu.row("profile/minimal").open.run();
        assertEquals("minimal", albedo.config().activeProfileName());
    }

    @Test
    void freshInstanceStartsOffWithNoneChosenAndBuiltInsMarked() {
        assertFalse(albedo.config().enabled());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        menu.open("profiles");
        RowData off = menu.row("profile.off");
        assertEquals("None (Vanilla)", off.name.get());
        assertTrue(off.chosen);
        assertFalse(off.italic);
        RowData builtIn = menu.row("profile/blue-hour");
        assertFalse(builtIn.chosen);
        assertTrue(builtIn.italic);
        assertTrue(builtIn.controls.stream().anyMatch(
                c -> c instanceof ControlData && ((ControlData) c).name != null && "Built-in".equals(((ControlData) c).name.get())));
        menu.press("albedo.profile.add", "New profile");
        assertTrue(albedo.config().enabled());
        RowData custom = menu.row("profile/my-profile");
        assertTrue(custom.chosen);
        assertFalse(custom.italic);
        assertFalse(custom.controls.stream().anyMatch(
                c -> c instanceof ControlData && ((ControlData) c).name != null && "Built-in".equals(((ControlData) c).name.get())));
        assertFalse(menu.row("profile.off").chosen);
        assertNull(menu.button("profile/my-profile", "Rename").popup().get().check().apply("off"));
        assertNotEquals(menu.row("profile.off").id, menu.row("profile/off").id);
    }

    @Test
    void profileActionsEnableAlbedoAndNoneTurnsItOff() {
        menu.open("profiles").row("profile/blue-hour").open.run();
        assertTrue(albedo.config().enabled());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        menu.row("profile.off").open.run();
        assertFalse(albedo.config().enabled());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        menu.press("profile/pastel", "Copy");
        assertTrue(albedo.config().enabled());
        assertEquals("pastel-copy", albedo.config().activeProfileName());
        menu.row("profile.off").open.run();
        assertFalse(albedo.config().enabled());
        menu.press("profile/pastel", "Export");
        assertNull(menu.button("albedo.profile.add", "Import").popup().get().check().apply(platform.clipboard));
        assertTrue(albedo.config().enabled());
        assertEquals("pastel-2", albedo.config().activeProfileName());
    }

    @Test
    void cycleProfileActivatesDefaultWhenOffAndNoOpEditStaysOff() {
        menu.choose("blocks.style", "Tint");
        assertFalse(albedo.config().enabled());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        albedo.cycleProfile();
        assertTrue(albedo.config().enabled());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        albedo.cycleProfile();
        assertEquals("bedwars", albedo.config().activeProfileName());
    }

    @Test
    void anExportedProfileCanBeImported() {
        menu.open("profiles").press("profile/pastel", "Export");
        assertEquals("Pastel copied and saved", menu.said);
        assertNull(menu.button("albedo.profile.add", "Import").popup().get().check().apply(platform.clipboard));
        assertEquals("pastel-2", albedo.config().activeProfileName());
        for (String wrong : new String[]{"hello", ""}) {
            assertEquals("Not a valid Albedo profile", menu.button("albedo.profile.add", "Import").popup().get().check().apply(wrong).get());
        }
        assertEquals("pastel-2", albedo.config().activeProfileName());
    }

    @Test
    void aServerGetsAProfileOrNoAlbedo() {
        CoreFixture.playOn("play.example.com");
        menu.open("servers").press("empty", "Add server");
        assertEquals("blue-hour", albedo.storedConfig().servers().get("play.example.com").profile());
        assertEquals("server/0", menu.editing);
        menu.choose("server/0", "Albedo off");
        assertNull(albedo.storedConfig().servers().get("play.example.com").profile());
        assertFalse(albedo.config().enabled());
        menu.press("albedo.server.add", "Add server");
        assertEquals(1, albedo.config().servers().size(), "an empty row is no server");
        menu.set("server/1", "Other.example.com:25565");
        assertEquals("Other.example.com:25565", menu.control("server/1").value().get(), "what the player types stays");
        assertTrue(albedo.config().servers().containsKey("other.example.com"));
        menu.press("server/1", "Delete");
        assertEquals(1, albedo.config().servers().size());
        menu.undo();
        assertEquals("other.example.com", menu.control("server/2").value().get());
    }

    @Test
    void anEmptyRowOfAServerTakesANewProfileWhenItsOwnIsGone() {
        menu.choose("blocks.style", "Flat").open("servers").press("empty", "Add server");
        menu.page();
        albedo.settings().edit(c -> c.withRenamedProfile("blue-hour-custom", "other"));
        menu.set("server/0", "x.net");
        assertTrue(menu.has("server/0"), "the row stays while the player types in it");
        assertEquals("other", albedo.config().servers().get("x.net").profile());
    }

    @Test
    void aServerThatIsThereTwiceHasTheFirstProfile() {
        albedo.apply(Config.defaults().withServer(new ServerRule("a.net", "minimal")));
        menu.open("servers").press("albedo.server.add", "Add server").set("server/1", "a.net").choose("server/1", "Pastel");
        assertEquals("minimal", albedo.config().servers().get("a.net").profile());
        menu.press("server/0", "Delete");
        assertEquals("pastel", albedo.config().servers().get("a.net").profile());
    }

    @Test
    void undoOfARemovedRuleAlsoBringsTheProfileThatWasChosenThere() {
        albedo.apply(Config.defaults().withServer(new ServerRule("a.net", "minimal")));
        CoreFixture.playOn("a.net");
        use("quake-white");
        Config before = albedo.config();
        menu.open("servers").press("server/0", "Delete");
        assertEquals("blue-hour", albedo.config().activeProfileName());
        menu.undo();
        assertEquals(before, albedo.config());
        menu.undo();
        assertEquals("minimal", albedo.config().activeProfileName());
    }

    @Test
    void undoBringsTheRuleOfTheServerBack() {
        for (String profile : new String[]{null, "minimal", "quake-white", "quake-black"}) {
            CoreFixture.reset();
            albedo.apply(Config.defaults().withServer(new ServerRule("a.net", "pastel")));
            CoreFixture.playOn("a.net");
            menu = new OpenMenu(albedo, "blocks").choose("blocks.style", "Gray");
            Config before = albedo.config();
            menu.open("servers").rows();
            if (profile == null) menu.press("server/0", "Delete");
            else menu.choose("server/0", ProfileNames.of(profile).get());
            assertNotEquals(before, albedo.config());
            assertEquals(profile == null ? "blue-hour" : profile, albedo.config().activeProfileName(), "it shows at once");
            menu.undo();
            assertEquals(before, albedo.config());
            menu.undo();
            assertEquals("pastel", albedo.config().activeProfileName());
            assertEquals("blue-hour", albedo.storedConfig().activeProfileName());
        }
    }

    @Test
    void undoOfADeletedProfileAlsoBringsItBackForTheOtherServers() throws IOException {
        Config c = Config.defaults();
        albedo.apply(c.withProfile(c.activeProfile().renamed("mine")).withActiveProfile("mine").withServer(new ServerRule("a.net", "pastel")));
        CoreFixture.playOn("a.net");
        use("mine");
        menu.open("profiles").press("profile/mine", "Delete");
        assertFalse(albedo.config().profiles().containsKey("mine"));
        menu.undo();
        assertEquals("mine", CoreFixture.saved().activeProfileName());
        albedo.left();
        CoreFixture.playOn(null);
        assertEquals("mine", albedo.config().activeProfileName());
    }

    @Test
    void theKeysAreSavedByTheirNames() throws IOException {
        menu.open("keys").set("key.cycle_profile", "key.keyboard.k");
        assertEquals("K", CoreFixture.saved().keys().cycleProfile);
        assertEquals("F6", CoreFixture.saved().keys().toggle);
        assertTrue(new AlbedoMenu(albedo).keys().containsValue("key.keyboard.k"));
    }

    @Test
    void undoTakesBackAlsoWhatAKeyOfTheModDid() throws IOException {
        Config before = CoreFixture.saved();
        albedo.toggle();
        menu.undo();
        assertEquals(before, albedo.config());
        assertEquals(before, CoreFixture.saved());
    }

    @Test
    void skyQualityLivesOnSkyTabPersistsAcrossSkiesAndDoesNotForkBuiltIn() {
        menu.open("sky");
        List<String> skyIds = ids();
        assertTrue(skyIds.indexOf("sky.quality") == skyIds.indexOf("sky.design") + 1, skyIds.toString());
        assertEquals(SkyRender.FAST_8K, albedo.config().skyRender());
        assertFalse(menu.control("sky.quality").value().isChanged());

        menu.open("sky/lights");
        assertFalse(menu.has("sky.quality"));
        assertFalse(menu.has("sky.rays"));

        menu.open("sky").choose("sky.quality", "Shader");
        assertEquals(SkyRender.SHARP, albedo.config().skyRender());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        assertNull(menu.said);
        assertTrue(menu.control("sky.quality").value().isChanged());

        menu.open("sky/lights");
        assertTrue(menu.has("sky.rays"));

        menu.open("profiles").row("profile/october").open.run();
        assertEquals(SkyRender.SHARP, albedo.config().skyRender());

        menu.open("sky");
        menu.control("sky.quality").value().reset();
        assertEquals(SkyRender.FAST_8K, albedo.config().skyRender());
        menu.undo();
        assertEquals(SkyRender.SHARP, albedo.config().skyRender());
    }

    @Test
    void skyResolutionShowsOnlyWithTheShaderAndStaysOverProfiles() {
        menu.open("sky");
        assertFalse(menu.has("sky.resolution"));
        menu.choose("sky.quality", "Shader").open("sky");
        List<String> skyIds = ids();
        assertEquals(skyIds.indexOf("sky.quality") + 1, skyIds.indexOf("sky.resolution"), skyIds.toString());
        assertFalse(menu.control("sky.resolution").value().isChanged());
        menu.set("sky.resolution", 35.0);
        assertEquals(35, albedo.config().skyScale());
        assertTrue(menu.control("sky.resolution").value().isChanged());
        assertEquals("blue-hour", albedo.config().activeProfileName());
        menu.open("profiles").row("profile/october").open.run();
        assertEquals(35, albedo.config().skyScale());
        menu.open("sky").control("sky.resolution").value().reset();
        assertEquals(100, albedo.config().skyScale());
    }

    @Test
    void everyPageAndEveryTabHasRowsWithDifferentIds() {
        use("blue-hour");
        albedo.settings().edit(c -> {
            Profile p = c.activeProfile();
            p = p.with(Category.PLAYERS, p.get(Category.PLAYERS).withTeams(p.get(Category.PLAYERS).teams().withOn(true)));
            p = LookSetting.RAINBOW.in(Category.BLOCKS).with(Exceptions.added(p, Category.BLOCKS).profile(), 40);
            return c.withProfile(p.with(Toggle.SCOREBOARD, !p.is(Toggle.SCOREBOARD))).withServer(new ServerRule("mc.example.com", null));
        });
        Set<String> seen = new HashSet<String>();
        for (Place place : menu.pages().places()) {
            check(String.join("/", ((PlaceData) place).path), seen);
            for (PageData.Tab tab : menu.page().tabs) check(String.join("/", tab.path), seen);
        }
        assertTrue(seen.size() > 20, seen.toString());
        for (SkyLayer layer : sky().layers()) {
            menu.open("sky").row("layer/" + layer.id()).open.run();
            assertTrue(menu.row("layer/" + layer.id()).chosen);
            check("sky", seen);
        }
    }

    private void check(String path, Set<String> seen) {
        seen.add(path);
        menu.open(path);
        assertNotNull(menu.page(), path);
        List<String> ids = ids();
        assertEquals(ids.size(), new HashSet<String>(ids).size(), path + " " + ids);
        for (RowData row : menu.rows()) {
            if (row.name != null) assertFalse(row.name.get().startsWith("albedo."), row.name.get());
            for (Control c : row.controls) if (c instanceof ControlData) assertFalse(((ControlData) c).words().startsWith("albedo."));
        }
    }
}
