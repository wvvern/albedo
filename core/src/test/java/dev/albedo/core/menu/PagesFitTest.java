package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.CoreFixture;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.ServerRule;
import dev.albedo.core.config.SkyRender;
import dev.albedo.settingsui.testing.TestMenu;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PagesFitTest {
    private static final int PAGE = 6, TOP = 9999;

    @TempDir Path folder;
    private final Albedo albedo = CoreFixture.albedo();
    private TestMenu menu;

    @BeforeEach
    void start() { CoreFixture.reset(); }

    @AfterEach
    void leave() { albedo.left(); }

    private static Config full(Config c) {
        Profile p = c.withActiveProfile("blue-hour").activeProfile();
        p = p.with(Category.PLAYERS, p.get(Category.PLAYERS).withTeams(p.get(Category.PLAYERS).teams().withOn(true)));
        p = p.with(Category.WEATHER, p.get(Category.WEATHER).withAppearance(Appearance.solid(0xFFE53935)));
        p = LookSetting.RAINBOW.in(Category.BLOCKS).with(Exceptions.added(p, Category.BLOCKS).profile(), 40);
        return c.withEnabled(true).withActiveProfile("blue-hour").withProfile(p).withServer(new ServerRule("mc.example.com", null))
                .withServer(new ServerRule("play.example.com", "pastel"));
    }

    private void measure(List<String> path, int width, Set<String> problems) {
        String name = width + " " + path + ": ";
        if (!menu.menu().path().equals(path)) problems.add(name + menu.menu().path() + " is open");
        Set<String> before = null;
        while (!menu.menu().parts().keySet().equals(before)) {
            before = new HashSet<String>(menu.menu().parts().keySet());
            for (String overlap : menu.menu().overlaps()) problems.add(name + overlap);
            for (String cut : menu.menu().cuts()) problems.add(name + "cut: " + cut);
            menu.wheel(PAGE);
        }
        menu.wheel(-TOP);
    }

    @ParameterizedTest
    @CsvSource({"640,480,2", "854,480,2", "1280,720,3", "1600,900,1"})
    void everyPageFits(int width, int height, int scale) {
        albedo.settings().edit(PagesFitTest::full);
        menu = new TestMenu(folder, width, height, scale, new AlbedoMenu(albedo)).open(Albedo.MOD_ID);
        assertEquals(Arrays.asList("blocks"), menu.menu().path(), "the page that opens first");
        List<List<String>> pages = new ArrayList<List<String>>(menu.menu().paths());
        for (String page : new String[]{"blocks/exceptions/blocks.0", "blocks/exceptions/blocks.1"}) pages.add(Arrays.asList(page.split("/")));
        Set<String> problems = new TreeSet<String>();
        for (int i = 0; i < pages.size(); i++) {
            menu.open(Albedo.MOD_ID, pages.get(i).toArray(new String[0]));
            for (List<String> tab : menu.menu().paths()) if (!pages.contains(tab)) pages.add(tab);
            measure(pages.get(i), width, problems);
        }
        assertTrue(pages.size() > 20, pages.toString());
        albedo.settings().edit(c -> full(c).withSkyRender(SkyRender.SHARP).withSkyScale(95));
        menu.open(Albedo.MOD_ID, "sky");
        measure(Arrays.asList("sky"), width, problems);
        menu.open(Albedo.MOD_ID, "sky", "lights");
        measure(Arrays.asList("sky", "lights"), width, problems);
        albedo.settings().edit(c -> Config.defaults());
        menu.open(Albedo.MOD_ID, "profiles");
        measure(Arrays.asList("profiles"), width, problems);
        albedo.settings().edit(c -> Config.defaults().withEnabled(true));
        menu.open(Albedo.MOD_ID, "profiles");
        measure(Arrays.asList("profiles"), width, problems);
        assertEquals(Collections.emptySet(), problems);
        assertEquals(Collections.emptyList(), menu.log);
    }

    @ParameterizedTest
    @CsvSource({"640,480,2", "854,480,2", "1280,720,3", "1600,900,1"})
    void theLongPatternOfACoveringGroupStaysInsideTheMenu(int width, int height, int scale) {
        Rule covering = ExceptionsTest.rule("",
                "/^(stone|granite|diorite|andesite|cobblestone|smooth_stone|stone_bricks|mossy_cobblestone)$/");
        Rule covered = ExceptionsTest.rule("Mine", "stone");
        albedo.settings().edit(c -> {
            Profile p = c.withActiveProfile("minimal").activeProfile().renamed("mine");
            p = p.with(Category.BLOCKS, p.get(Category.BLOCKS).withRules(Arrays.asList(covering, covered)));
            return c.withEnabled(true).withProfile(p).withActiveProfile("mine");
        });
        menu = new TestMenu(folder, width, height, scale, new AlbedoMenu(albedo)).open(Albedo.MOD_ID, "blocks", "exceptions", "blocks.1");
        menu.click("albedo.exceptions/2/1");
        assertTrue(menu.menu().parts().containsKey("albedo.exception.edit_look/0"), menu.menu().parts().keySet().toString());
        assertEquals(Collections.emptyList(), menu.menu().overlaps());
    }
}
