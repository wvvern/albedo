package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.Teams;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class ExceptionPages {
    static final String EXCEPTIONS = "exceptions";
    private static final int MOST_NAME = 32, MOST_PICTURES = 5;
    private static final String NAME = "albedo.name_hint";

    private final Session session;
    private final LookPages looks;
    private final ExceptionTextures textures;
    private final Value<String> filter = Value.of("");
    private Category filterPlace;
    private String open = "";
    private boolean showsTextures;

    ExceptionPages(Session session, LookPages looks) {
        this.session = session;
        this.looks = looks;
        this.textures = new ExceptionTextures(session, (c, index) -> {
            // Its first texture is of another category, and the page stays the same.
            open = id(c, index);
            open(c, index);
        });
    }

    private static String id(Category c, int index) { return Places.id(c) + "." + index; }

    private void open(Category c, int index) { session.menu.go(Places.path(c).get(0), EXCEPTIONS, id(c, index)); }

    Page list(Category place) {
        open = "";
        if (filterPlace != place) {
            filterPlace = place;
            filter.set("");
        }
        List<Category> together = Places.together(place);
        int totalRules = 0;
        for (Category c : together) totalRules += session.now().get(c).rules().size();
        Button add = Button.of(word("exception.add"), () -> add(place)).icon(Icon.PLUS);
        Button help = Button.of(word("exception.order_help"), () -> session.menu.say(word("exception.order_help"))).small(Icon.INFO);
        Block teams = teamsNotice(session, place);
        if (totalRules == 0) {
            filter.set("");
            Page empty = teams != null ? Page.of(teams, Block.empty(word("exception.none"), add.main()))
                    : Page.of(Block.empty(word("exception.none"), add.main()));
            return empty.tabAction(help);
        }
        String query = filter.get().trim().toLowerCase(Locale.ROOT);
        Block toolbar = Block.bar(add, Control.search(word("exception.find"), filter));
        List<Block> blocks = new ArrayList<Block>();
        if (teams != null) blocks.add(teams);
        boolean anyRows = false;
        for (Category c : together) {
            List<Row> rows = rows(c, query, c != place);
            if (rows.isEmpty()) continue;
            anyRows = true;
            if (query.isEmpty()) {
                blocks.add(Block.ordered(rows, (from, to) -> session.edit(p -> new Exceptions.At(p, c, from).movedTo(to))));
            } else {
                blocks.add(Block.card(rows));
            }
        }
        if (!anyRows && !query.isEmpty()) {
            blocks.add(Block.empty(word("exception.find_none"), Button.of(word("exception.clear_find"), () -> filter.set(""))));
        }
        return Page.of(blocks).top(toolbar).tabAction(help);
    }

    private List<Row> rows(Category c, String query, boolean labelPlace) {
        Profile now = session.now();
        List<Rule> rules = now.get(c).rules();
        List<Row> rows = new ArrayList<Row>();
        Set<String> ids = new HashSet<String>();
        boolean unfiltered = query.isEmpty();
        for (int i = 0; i < rules.size(); i++) {
            Rule rule = rules.get(i);
            String id = Places.id(c) + "/" + rule.displayName();
            while (!ids.add(id)) id += "+";
            if (!unfiltered && !matchesQuery(c, i, rule, query)) continue;
            rows.add(row(now, c, i, id, unfiltered, labelPlace));
        }
        return rows;
    }

    private Row row(Profile now, Category c, int index, String id, boolean unfiltered, boolean labelPlace) {
        CategorySettings cs = now.get(c);
        int count = cs.rules().size();
        Rule rule = cs.rules().get(index);
        Runnable edit = () -> open(c, index);
        int owned = session.owners.textures(now, c, index).size();
        int shadowed = session.owners.shadowed(now, c, index);
        Text blocker = blockerOf(session, c, index);
        Text status = statusOf(rule, owned, shadowed, blocker);
        Text sub = labelPlace ? word("exception.in_place", Text.of(Places.text(c)), status) : status;
        List<Control> controls = new ArrayList<Control>();
        controls.add(Control.pictures(pictures(c, index)));
        controls.add(Control.word(Look.of(session, c, index).name(Style.of(cs, rule))));
        if (unfiltered && count > 1) {
            controls.add(Button.of(word("exception.move_up"), index > 0 ? () -> move(c, index, index - 1) : null).small(Icon.UP));
            controls.add(Button.of(word("exception.move_down"), index + 1 < count ? () -> move(c, index, index + 1) : null).small(Icon.DOWN));
        }
        controls.add(Button.of(word("edit"), edit).small(Icon.PENCIL));
        controls.add(Button.more(moreActions(c, index, index > (unfiltered ? 1 : 0))));
        Row row = Row.of(shownName(rule), controls.toArray(new Control[0])).id(id).opens(edit).subtitle(sub);
        Text tip = tipOf(rule, owned, shadowed, blocker);
        if (tip != null) row.tip(tip);
        if (rule.patterns().isEmpty() || owned == 0 && shadowed > 0) row.quiet();
        return row;
    }

    private Button[] moreActions(Category c, int index, boolean canMoveToTop) {
        List<Button> more = new ArrayList<Button>();
        if (canMoveToTop) more.add(Button.of(word("exception.to_top"), () -> move(c, index, 0)).icon(Icon.UP));
        more.add(Button.of(word("copy"), () -> session.edit(p -> new Exceptions.At(p, c, index).copied())).icon(Icon.COPY));
        more.add(Button.of(word("delete"), () -> delete(c, index)).icon(Icon.TRASH).red().gap());
        return more.toArray(new Button[0]);
    }

    private void move(Category c, int from, int to) {
        session.edit(p -> new Exceptions.At(p, c, from).movedTo(to));
    }

    private boolean matchesQuery(Category c, int index, Rule rule, String query) {
        if (name(rule).get().toLowerCase(Locale.ROOT).contains(query)) return true;
        for (String pattern : rule.patterns()) if (pattern.toLowerCase(Locale.ROOT).contains(query)) return true;
        return session.owners.matchesTexture(session.now(), c, index, query);
    }

    private static Text blockerOf(Session session, Category c, int index) {
        int blocker = session.owners.shadowedBy(session.now(), c, index);
        if (blocker < 0) return null;
        Text first = name(session.now().get(c).rules().get(blocker));
        return session.owners.hasMultipleBlockers(session.now(), c, index) ? word("exception.and_others", first) : first;
    }

    private static Text statusOf(Rule rule, int owned, int shadowed, Text blocker) {
        if (rule.patterns().isEmpty()) return word("exception.none_added");
        if (owned == 0 && shadowed > 0) return word("exception.covered", blocker);
        if (owned == 0) return word("exception.none_loaded");
        if (shadowed > 0) return owned == 1 ? word("exception.one_covered", shadowed) : word("exception.some_covered", owned, shadowed);
        return owned == 1 ? word("exception.one_texture") : word("exception.many_textures", owned);
    }

    private static Text tipOf(Rule rule, int owned, int shadowed, Text blocker) {
        if (rule.patterns().isEmpty()) return null;
        if (owned == 0 && shadowed > 0) return word("exception.covered_tip", blocker);
        if (shadowed == 1) return word("exception.one_covered_tip", blocker);
        if (shadowed > 1) return word("exception.some_covered_tip", shadowed, blocker);
        if (owned == 0) return word("exception.none_loaded_tip");
        return null;
    }

    static Block teamsNotice(Session session, Category c) {
        if (c != Category.PLAYERS) return null;
        Teams teams = session.now().get(Category.PLAYERS).teams();
        if (!teams.isOn() || !(teams.has(Teams.Part.SKIN) || teams.has(Teams.Part.CAPE) || teams.has(Teams.Part.ARMOR))) return null;
        return Block.notice(Icon.INFO, word("exception.teams"),
                Button.of(word("teams"), () -> session.menu.go(Places.id(Category.PLAYERS), "teams")));
    }

    static Block coverageNotice(Session session, Category c, int index, Runnable moveToTop) {
        Rule rule = session.now().get(c).rules().get(index);
        if (rule.patterns().isEmpty()) return null;
        int owned = session.owners.textures(session.now(), c, index).size();
        int shadowed = session.owners.shadowed(session.now(), c, index);
        if (shadowed == 0) return null;
        Text blocker = blockerOf(session, c, index);
        if (owned == 0) {
            return Block.notice(Icon.ALERT, word("exception.covered", blocker),
                    Button.of(word("exception.to_top"), moveToTop).icon(Icon.UP));
        }
        return Block.notice(Icon.INFO, word("exception.part_covered", shadowed, owned + shadowed, blocker),
                Button.of(word("exception.to_top"), moveToTop).icon(Icon.UP));
    }

    private List<Image> pictures(Category c, int index) {
        List<Image> out = new ArrayList<Image>();
        for (String id : session.previews.icons().fullest(c, session.owners.textures(session.now(), c, index), MOST_PICTURES)) {
            Image img = session.previews.icons().of(c, id);
            if (img != null) out.add(img);
        }
        return out;
    }

    private Text shownName(Rule rule) {
        if ("Leaves".equals(rule.name()) && rule.ownFields().equals(EnumSet.of(Appearance.Field.ALPHA))) {
            Profile base = session.base();
            if (base != null) {
                for (Rule each : base.get(Category.BLOCKS).rules()) {
                    if (each.patterns().equals(rule.patterns()) && !each.name().isEmpty()) return Text.data(each.name());
                }
            }
        }
        return name(rule);
    }

    static Text name(Rule rule) {
        return rule.name().isEmpty() && rule.patterns().isEmpty() ? word("exception.new") : Text.data(rule.displayName());
    }

    private void add(Category c) {
        filter.set("");
        session.edit(p -> Exceptions.added(p, c).profile());
        open(c, 0);
        session.menu.edit(NAME);
    }

    private void delete(Category c, int index) {
        Text name = name(session.now().get(c).rules().get(index));
        session.edit(p -> new Exceptions.At(p, c, index).removed());
        session.menu.sayWithUndo(word("deleted", name));
    }

    Page page(Category place, String id) {
        for (Category c : Places.together(place)) {
            List<Rule> rules = session.now().get(c).rules();
            for (int i = 0; i < rules.size(); i++) if (id.equals(id(c, i))) return page(c, i, rules.get(i));
        }
        return null;
    }

    private Page page(Category c, int index, Rule rule) {
        if (!open.equals(id(c, index))) {
            open = id(c, index);
            showsTextures = rule.patterns().isEmpty();
            textures.clear();
        }
        Value<String> name = session.profile.part(p -> p.get(c).rules().get(index).name(), (p, text) -> text.length() > MOST_NAME ? p
                : p.with(c, p.get(c).withRule(index, p.get(c).rules().get(index).withName(text))));
        Runnable list = () -> session.menu.go(Places.path(c).get(0), EXCEPTIONS);
        Block head = Block.bar(Button.of(word("exceptions"), list).icon(Icon.LEFT), Control.field(word("name_hint"), name),
                Control.choice(part(), Arrays.asList(false, true), shows -> word(shows ? "exception.textures" : "exception.look")),
                Button.of(word("delete"), () -> {
                    delete(c, index);
                    list.run();
                }).small(Icon.TRASH));
        Runnable moveToTop = () -> {
            session.edit(p -> new Exceptions.At(p, c, index).movedTo(0));
            open = id(c, 0);
            open(c, 0);
        };
        if (showsTextures) return textures.page(c, index, rule, head, moveToTop).bottom(toLook(c, index, rule)).title(name(rule));
        Look look = Look.of(session, c, index);
        List<Block> body = new ArrayList<Block>();
        Block teams = teamsNotice(session, c);
        if (teams != null) body.add(teams);
        if (rule.patterns().isEmpty()) {
            body.add(Block.notice(Icon.INFO, word("exception.add_textures"),
                    Button.of(word("exception.textures"), () -> showsTextures = true)));
        } else {
            Block covered = coverageNotice(session, c, index, moveToTop);
            if (covered != null) body.add(covered);
        }
        body.addAll(looks.cards(look));
        return Page.of(body).title(name(rule))
                .top(head, LookPages.style(look), session.previews.exception(c, session.owners.textures(session.now(), c, index)));
    }

    private Block toLook(Category c, int index, Rule rule) {
        int owned = session.owners.textures(session.now(), c, index).size(), shadowed = session.owners.shadowed(session.now(), c, index);
        Button look = Button.of(word("exception.edit_look"), rule.patterns().isEmpty() ? null : () -> showsTextures = false);
        // A note takes only the room that is left, because the name of the group that covers this one can be a long pattern.
        return Block.bar(look.icon(Icon.PALETTE).main(), Control.note(null, statusOf(rule, owned, shadowed, blockerOf(session, c, index))));
    }

    private Value<Boolean> part() {
        return new Value<Boolean>() {
            @Override public Boolean get() { return showsTextures; }

            @Override public void set(Boolean next) { showsTextures = next; }
        };
    }
}
