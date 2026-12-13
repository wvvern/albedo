package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Glob;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The textures with a look of their own: their list, and a page for each. */
final class ExceptionPages {
    private static final int MOST_NAME = 32, COLUMNS = 3, COLUMN_WIDTH = 145;
    private static final String FILTER = "filter", FOLD = "textures", TEXTURES = "albedo.exception.textures";

    private final Session session;
    private final LookPages looks;
    private final Value<String> typed = Value.of("");

    ExceptionPages(Session session, LookPages looks) {
        this.session = session;
        this.looks = looks;
    }

    static String[] path(Category c, int index) {
        return new String[]{Places.path(c).get(0), LookPages.EXCEPTIONS, Places.id(c), String.valueOf(index)};
    }

    /** @param place the place in the list at the side, whose textures can be in several categories */
    Page list(Category place) {
        Profile p = session.now();
        List<Category> all = Places.together(place);
        List<Row> rows = new ArrayList<Row>();
        for (Category c : all) {
            for (int i = 0; i < p.get(c).rules().size(); i++) rows.add(row(p, c, i, c != place));
        }
        Button add = Button.of(word("exception.new"), () -> add(place));
        Button remove = Button.of(word("exception.remove_all"), () -> session.edit(now -> {
            for (Category c : all) now = now.with(c, now.get(c).withoutRules());
            return now;
        }));
        Page page = Page.of(rows.isEmpty() ? Row.buttons(add) : Row.buttons(add, remove)).back(Places.id(place)).title(word("exceptions"));
        if (!rows.isEmpty()) rows.get(0).section();
        return page.add(rows.toArray(new Row[0]));
    }

    /** @param withPlace whether the row says where the textures are */
    Row row(Profile p, Category c, int i, boolean withPlace) {
        Row row = Row.link(name(p.get(c).rules().get(i)), () -> session.menu.go(path(c, i))).id(Places.id(c) + "/" + i)
                .swatch(session.owners.color(p, c, i));
        if (withPlace) row.value(Text.of(Places.text(c)));
        Change change = session.change(c, i);
        return change == null ? row : row.changed(true, () -> session.reset(change.id()));
    }

    static Text name(Rule rule) {
        return rule.name().isEmpty() && rule.patterns().isEmpty() ? word("exception.new_name") : Text.data(rule.displayName());
    }

    private void add(Category c) {
        session.edit(p -> Exceptions.added(p, c).profile());
        typed.set("");
        session.menu.go(path(c, 0));
        session.menu.start(FILTER);
    }

    // ---- one exception

    /** Null for one that is gone. */
    Page page(Category c, int index) {
        Profile p = session.now();
        CategorySettings cs = p.get(c);
        if (index < 0 || index >= cs.rules().size()) return null;
        Rule rule = cs.rules().get(index);
        Value<String> name = at(c, index).part(r -> name(r).get(), (r, text) -> r.withName(text.trim()));
        Page page = Page.of().back(Places.path(c).get(0), LookPages.EXCEPTIONS)
                .title(name, text -> !text.trim().isEmpty() && text.length() <= MOST_NAME)
                .order(index == 0 ? null : () -> move(c, index, -1), index == cs.rules().size() - 1 ? null : () -> move(c, index, 1))
                .remove(() -> {
                    session.edit(now -> new Exceptions.At(now, c, index).removed());
                    session.menu.go(Places.path(c).get(0), LookPages.EXCEPTIONS);
                });
        if (rule.patterns().isEmpty()) return page.add(textures(c, index, rule));
        page.picture(session.drawings.wall(c, session.owners.textures(p, c, index)));
        look(page, c, index, cs, rule);
        return page.add(Row.fold(Text.of(TEXTURES), null, textures(c, index, rule)).id(FOLD));
    }

    private Value<Rule> at(Category c, int index) {
        return session.profile.part(p -> p.get(c).rules().get(index), (p, rule) -> p.with(c, p.get(c).withRule(index, rule)));
    }

    private void move(Category c, int index, int by) {
        session.edit(p -> new Exceptions.At(p, c, index).moved(by).profile());
        session.menu.go(path(c, index + by));
    }

    private void look(Page page, Category c, int index, CategorySettings cs, Rule rule) {
        Profile base = session.base();
        Rule was = base == null ? null : Exceptions.base(new Exceptions.At(session.now(), c, index), base);
        List<Style> styles = new ArrayList<Style>(Style.of(c));
        styles.add(0, Style.AS_PLACE);
        Value<Style> style = value(c, index, now -> Style.of(now, now.rules().get(index)), (now, s) -> s.in(now, now.rules().get(index)),
                was == null ? null : Style.of(base.get(c), was), null);
        page.add(Row.choice(word("look.style"), style, styles,
                s -> s == Style.AS_PLACE ? Text.of(s.text(), Text.of(Places.text(c))) : Text.of(s.text())));
        List<Row> more = new ArrayList<Row>();
        for (LookSetting<?> s : LookSetting.ALL) {
            if (!s.works(c, cs, rule) || !looks.offers(s, cs.lookOf(rule), c, index)) continue;
            Row row = row(s, c, index, was, base);
            if (s == LookSetting.COLOR) page.add(row);
            else more.add(LookPages.spaced(row, s, c));
        }
        if (looks.stands(cs.lookOf(rule), c)) more.add(Row.note(word("look.rainbow_stands")));
        if (!more.isEmpty()) page.add(Row.more(more.toArray(new Row[0])).open());
    }

    private <T> Row row(LookSetting<T> s, Category c, int index, Rule was, Profile base) {
        CategorySettings cs = session.now().get(c);
        return SettingRows.look(s, value(c, index, now -> s.get(now, now.rules().get(index)), (now, v) -> s.with(now, now.rules().get(index), v),
                was == null ? null : s.base(cs, base.get(c), was), now -> s.reset(now, now.rules().get(index), base.get(c), was)));
    }

    private interface With<T> {
        Rule with(CategorySettings place, T value);
    }

    /** @param reset brings the base back in another way than setting it, or null */
    private <T> Value<T> value(Category c, int index, Function<CategorySettings, T> get, With<T> with, T base,
                               Function<CategorySettings, Rule> reset) {
        return new Value<T>() {
            private void change(Function<CategorySettings, Rule> change) {
                session.edit(p -> p.with(c, p.get(c).withRule(index, change.apply(p.get(c)))));
            }

            @Override public T get() { return get.apply(session.now().get(c)); }

            @Override public void set(T next) { change(cs -> with.with(cs, next)); }

            @Override public void edit(UnaryOperator<T> change) { set(change.apply(get())); }

            @Override public T base() { return base; }

            @Override
            public void reset() {
                if (reset == null) set(base);
                else change(reset);
            }
        };
    }

    // ---- its textures

    private Row[] textures(Category c, int index, Rule rule) {
        Profile p = session.now();
        Row filter = Row.filter(word("exception.filter"), typed).id(FILTER);
        List<TextureFilter.Found> cells = new ArrayList<TextureFilter.Found>();
        String text = TextureFilter.toPattern(typed.get());
        if (Glob.problem(text) != null) return new Row[]{filter, Row.problem(word("exception.wrong")).id("wrong")};
        for (String pattern : rule.patterns()) {
            if (Glob.isRegex(text) || pattern.contains(text.replace("*", ""))) cells.add(session.filter.covered(p, c, pattern));
        }
        int own = cells.size();
        List<Category> places = rule.patterns().isEmpty() ? Places.together(c) : Collections.singletonList(c);
        for (TextureFilter.Found f : session.filter.find(p, places, typed.get())) {
            boolean mine = f.category() == c && (rule.patterns().contains(f.pattern()) || !f.all() && rule.matches(f.id()));
            if (!mine) cells.add(f);
        }
        if (cells.isEmpty() && !text.isEmpty()) {
            // The game loads the textures of a mob only when it draws one, so a name that is not there can still be right.
            filter.enter(() -> add(c, index, session.filter.covered(p, c, text)));
            return new Row[]{filter, Row.note(word("exception.not_loaded")).id("not_loaded")};
        }
        filter.enter(cells.size() == own ? null : () -> add(c, index, cells.get(own)));
        if (cells.isEmpty()) return new Row[]{filter};
        return new Row[]{filter, Row.cells(Text.of(TEXTURES), cells.size(), i -> {
            TextureFilter.Found f = cells.get(i);
            Cell cell = Cell.of(name(f), i < own ? () -> remove(c, index, f.pattern()) : () -> add(c, index, f)).chosen(i < own);
            if (f.id() != null) cell.swatch(session.owners.color(p, f.category(), f.id())).detail(f.all() ? f.pattern() : f.id());
            if (f.count() == 0 && f.id() != null) return cell.note(word("exception.bits_off"));
            return f.all() ? cell.note(Text.number(f.count())) : f.owner() != null && i >= own ? cell.note(Text.data(f.owner())) : cell;
        }).columns(COLUMNS, COLUMN_WIDTH)};
    }

    private static Text name(TextureFilter.Found f) {
        String name = Exceptions.nameOf(f.pattern());
        if (f.particle() != null) return word("exception.particle", f.particle().replace('_', ' '), name.isEmpty() ? f.pattern() : name);
        boolean part = f.pattern().length() > 2 && f.pattern().equals("*" + f.pattern().replace("*", "") + "*");
        if (part) return word("exception.all_with", f.pattern().substring(1, f.pattern().length() - 1));
        return Text.data(name.isEmpty() || f.all() ? f.pattern() : name);
    }

    private void remove(Category c, int index, String pattern) {
        boolean last = session.now().get(c).rules().get(index).patterns().size() == 1;
        session.edit(p -> Exceptions.withoutTexture(new Exceptions.At(p, c, index), pattern).profile());
        if (last) typed.set("");
    }

    private void add(Category c, int index, TextureFilter.Found f) {
        boolean first = session.now().get(c).rules().get(index).patterns().isEmpty();
        int to = first && f.category() != c ? 0 : index;
        session.edit(p -> Exceptions.withTexture(new Exceptions.At(p, c, index), f.category(), f.pattern(), f.id(), f.average()).profile());
        if (!first) return;
        session.menu.go(path(f.category(), to));
        session.menu.unfold(FOLD);
        session.menu.start(FILTER);
    }
}
