package dev.albedo.core.ui;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.CoreFixture;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Teams tab of the players on the settings screen, and what the screen around it shows for the players. */
class TeamsPageTest {
    private final Albedo albedo = CoreFixture.albedo();

    @BeforeEach
    void defaults() {
        CoreFixture.reset();
    }

    @Test
    void theTeamsTabOfThePlayersSetsColorsAndFilter() {
        for (int[] size : new int[][]{{320, 240}, {640, 360}}) {
            CoreFixture.reset();
            EditorDriver d = EditorDriver.open(size[0], size[1]);
            assertNull(d.find("Teams"), "only players have teams");
            d.click("Players");
            d.click("Teams");
            assertNull(d.find("Red"), "off shows only the switch: " + d.labels());
            d.click("Team colors");
            d.click("Filter");
            d.click("Enemies");
            d.click("Cape");
            assertNotNull(d.find("Enemies, no cape"), "the heading sums up the filter: " + d.labels());
            d.click("Filter");
            d.click("Red");
            d.click("#5555FF");
            d.type("#0000FF"); // the hex input has the focus and its text is selected
            d.key(UiKey.ESCAPE);
            d.key(UiKey.ESCAPE);
            d.click("Done");
            Teams teams = albedo.config().activeProfile().get(Category.PLAYERS).teams();
            assertEquals(Teams.OFF.withOn(true).withWho(Teams.Who.ENEMIES).with(Teams.Part.CAPE, false).with(TeamColor.RED, false)
                    .withColor(TeamColor.BLUE, 0xFF0000FF), teams);
        }
    }

    @Test
    void theSidebarCallsPlayersWithTeamColorsNotVanilla() {
        Config c = albedo.config();
        CategorySettings players = c.activeProfile().get(Category.PLAYERS).withAppearance(Appearance.ORIGINAL);
        for (boolean on : new boolean[]{false, true}) {
            albedo.apply(c.withProfile(c.activeProfile().with(Category.PLAYERS, players.withTeams(Teams.OFF.withOn(on)))));
            EditorDriver d = EditorDriver.open(640, 360, 0);
            int[] at = d.find("Players");
            d.renderAt(at[0], at[1]);
            assertEquals(on, d.find("vanilla") == null, "the tooltip: " + d.labels());
        }
    }

    @Test
    void theTabsDropTheirCountsWhenTheirNamesDoNotFitWithThem() {
        Config c = albedo.config();
        Rule[] groups = new Rule[1000];
        Arrays.fill(groups, new Rule("Skins", Collections.singletonList("steve"), Appearance.ORIGINAL, false));
        CategorySettings players = c.activeProfile().get(Category.PLAYERS).withRules(Arrays.asList(groups));
        albedo.apply(c.withProfile(c.activeProfile().with(Category.PLAYERS, players)));
        for (int w : new int[]{320, 640}) {
            EditorDriver d = EditorDriver.open(w, 240);
            d.click("Players");
            assertEquals(w == 640, d.canvas.texts.containsKey("Groups 1000"), d.labels().toString());
            assertEquals(w == 320, d.canvas.texts.containsKey("Groups"), d.labels().toString());
            assertTrue(d.canvas.texts.containsKey("Teams"), d.labels().toString());
        }
    }
}
