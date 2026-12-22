package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import dev.albedo.core.sky.SkyPresets;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class KeptTest {
    private final List<String> problems = new ArrayList<String>();

    private Config read(String json) {
        problems.clear();
        return ConfigCodec.decode(json.replace('\'', '"'), problems::add);
    }

    private Config profile(String json) {
        return read("{'activeProfile': 'x', 'profiles': {'x': " + json + "}}");
    }

    private static Config edit(Config c, Category category, CategorySettings settings) {
        return c.withProfile(c.activeProfile().with(category, settings));
    }

    private static Object at(Config c, String path) {
        Object o = Json.parse(ConfigCodec.encode(c));
        for (String key : path.split("/")) {
            if (o instanceof List && Integer.parseInt(key) < ((List<?>) o).size()) o = ((List<?>) o).get(Integer.parseInt(key));
            else if (o instanceof Map && ((Map<?, ?>) o).containsKey(key)) o = ((Map<?, ?>) o).get(key);
            else return "missing";
        }
        return o;
    }

    private static Object json(String text) {
        return Json.parse(text.replace('\'', '"'));
    }

    private static CategorySettings settings(Config c, Category category) {
        return c.activeProfile().get(category);
    }

    @Test
    void aFileOfVersion101IsWrittenAsItWas() throws IOException {
        String old = resource("/config-1.0.1.json");
        Config c = ConfigCodec.decode(old);
        assertEquals(old, ConfigCodec.encode(c));
        assertEquals(old, ConfigCodec.encode(ConfigCodec.settled(c)));
        assertEquals(old, ConfigCodec.encode(c.withEnabled(!c.enabled()).withEnabled(c.enabled())));
        assertEquals(1, c.format());
        for (Profile p : c.customProfiles().values()) assertNull(p.base(), "nobody knows what an older profile began as");
    }

    @Test
    void aFileOfVersion100MigratesSkyRenderCleanlyAndThenStaysIdentical() throws IOException {
        String old = resource("/config-1.0.0.json");
        Config c = ConfigCodec.decode(old);
        assertEquals(SkyRender.FAST, c.skyRender());
        assertEquals(1, c.format());
        String migrated = ConfigCodec.encode(c);
        assertTrue(migrated.contains("\"skyRender\": \"fast\""), migrated);
        assertFalse(migrated.contains("\"render\""), migrated);
        assertEquals(migrated, ConfigCodec.encode(ConfigCodec.decode(migrated)));
        assertEquals(migrated, ConfigCodec.encode(ConfigCodec.settled(c)));
        assertEquals(migrated, ConfigCodec.encode(c.withEnabled(!c.enabled()).withEnabled(c.enabled())));
        for (Profile p : c.customProfiles().values()) assertNull(p.base(), "nobody knows what an older profile began as");
    }

    @Test
    void unknownRootSkyRenderWinsOverLegacyPerSkyRenderAndStaysKept() {
        Config c = read("{'skyRender': 'ultra', 'activeProfile': 'x', 'profiles': {'x': {'sky': {'mode': 'layers', 'render': 'fast',"
                + " 'layers': [{'id': 1, 'kind': 'stars'}]}}}}");
        assertEquals(1, problems.size(), problems.toString());
        assertEquals(SkyRender.FAST_8K, c.skyRender());
        assertEquals("ultra", at(c, "skyRender"));
        Config edited = ConfigCodec.settled(c.withSkyRender(SkyRender.SHARP));
        assertEquals("sharp", at(edited, "skyRender"));
    }

    @Test
    void aSkyScaleOutOfRangeIsReportedAndStaysKeptUntilAnEdit() {
        for (String bad : new String[] {"0", "101", "12.5", "'half'"}) {
            Config c = read("{'skyScale': " + bad + "}");
            assertEquals(1, problems.size(), problems.toString());
            assertEquals(100, c.skyScale());
            assertEquals(json("[" + bad + "]"), Arrays.asList(at(c, "skyScale")));
            assertEquals("35", String.valueOf(at(ConfigCodec.settled(c.withSkyScale(35)), "skyScale")).replace(".0", ""));
        }
    }

    @Test
    void aFileOfVersion100LoadsTheSame() throws IOException {
        Config c = ConfigCodec.decode(resource("/config-1.0.0.json"));
        assertFalse(c.enabled());
        assertEquals("Mine", c.activeProfileName());
        assertEquals(SkyRender.FAST, c.skyRender());
        assertEquals(new Config.KeyBinds("F8", "NONE"), c.keys());
        assertEquals("quake-black", c.serverRule("mc.hypixel.net").profile());
        assertNull(c.serverRule("example.org").profile());
        Profile p = c.activeProfile();
        assertTrue(p.is(Toggle.FULLBRIGHT) && !p.is(Toggle.SHADING) && !p.is(Toggle.CAPE) && p.is(Toggle.NAME_TAGS));
        CategorySettings blocks = p.get(Category.BLOCKS);
        Appearance look = new Appearance(Appearance.Mode.RECOLOR, 0xFF7A5C3A, Appearance.Alpha.BINARY, 60, 20, 30, 40, 10,
                new Chroma(50, 80, 70, 20, true));
        assertEquals(look, blocks.appearance());
        assertTrue(blocks.removeTint());
        assertEquals(look.withMode(Appearance.Mode.SOLID).withColor(0xFFFF0000).withEffects(0, 10, look.chroma()),
                blocks.lookOf(blocks.ruleFor("minecraft:dirt")));
        assertTrue(blocks.lookOf(blocks.ruleFor("minecraft:iron_ore")).isOriginal());
        assertFalse(blocks.lookOf(blocks.ruleFor("minecraft:glass")).chroma().isOn());
        assertTrue(p.get(Category.ITEMS).onlyGroups() && p.get(Category.ITEMS).rules().get(0).usesGlobalLook());
        SkyDesign sky = p.get(Category.SKY).sky();
        assertEquals(SkyDesign.Celestial.HIDE, sky.celestial());
        assertEquals(new SkyTurning(40, 3, SkyTurning.Clock.REAL, 60, SkyTurning.Direction.REVERSE, 270, 45, 70), sky.turning());
        assertEquals(SkyMask.of(7, SkyMask.Mode.DARK), sky.layers().get(1).mask());
        assertEquals(new Transform(90, -20, 30, 150), sky.layers().get(1).transform());
        assertEquals(SkyTurning.STILL, c.profiles().get("still").get(Category.SKY).sky().turning());
    }

    @Test
    void aFileOfVersion101LoadsTheSame() throws IOException {
        Config c = ConfigCodec.decode(resource("/config-1.0.1.json"));
        assertEquals("pastel-custom", c.activeProfileName());
        assertEquals("evening-walk", c.serverRule("play.example.net").profile());
        for (String name : new String[]{"quake-white", "quake-black", "minimal", "pastel"}) {
            Profile expected = Presets.all().get(name).with(Toggle.SHADOWS, false).renamed(name + "-custom").withBase(null);
            CategorySettings blocks = expected.get(Category.BLOCKS);
            if (!blocks.rules().isEmpty()) {
                expected = expected.with(Category.BLOCKS, blocks.withRule(0, blocks.rules().get(0).withName("Leaves")));
            }
            assertEquals(expected, c.profiles().get(name + "-custom"));
        }
        for (String key : new String[]{"dusk", "nebula", "galaxy", "meteors", "aurora", "trails"}) {
            boolean dusk = key.equals("dusk");
            String name = dusk ? "evening-walk" : "sky-" + key;
            SkyDesign now = SkyPresets.byName(key);
            SkyDesign then = dusk ? now.withLight(SkyDesign.Light.DAY_NIGHT).withCelestial(SkyDesign.Celestial.SHOW) : now;
            assertEquals(then, c.profiles().get(name).get(Category.SKY).sky(), name);
        }
    }

    @Test
    void aFileOfANewerVersionGoesThroughUnchanged() {
        String json = "{'enabled': true, 'activeProfile': 'x', 'keys': {'toggle': 'F6', 'cycleProfile': 'F7', 'zoom': 'C'},"
                + " 'servers': {'hypixel.net': false, 'example.org': 'neon', 'mc.test': {'profile': 'x', 'mode': 'lobby'}},"
                + " 'profiles': {'x': {'base': 'neon', 'fullbright': true,"
                + "   'blocks': {'mode': 'hologram', 'color': '#112233', 'detail': 40, 'bevel': 30, 'removeTint': true,"
                + "     'groups': [{'name': 'A', 'match': 'dirt', 'mode': 'solid', 'bevel': 0, 'glow': 5},"
                + "                {'match': ['stone', '/(/'], 'mode': 'glass', 'depth': {'near': 0.25}}], 'wind': [1, {'a': null}]},"
                + "   'players': {'mode': 'solid', 'teams': {'on': true, 'who': 'friends', 'skip': ['red', 'teal'],"
                + "     'colors': {'blue': '#000001', 'teal': '#000002'}, 'ring': true}},"
                + "   'sky': {'mode': 'layers', 'light': 'moon', 'turning': {'amount': 100, 'clock': 'real', 'wobble': 2},"
                + "     'layers': [{'id': 1, 'kind': 'rainbow', 'opacity': 70, 'arc': 3, 'color1': '#010203'},"
                + "       {'id': 2, 'kind': 'stars', 'blend': 'burn', 'mask': {'layer': 1, 'mode': 'edge', 'soft': 4},"
                + "        'color1': '#FFFFFF', 'amount': 50, 'height': 50, 'seed': 1, 'transform': {'yaw': 10, 'skew': 3}, 'halo': 9}], 'fogs': 2},"
                + "   'lamps': {'mode': 'solid'}, 'xray': false}},"
                + " 'format': 2, 'big': 12345678901234567890, 'small': 1e-7, 'huge': 1e300}";
        Config c = read(json);
        assertEquals(json(json), Json.parse(ConfigCodec.encode(c)));
        assertEquals(json(json), Json.parse(ConfigCodec.encode(ConfigCodec.settled(c))));
        assertEquals(json(json), Json.parse(ConfigCodec.encode(read(ConfigCodec.encode(c)))));
        assertEquals(2, c.format());

        CategorySettings blocks = settings(c, Category.BLOCKS);
        assertTrue(blocks.appearance().isOriginal() && blocks.removeTint(), "only the unknown style gets its default");
        assertEquals(0xFF112233, blocks.appearance().color());
        assertEquals(Collections.singletonList("stone"), blocks.rules().get(1).patterns());
        assertEquals(TeamColor.BLUE, settings(c, Category.PLAYERS).teams().shown(TeamColor.BLUE, null, false));
        assertNull(settings(c, Category.PLAYERS).teams().shown(TeamColor.RED, null, false));
        assertEquals(0, settings(c, Category.SKY).sky().layers().get(0).opacity(), "the player does not see an unknown layer");
        assertEquals(1, c.servers().size());
        assertTrue(problems.contains("x.blocks.groups[0]: unknown setting 'glow'. Use one of [mode, color, alpha, detail, keepColors, keepLight,"
                + " bevel, outline, chroma, chromaSpeed, chromaSaturation, chromaBrightness, chromaEdge, name, match]"), problems.toString());
        assertTrue(problems.contains("x.sky.layers[1].blend: use one of [normal, add, screen, multiply]"), problems.toString());
    }

    @Test
    void anUnknownKeyStaysInItsObjectThroughEdits() {
        Config c = profile("{'fog': 1, 'blocks': {'mode': 'solid', 'fog': 2, 'groups': [{'match': 'dirt', 'fog': 3}, {'match': 'stone', 'fog': 4}]},"
                + " 'sky': {'mode': 'layers', 'turning': {'amount': 50, 'fog': 5}, 'layers': [{'id': 1, 'kind': 'stars', 'fog': 6,"
                + " 'transform': {'yaw': 10, 'fog': 7}}, {'id': 2, 'kind': 'blur', 'mask': {'layer': 1, 'fog': 8}}]},"
                + " 'players': {'teams': {'on': true, 'fog': 9, 'colors': {'red': '#000000', 'fog': 10}}}}");
        assertEquals(10, problems.size(), problems.toString());

        CategorySettings before = settings(c, Category.BLOCKS).withAppearance(Appearance.ORIGINAL);
        CategorySettings blocks = before.withoutRule(0).withRuleAt(1, before.rules().get(0));
        blocks = blocks.withRule(0, blocks.rules().get(0).withName("Stone").withPatterns(Arrays.asList("a", "b"))
                .withLook(Appearance.solid(0xFF00FF00), blocks.appearance()));
        blocks = blocks.withRuleAt(0, new Rule("New", Collections.singletonList("x"), Appearance.ORIGINAL, false));
        SkyDesign sky = settings(c, Category.SKY).sky().withTurning(SkyTurning.DEFAULT);
        SkyLayer stars = sky.layers().get(0), blur = sky.layers().get(1);
        sky = sky.withLayer(0, stars.withTransform(Transform.IDENTITY).withOpacity(5).withBlend(SkyLayer.Blend.ADD)
                .withParam(SkyLayer.Param.SEED, 4).withOutput(SkyLayer.Output.MASK_ONLY));
        sky = sky.withLayer(1, blur.withMask(SkyMask.of(1, SkyMask.Mode.DARK)));
        c = edit(c, Category.BLOCKS, blocks);
        c = edit(c, Category.SKY, settings(c, Category.SKY).withSky(sky));
        c = edit(c, Category.PLAYERS, settings(c, Category.PLAYERS).withTeams(Teams.OFF));
        c = c.withProfile(c.activeProfile().with(Toggle.SHADOWS, false).renamed("copy")).withRenamedProfile("x", "renamed");
        c = ConfigCodec.settled(c);
        for (String p : new String[]{"profiles/renamed/", "profiles/copy/"}) {
            String[] places = {"", "blocks/", "blocks/groups/2/", "blocks/groups/1/", "sky/turning/", "sky/layers/0/", "sky/layers/0/transform/",
                "sky/layers/1/mask/", "players/teams/", "players/teams/colors/"};
            for (int i = 0; i < places.length; i++) assertEquals(i + 1.0, at(c, p + places[i] + "fog"), p + places[i]);
            assertEquals("missing", at(c, p + "blocks/groups/0/fog"));
        }
        assertEquals(SkyTurning.DEFAULT, read(ConfigCodec.encode(c)).profiles().get("copy").get(Category.SKY).sky().turning());

        Config less = c.withActiveProfile("copy");
        less = edit(less, Category.BLOCKS, settings(less, Category.BLOCKS).withoutRule(1));
        SkyDesign noMask = settings(less, Category.SKY).sky();
        less = edit(less, Category.SKY, settings(less, Category.SKY).withSky(noMask.withLayer(1, noMask.layers().get(1).withMask(SkyMask.NONE))));
        assertEquals(3.0, at(less, "profiles/copy/blocks/groups/1/fog"), "the values go with their group");
        assertEquals("missing", at(less, "profiles/copy/sky/layers/1/mask"));
        assertEquals("missing", at(less.withoutProfile("copy"), "profiles/copy"));
    }

    @Test
    void aValueThatIsNotUnderstoodStaysUntilThePlayerChangesTheSetting() {
        Config c = profile("{'shadows': 'soft', 'blocks': {'mode': 'hologram', 'detail': 40, 'chroma': 'fast', 'chromaSpeed': 80}}");
        CategorySettings blocks = settings(c, Category.BLOCKS);
        Config color = edit(c, Category.BLOCKS, blocks.withAppearance(blocks.appearance().withColor(0xFF010203)));
        assertEquals("hologram", at(color, "profiles/x/blocks/mode"));
        assertEquals("#010203", at(color, "profiles/x/blocks/color"));
        assertEquals(40.0, at(color, "profiles/x/blocks/detail"));
        assertEquals(80.0, at(color, "profiles/x/blocks/chromaSpeed"));
        assertEquals("soft", at(color, "profiles/x/shadows"));

        Config solid = ConfigCodec.settled(edit(color, Category.BLOCKS, blocks.withAppearance(Appearance.solid(0xFF010203))));
        assertEquals("solid", at(solid, "profiles/x/blocks/mode"));
        Config back = edit(solid, Category.BLOCKS, blocks.withAppearance(Appearance.ORIGINAL));
        assertEquals("missing", at(back, "profiles/x/blocks/mode"), "the own choice of the player stays, also when it is the default");
        Config shadows = c.withProfile(c.activeProfile().with(Toggle.SHADOWS, false));
        assertEquals(false, at(shadows, "profiles/x/shadows"));
    }

    @Test
    void aGroupWithAnUnknownStyleLooksLikeItsCategory() {
        Config c = profile("{'blocks': {'mode': 'solid', 'color': '#FF0000', 'groups': [{'match': 'dirt', 'mode': 'glass'},"
                + " {'match': 'stone', 'mode': 'glass', 'color': '#00FF00', 'detail': 30}]}}");
        CategorySettings blocks = settings(c, Category.BLOCKS);
        assertEquals(Appearance.solid(0xFFFF0000), blocks.lookOf(blocks.ruleFor("dirt")));
        assertEquals(0xFF00FF00, blocks.lookOf(blocks.ruleFor("stone")).color());
        Config other = edit(c, Category.BLOCKS, blocks.withAppearance(Appearance.of(Appearance.Mode.AVERAGE)));
        assertEquals(json("{'match': 'stone', 'mode': 'glass', 'color': '#00FF00', 'detail': 30}"), at(other, "profiles/x/blocks/groups/1"));
        assertEquals("glass", at(other, "profiles/x/blocks/groups/0/mode"));
    }

    @Test
    void theOptionsOfAnUnknownChromaGoWithIt() {
        Config c = profile("{'items': {'mode': 'solid', 'chroma': 'fast', 'chromaSpeed': 80, 'groups':"
                + " [{'match': 'a', 'mode': 'solid', 'chroma': 'fast', 'chromaSpeed': 10}]}}");
        CategorySettings items = settings(c, Category.ITEMS);
        Appearance on = items.appearance().withEffects(0, 0, Chroma.of(50));
        Config changed = edit(c, Category.ITEMS, items.withAppearance(on));
        CategorySettings again = settings(read(ConfigCodec.encode(changed)), Category.ITEMS);
        assertEquals(on, again.appearance(), "the file has what the player saw");
        assertEquals(on, again.lookOf(again.ruleFor("a")));
        assertEquals(10.0, at(changed, "profiles/x/items/groups/0/chromaSpeed"));
    }

    @Test
    void anUnknownLayerMovesAndGoesLikeEachOther() {
        Config c = profile("{'sky': {'mode': 'layers', 'layers': [{'id': 3, 'kind': 'stars'}, "
                + "{'id': 5, 'kind': 'rainbow', 'arc': 2}, {'kind': 'blur'}]}}");
        SkyDesign sky = settings(c, Category.SKY).sky();
        assertEquals(6, sky.nextId(), "no new layer takes the id of the unknown one");
        Config moved = ConfigCodec.settled(edit(c, Category.SKY, settings(c, Category.SKY).withSky(sky.withMoved(1, -1))));
        assertEquals(json("{'id': 5, 'kind': 'rainbow', 'arc': 2}"), at(moved, "profiles/x/sky/layers/0"));
        assertEquals(1.0, at(moved, "profiles/x/sky/layers/2/id"));
        assertEquals("missing", at(edit(c, Category.SKY, settings(c, Category.SKY).withSky(sky.withoutLayer(1))), "profiles/x/sky/layers/2"));
    }

    @Test
    void moreLayersThanThisVersionDrawsStayUntilTheLayersChange() {
        StringBuilder ten = new StringBuilder();
        for (int i = 1; i <= 10; i++) ten.append(i > 1 ? "," : "").append("{'id': ").append(i).append(", 'kind': 'stars'}");
        Config c = profile("{'sky': {'mode': 'layers', 'layers': [" + ten + "]}}");
        assertEquals(SkyDesign.MAX_LAYERS, settings(c, Category.SKY).sky().layers().size());
        assertEquals(10.0, at(c, "profiles/x/sky/layers/9/id"));
        Config less = edit(c, Category.SKY, settings(c, Category.SKY).withSky(settings(c, Category.SKY).sky().withoutLayer(0)));
        assertEquals("missing", at(less, "profiles/x/sky/layers/7"));
    }

    @Test
    void theValuesOfTheLayersStyleGoWithIt() {
        Config c = profile("{'sky': {'mode': 'layers', 'celestial': 'glow', 'turning': {'fog': 1}, 'layers': [], 'fog': 2}}");
        Config solid = ConfigCodec.settled(edit(c, Category.SKY, settings(c, Category.SKY).withAppearance(Appearance.solid(0xFF000000))));
        assertEquals(json("{'mode': 'solid', 'color': '#000000', 'fog': 2}"), at(solid, "profiles/x/sky"));
        Config volume = profile("{'sky': {'mode': 'volume', 'layers': [{'id': 1}], 'turning': {'amount': 3}}}");
        assertEquals(1, problems.size(), "one mistake, one line: " + problems);
        assertEquals(json("{'mode': 'volume', 'layers': [{'id': 1}], 'turning': {'amount': 3}}"), at(volume, "profiles/x/sky"));
    }

    @Test
    void theActiveProfileAndTheServersOfANewerVersionStay() {
        Config c = read("{'activeProfile': 'neon', 'servers': {'a.net': 'neon', 'b.net': 'minimal'}, 'profiles': {'odd': 5}}");
        assertEquals("blue-hour", c.activeProfileName());
        assertEquals("neon", at(c.withEnabled(false), "activeProfile"));
        assertEquals("neon", at(c, "servers/a.net"));
        assertEquals(5.0, at(c, "profiles/odd"));
        assertEquals("neon", at(c.withActiveProfile("minimal").withActiveProfile("blue-hour"), "activeProfile"));
        Config chosen = ConfigCodec.settled(c.withActiveProfile("minimal")).withActiveProfile("blue-hour");
        assertEquals("blue-hour", at(chosen, "activeProfile"));
        assertEquals(false, at(c.withServer(new ServerRule("a.net", null)), "servers/a.net"));
    }

    @Test
    void whatIsKeptIsNoChange() {
        String look = "{'blocks': {'mode': 'solid', %s 'groups': [{'match': 'dirt' %s}]}, "
                + "'sky': {'mode': 'layers', 'layers': [{'id': 1, 'kind': 'stars' %s}]}}";
        Config plain = profile(String.format(look, "", "", "")), more = profile(String.format(look, "'a': 1,", ", 'b': 2", ", 'c': 3"));
        assertEquals(3, problems.size());
        assertEquals(plain, more);
        assertEquals(plain.hashCode(), more.hashCode());
        assertEquals(settings(plain, Category.SKY).sky().baked(), settings(more, Category.SKY).sky().baked(), "no new bake of the sky");
        assertTrue(Policy.of(plain).sameTextures(Policy.of(more)) && Policy.of(plain).sameMeshes(Policy.of(more)));
    }

    @Test
    void aCopyRemembersTheBuiltInProfile() {
        Config c = Config.defaults().withActiveProfile("pastel");
        Config changed = c.withProfile(c.activeProfile().with(Toggle.SHADOWS, false));
        assertEquals("pastel", changed.activeProfile().base());
        Config copied = changed.withProfile(changed.activeProfile().renamed("second")).withRenamedProfile("second", "third");
        assertEquals("pastel", copied.profiles().get("third").base());
        Config read = ConfigCodec.decode(ConfigCodec.encode(copied));
        assertEquals(copied, read);
        assertEquals("pastel", read.profiles().get("third").base());

        Profile third = ConfigCodec.decodeProfileFile(ConfigCodec.encodeProfileFile(read.profiles().get("third")));
        assertEquals("pastel", read.withImportedProfile(third).activeProfile().base());
        Profile builtIn = ConfigCodec.decodeProfileFile(ConfigCodec.encodeProfileFile(Presets.all().get("october")));
        assertEquals("october", c.withImportedProfile(builtIn).activeProfile().base());
        assertFalse(ConfigCodec.encodeProfileFile(Presets.all().get("october")).contains("base"), "an older version can read it");

        assertNotEquals(third, ConfigCodec.decodeProfileFile("{\"albedoProfile\": 1, \"name\": \"third\", \"profile\": {}}"));
        assertNotEquals(third, third.withBase("minimal"), "a copy of another profile is a change to save");
    }

    @Test
    void aBaseIsOnlyANote() {
        Config c = profile("{'base': 'gone', 'blocks': {'mode': 'solid'}}");
        assertTrue(problems.isEmpty(), problems.toString());
        assertEquals("gone", at(c, "profiles/x/base"));
        assertTrue(Policy.of(c).sameTextures(Policy.of(profile("{'blocks': {'mode': 'solid'}}"))));
        Config old = read("{'activeProfile': 'october', 'profiles': {'october': {'fullbright': true}}}");
        assertEquals("october-custom", old.activeProfileName());
        assertNull(old.activeProfile().base(), "an own profile from before the built-in one only has its name");
    }

    @Test
    void aMistakeByHandNamesItsPlaceAndLosesNothingElse() {
        Config c = profile("{'fulbright': true, 'blocks': {'mode': 'solid', 'colour': '#FF0000', 'bevel': 200, 'groups': [{'name': 'No pattern'}]},"
                + " 'sky': {'mode': 'solid', 'detail': 3, 'layers': []}, 'items': 4}");
        assertEquals(7, problems.size(), problems.toString());
        assertTrue(problems.get(0).startsWith("x: unknown setting 'fulbright'. Use one of [base, fullbright, "), problems.get(0));
        assertTrue(problems.toString().contains("x.blocks: unknown setting 'colour'"), problems.toString());
        assertTrue(problems.contains("x.blocks.bevel: use a whole number from 0 to 100"), problems.toString());
        assertTrue(problems.contains("x.blocks.groups[0].match: set it to \"pattern\" or [\"p1\", \"p2\"]"), problems.toString());
        assertTrue(problems.contains("x.sky.layers: works only with \"mode\": \"layers\""), problems.toString());
        assertTrue(problems.contains("x.items: use a JSON object"), problems.toString());
        assertEquals(Appearance.Mode.SOLID, settings(c, Category.BLOCKS).appearance().mode());
        assertEquals(json("{'name': 'No pattern', 'mode': 'solid'}"), at(c, "profiles/x/blocks/groups/0"));
        assertThrows(IllegalArgumentException.class, () -> read("{'enabled': true"));
        assertThrows(IllegalArgumentException.class, () -> read("[]"));
    }

    @Test
    void aProfileFileOfANewerVersionKeepsItsValues() {
        Profile p = ConfigCodec.decodeProfileFile("{\"albedoProfile\": 2, \"name\": \"n\", \"author\": \"me\","
                + " \"profile\": {\"blocks\": {\"mode\": \"glass\"}, \"fog\": 1}}", problems::add);
        assertEquals(4, problems.size(), problems.toString());
        Config c = Config.defaults().withImportedProfile(p);
        assertEquals("glass", at(c, "profiles/n/blocks/mode"));
        assertEquals(1.0, at(c, "profiles/n/fog"));
    }

    @Test
    void aGroupKeepsItsUnknownStyleWhenTheCategoryGetsOrLeavesItsColor() {
        Config c = profile("{'blocks': {'mode': 'solid', 'color': '#FF0000', 'groups': [{'match': 'a', 'mode': 'glass', 'color': '#FF0000'},"
                + " {'match': 'b', 'mode': 'glass', 'color': '#00FF00'}]}}");
        Config green = ConfigCodec.settled(edit(c, Category.BLOCKS, settings(c, Category.BLOCKS).withAppearance(Appearance.solid(0xFF00FF00))));
        assertEquals("glass", at(green, "profiles/x/blocks/groups/0/mode"));
        assertEquals("glass", at(green, "profiles/x/blocks/groups/1/mode"));
    }

    @Test
    void aPatternThatIsNoTextStays() {
        Config c = profile("{'blocks': {'groups': [{'match': ['stone', {'tag': 'ores'}], 'mode': 'solid'}]}}");
        assertEquals(Collections.singletonList("stone"), settings(c, Category.BLOCKS).rules().get(0).patterns());
        assertEquals(json("['stone', {'tag': 'ores'}]"), at(c, "profiles/x/blocks/groups/0/match"));
        assertEquals(1, problems.size(), problems.toString());
    }

    @Test
    void twoSpellingsOfOneKeyBothStay() {
        Config c = read("{'servers': {'A.net': 'minimal', 'a.net': 'pastel', 'a.net:25565': false},"
                + " 'profiles': {'x': {'Blocks': {'mode': 'solid'}, 'blocks': {'mode': 'average'}}}}");
        assertEquals(3, problems.size(), problems.toString());
        assertEquals("pastel", c.serverRule("a.net").profile());
        assertEquals(json("{'a.net': 'pastel', 'A.net': 'minimal', 'a.net:25565': false}"), at(c, "servers"));
        assertEquals(json("{'a.net': false}"), at(c.withServer(new ServerRule("a.net", null)), "servers"), "the player chose");
        assertEquals("average", at(c, "profiles/x/blocks/mode"));
        assertEquals("solid", at(c, "profiles/x/Blocks/mode"));
    }

    @Test
    void aLayerWithoutAnOwnIdGetsOneInTheFile() {
        Config c = profile("{'sky': {'mode': 'layers', 'layers': [{'kind': 'stars'}, {'id': 4, 'kind': 'gradient'}, {'id': 4, 'kind': 'blur'}]}}");
        assertEquals(2, problems.size(), problems.toString());
        SkyDesign sky = settings(c, Category.SKY).sky();
        Config masked = edit(c, Category.SKY, settings(c, Category.SKY).withSky(sky.withMoved(0, 1)
                .withLayer(2, sky.layers().get(2).withMask(SkyMask.of(1, SkyMask.Mode.LIGHT)))));
        assertEquals(masked, read(ConfigCodec.encode(masked)), "the mask still names the stars");
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void noProfileTakesTheNameOfAKeptOne() {
        Config c = read("{'activeProfile': 'x', 'profiles': {'x': {}, 'odd': 5}}").withRenamedProfile("x", "odd");
        assertEquals("odd-2", c.activeProfileName());
        assertEquals(5.0, at(c, "profiles/odd"));
    }

    @Test
    void anImportedProfileIsNeverTooDeepForTheConfigFile() {
        for (int levels = 55; levels < 70; levels++) {
            StringBuilder deep = new StringBuilder("1");
            for (int i = 0; i < levels; i++) deep.insert(0, '[').append(']');
            Profile p;
            try {
                p = ConfigCodec.decodeProfileFile("{\"albedoProfile\": 1, \"name\": \"n\", \"profile\": {\"fog\": " + deep + "}}", problems::add);
            } catch (IllegalArgumentException e) {
                continue;
            }
            assertNotEquals("missing", at(Config.defaults().withImportedProfile(p), "profiles/n/fog"));
        }
    }

    private static String resource(String name) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = KeptTest.class.getResourceAsStream(name)) {
            for (int b = in.read(); b >= 0; b = in.read()) out.write(b);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
