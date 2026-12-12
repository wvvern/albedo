package dev.albedo.core.ui;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;

import java.util.ArrayList;
import java.util.List;

/** The Teams tab of the players: the switch, the look of all teams, the filter, and the color of each team. */
final class TeamsPage {
    private static final int ROW = Ui.H + 2;
    private static final int COLOR_W = 180, PART_W = 56, GUTTER = 8;

    private final Ui ui;
    private final DraftSession session;
    private final LookSection look;
    private final ColorPicker picker;
    private final Section filter;

    TeamsPage(Ui ui, DraftSession session, LookSection look, ColorPicker picker, Runnable relayout) {
        this.ui = ui;
        this.session = session;
        this.look = look;
        this.picker = picker;
        this.filter = new Section(ui, "teams.filter", relayout);
    }

    void draw(int x, int y, int w, int bottom, CategorySettings cs) {
        Teams teams = cs.teams();
        List<Column.Item> items = new ArrayList<Column.Item>();
        items.add(Column.of(ROW + 2, (ix, iy, iw) -> {
            boolean on = ui.toggleRow("teams.on", ix - 4, iy, iw + 4, "Team colors", teams.isOn(),
                    "Players whose team has a color get this look in place of the Players look and its groups. In lobbies, ranks color names too.");
            return on != teams.isOn() && set(cs, teams.withOn(on));
        }));
        if (teams.isOn()) {
            items.add(styleItem(cs, teams));
            if (teams.look().mode() == Appearance.Mode.RECOLOR) items.add(look.recolorItem(teams.look(), a -> set(cs, teams.withLook(a))));
            items.add(Column.of(ROW + 2, (ix, iy, iw) -> filter.header(ix, iy, iw, "Filter", Labels.teamFilter(teams),
                    "Whose team look shows, and on which parts")));
            if (filter.isOpen()) {
                items.add(whoItem(cs, teams));
                addRows(items, w, PART_W, Teams.Part.values(), (part, ix, iy, iw) -> {
                    boolean on = ui.toggleRow("teams." + part.key(), ix - 4, iy, iw + 4, Labels.part(part), teams.has(part), Labels.partTip(part));
                    if (on != teams.has(part)) set(cs, teams.with(part, on));
                });
            }
            addRows(items, w, COLOR_W, TeamColor.values(), (team, ix, iy, iw) -> colorRow(cs, teams, team, ix, iy, iw));
        } else {
            items.add(look.note("Servers color the names of teams. Turn this on to give the skin, armor and cape of each player the color"
                    + " of their team."));
        }
        Column.draw(ui, "look", new Rect(x, y, w, bottom - y), items);
    }

    private Column.Item styleItem(CategorySettings cs, Teams teams) {
        Appearance.Mode[] modes = Teams.MODES.toArray(new Appearance.Mode[0]);
        return Column.of(Ui.H + Ui.GAP, (x, y, w) -> {
            Form form = look.form(x, w);
            form.label(y, Ui.H, "Style", null);
            Appearance.Mode mode = ui.choice("teams.mode", form.lx(), y, form.cw(), modes, teams.look().mode(), Labels::mode, Labels::modeTip);
            return mode != teams.look().mode() && set(cs, teams.withLook(teams.look().withMode(mode)));
        });
    }

    private Column.Item whoItem(CategorySettings cs, Teams teams) {
        return Column.of(ROW, (x, y, w) -> {
            Form form = look.form(x, w);
            form.label(y, Ui.H, "Players", null);
            Teams.Who who = ui.choice("teams.who", form.lx(), y, form.cw(), Teams.Who.values(), teams.who(), Labels::who, Labels::whoTip);
            return who != teams.who() && set(cs, teams.withWho(who));
        });
    }

    private void colorRow(CategorySettings cs, Teams teams, TeamColor team, int x, int y, int w) {
        int bx = x + w - ColorPicker.BUTTON_W;
        boolean on = ui.toggleRow("teams." + team.key(), x - 4, y + 1, bx - x, Labels.team(team), teams.has(team),
                "Off: players of this team keep the Players look");
        if (on != teams.has(team)) set(cs, teams.with(team, on));
        picker.button("teams.color." + team.key(), bx, y, teams.color(team), false, c -> set(cs, teams.withColor(team, c)));
    }

    /** Draws one cell of a grid. */
    private interface Cell<E> {
        void draw(E value, int x, int y, int w);
    }

    /** One item for each row of a grid with as many columns of at least {@code cellW} as fit, filled row by row. */
    private static <E> void addRows(List<Column.Item> items, int w, int cellW, E[] values, Cell<E> cell) {
        int cols = Math.max(1, Math.min(values.length, (w - 6 + GUTTER) / (cellW + GUTTER))); // 6 for the scrollbar
        for (int from = 0; from < values.length; from += cols) {
            int first = from;
            items.add(Column.of(ROW, (x, y, iw) -> {
                int pitch = (iw + GUTTER) / cols;
                for (int i = first; i < Math.min(values.length, first + cols); i++) {
                    cell.draw(values[i], x + (i - first) * pitch, y, pitch - GUTTER);
                }
                return false;
            }));
        }
    }

    /** Returns true, for an item whose change shows or hides the items under it. */
    private boolean set(CategorySettings cs, Teams teams) {
        session.setCategory(cs.withTeams(teams));
        return true;
    }
}
