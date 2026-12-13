package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.TeamColor;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The look of the textures of a place, and the colors of the teams. */
final class LookPages {
    static final String EXCEPTIONS = "exceptions", TEAMS = "teams";
    private static final int TEAM_COLUMNS = 4, TEAM_WIDTH = 70, TILE = 32;

    private final Session session;
    private final SettingRows rows;
    private final Value<TeamColor> team = Value.of(TeamColor.values()[0]);

    LookPages(Session session) {
        this.session = session;
        this.rows = new SettingRows(session);
    }

    Page page(Category c) {
        Profile p = session.now();
        Page page = Page.of();
        List<Row> more = new ArrayList<Row>();
        boolean teams = c == Category.PLAYERS && p.get(c).teams().isOn();
        page.picture(c == Category.BLOCKS ? session.drawings.scene() : teams ? session.drawings.teams() : session.drawings.wall(c));
        for (Setting<?> s : ProfileSettings.on(Places.path(c))) {
            LookSetting<?> look = LookSetting.byId(s.id().substring(s.id().indexOf('.') + 1));
            if (!s.works(p) || look != null && !offers(look, p.get(c).appearance(), c, -1)) continue;
            Row row = rows.row(s);
            if (s.id().endsWith(".style") || look == LookSetting.COLOR) page.add(row);
            else more.add(look == null ? row : spaced(row, look, c));
        }
        int own = 0;
        for (Category each : Places.together(c)) own += p.get(each).rules().size();
        String place = Places.path(c).get(0);
        Row exceptions = Row.link(word("exceptions"), () -> session.menu.go(place, EXCEPTIONS));
        page.add(own == 0 ? exceptions : exceptions.value(Text.number(own)));
        if (stands(p.get(c).appearance(), c)) more.add(Row.note(word("look.rainbow_stands")));
        if (!more.isEmpty()) page.add(Row.more(more.toArray(new Row[0])).open());
        return page;
    }

    /** Whether the row of a setting has any use for these textures. */
    boolean offers(LookSetting<?> s, Appearance look, Category c, int exception) {
        if (s == LookSetting.SEE_THROUGH) return look.alpha() != Appearance.Alpha.KEEP || session.owners.seeThrough(session.now(), c, exception);
        return !s.isRainbow() || session.mod.chromaCanMove(c);
    }

    /** Whether there is a rainbow that cannot move on this computer. */
    boolean stands(Appearance look, Category c) {
        return LookSetting.RAINBOW.works(c, look) && look.chroma().isOn() && session.mod.chromaCanMove(c) && !session.mod.chromaGpuRunning();
    }

    static Row spaced(Row row, LookSetting<?> s, Category c) {
        boolean first = s == LookSetting.RAISED_EDGE || s == LookSetting.SEE_THROUGH || s == LookSetting.RAINBOW && !c.hasBevel();
        return first ? row.section() : row;
    }

    Page teams() {
        Profile p = session.now();
        boolean on = p.get(Category.PLAYERS).teams().isOn();
        Page page = Page.of(rows.row("teams.on"));
        if (!on) return page.picture(session.drawings.wall(Category.PLAYERS));
        page.picture(session.drawings.teams(), (x, y) -> {
            int at = (int) (x * session.drawings.teamsWidth() / TILE);
            team.set(TeamColor.values()[Math.min(at, TeamColor.values().length - 1)]);
        });
        TeamColor chosen = team.get();
        page.add(rows.row("teams.who"), Row.cells(word("teams"), Arrays.asList(cells(p))).columns(TEAM_COLUMNS, TEAM_WIDTH).section(),
                rows.row("teams." + chosen.key() + ".color"),
                Row.toggle(word("teams.colored"), session.value(colored(chosen))).id("teams." + chosen.key() + ".on"));
        List<Row> more = new ArrayList<Row>();
        for (Setting<?> s : ProfileSettings.on(Arrays.asList(Places.id(Category.PLAYERS), TEAMS))) {
            String id = s.id();
            boolean part = id.equals("teams.skin") || id.equals("teams.armor") || id.equals("teams.cape");
            boolean look = id.equals("teams.style") || id.equals("teams.detail") || id.startsWith("teams.original_");
            if ((part || look) && s.works(p)) more.add(part ? rows.row(s).half() : rows.row(s));
        }
        return page.add(Row.more(more.toArray(new Row[0])).open());
    }

    @SuppressWarnings("unchecked")
    private static Setting<Boolean> colored(TeamColor c) { return (Setting<Boolean>) ProfileSettings.byId("teams." + c.key() + ".on"); }

    private Cell[] cells(Profile p) {
        TeamColor[] all = TeamColor.values();
        Cell[] cells = new Cell[all.length];
        for (int i = 0; i < all.length; i++) {
            TeamColor c = all[i];
            boolean on = colored(c).get(p);
            cells[i] = Cell.of(Text.of(Texts.team(c)), () -> {
                team.set(c);
                session.menu.start("teams." + c.key() + ".on");
            }).chosen(team.get() == c).swatch(on ? Swatch.of(p.get(Category.PLAYERS).teams().color(c)) : Swatch.EMPTY);
            if (!on) cells[i].quiet();
        }
        return cells;
    }

    /** The square beside a place in the list at the side. */
    Swatch swatch(Category c) {
        Profile p = session.now();
        if (c == Category.PLAYERS && p.get(c).teams().isOn()) return Swatch.of(p.get(c).teams().color(TeamColor.RED));
        switch (p.get(c).style()) {
            case ORIGINAL: return Swatch.EMPTY;
            case HIDDEN: return Swatch.HIDDEN;
            case AVERAGE:
            case GRAYSCALE: return session.owners.color(p, c, -1);
            default: return Swatch.of(p.get(c).appearance().color());
        }
    }
}
