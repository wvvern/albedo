package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamsTest {
    private static Config players(Teams teams) {
        return ConfigFixtures.with(Category.PLAYERS, CategorySettings.UNTOUCHED.withTeams(teams));
    }

    private static Config read(String teams) {
        return ConfigCodec.decode("{ \"activeProfile\": \"x\", \"profiles\": { \"x\": { \"players\": { \"teams\": " + teams + " } } } }");
    }

    @Test
    void theColorOfANameIsTheLastColorOfThePrefix() {
        assertEquals(TeamColor.RED, TeamColor.after(null, "\u00A7c"));
        assertEquals(TeamColor.RED, TeamColor.after(null, "\u00A7c\u00A7lRED \u00A7r\u00A7C"));
        assertEquals(TeamColor.AQUA, TeamColor.after(null, "\u00A7b[MVP\u00A7c+\u00A7b] "));
        assertEquals(TeamColor.BLUE, TeamColor.after(null, "\u00A79\u00A7l"), "a style keeps the color");
        assertNull(TeamColor.after(null, "\u00A7c[RED]\u00A7r "));
        assertNull(TeamColor.after(null, "no color \u00A7"));
        assertEquals(TeamColor.GOLD, TeamColor.after(TeamColor.GOLD, "[GOLD] "), "a part of a text component has its own color");
    }

    @Test
    void theColorOfATeamWinsOverItsPrefix() {
        UUID player = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        assertEquals(TeamColor.WHITE, TeamColor.of(player, TeamColor.ofRgb(0xFFFFFF), TeamColor.RED));
        assertEquals(TeamColor.RED, TeamColor.of(player, null, TeamColor.RED));
        assertNull(TeamColor.of(player, null, null));
        assertNull(TeamColor.of(UUID.fromString("069a79f4-44e9-2726-a5be-fca90e38aaf5"), TeamColor.RED, TeamColor.RED), "an NPC");
        assertEquals(TeamColor.BLACK, TeamColor.ofRgb(0));
        assertNull(TeamColor.ofRgb(0x123456));
    }

    @Test
    void theFilterComparesColorsAndNotTeams() {
        Teams on = Teams.OFF.withOn(true);
        assertNull(Teams.OFF.shown(TeamColor.RED, null, false));
        assertNull(on.shown(null, TeamColor.RED, false), "no team color keeps the normal look");
        assertEquals(TeamColor.RED, on.shown(TeamColor.RED, TeamColor.RED, true));
        assertNull(on.with(TeamColor.RED, false).shown(TeamColor.RED, null, false));
        Teams others = on.withWho(Teams.Who.OTHERS), enemies = on.withWho(Teams.Who.ENEMIES);
        assertNull(others.shown(TeamColor.RED, TeamColor.RED, true));
        assertEquals(TeamColor.RED, others.shown(TeamColor.RED, TeamColor.RED, false));
        assertNull(enemies.shown(TeamColor.RED, TeamColor.RED, false));
        assertEquals(TeamColor.BLUE, enemies.shown(TeamColor.BLUE, TeamColor.RED, false));
        assertEquals(TeamColor.BLUE, enemies.shown(TeamColor.BLUE, null, false), "without an own team all are other teams");
    }

    @Test
    void theFileHasOnlyWhatDiffersFromTheDefaults() {
        assertFalse(ConfigCodec.encode(players(Teams.OFF)).contains("teams"), "an older version can read the file");
        Teams all = Teams.OFF.withOn(true).withLook(Appearance.solid(0xFFFFFFFF).withRecolor(40, 10, 20)).withWho(Teams.Who.ENEMIES)
                .with(Teams.Part.CAPE, false).with(TeamColor.GRAY, false).withColor(TeamColor.RED, 0xFFFF0000);
        for (Teams t : new Teams[]{all, all.withOn(false), Teams.OFF.withOn(true)}) {
            assertEquals(players(t), ConfigCodec.decode(ConfigCodec.encode(players(t))));
        }
        assertEquals(Teams.OFF, all.withColor(TeamColor.RED, TeamColor.RED.argb).with(TeamColor.GRAY, true).with(Teams.Part.CAPE, true)
                .withWho(Teams.Who.ALL).withOn(false).withLook(Teams.OFF.look()));
        assertEquals(players(all).activeProfile().get(Category.PLAYERS).teams(), read("{ \"on\": true, \"mode\": \"solid\", \"detail\": 40,"
                + " \"keepColors\": 10, \"keepLight\": 20, \"who\": \"enemies\", \"parts\": [\"skin\", \"armor\"], \"skip\": [\"gray\"],"
                + " \"colors\": { \"red\": \"#80FF0000\" } }").activeProfile().get(Category.PLAYERS).teams(), "colors are opaque");
    }

    @Test
    void aMistakeInTheFileNamesItsPlace() {
        String[][] bad = {
            {"{ \"mode\": \"hidden\" }", "x.players.teams: 'mode': use one of [recolor, solid]"},
            {"{ \"parts\": [\"hat\"] }", "x.players.teams.parts: use a list of [skin, armor, cape]"},
            {"{ \"skip\": \"red\" }", "x.players.teams.skip: use a list of [red, "},
            {"{ \"colors\": { \"pink\": \"#FF0000\" } }", "x.players.teams.colors: unknown setting 'pink'"},
            {"{ \"colors\": { \"red\": \"r\" } }", "x.players.teams.colors.red: use a color"},
            {"{ \"alpha\": \"opaque\" }", "unknown setting 'alpha'"},
        };
        for (String[] b : bad) {
            String message = assertThrows(IllegalArgumentException.class, () -> read(b[0]), b[0]).getMessage();
            assertTrue(message.contains(b[1]), message);
        }
        assertThrows(IllegalArgumentException.class,
                () -> ConfigCodec.decode("{ \"profiles\": { \"x\": { \"items\": { \"teams\": {} } } } }"), "only players have teams");
    }

    @Test
    void teamsDoNotRepaintTheTexturesOfTheGame() {
        assertTrue(Policy.of(players(Teams.OFF)).sameTextures(Policy.of(players(Teams.OFF.withOn(true)))));
        assertFalse(Policy.of(players(Teams.OFF.withOn(true)).withEnabled(false)).teams().isOn());
    }
}
