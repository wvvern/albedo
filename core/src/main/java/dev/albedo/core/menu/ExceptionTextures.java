package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Glob;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Tile;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class ExceptionTextures {
    interface Opener {
        void open(Category c, int index);
    }

    private final Session session;
    private final Opener opener;
    private final Value<String> typed = Value.of("");
    private Rule tilesOf;
    private List<TextureFilter.Found> found = Collections.emptyList();
    private String text = "";
    private List<TextureFilter.Found> own = Collections.emptyList(), others = Collections.emptyList();
    private TextureFilter.Found all;

    ExceptionTextures(Session session, Opener opener) {
        this.session = session;
        this.opener = opener;
    }

    void clear() { typed.set(""); }

    Page page(Category c, int index, Rule rule, Block head, Runnable moveToTop) {
        String pattern = TextureFilter.toPattern(typed.get());
        String problem = Glob.problem(pattern);
        if (problem != null) {
            return Page.of(Block.notice(Icon.ALERT, word("exception.wrong", problem)))
                    .top(head, searchBar(Button.of(word("exception.all"), null)));
        }
        find(c, rule, pattern);
        List<Block> blocks = new ArrayList<Block>();
        Block covered = ExceptionPages.coverageNotice(session, c, index, moveToTop);
        if (covered != null) blocks.add(covered);
        if (!own.isEmpty() || !others.isEmpty()) {
            blocks.add(tiles(c, index, own, others));
        } else if (pattern.isEmpty()) {
            blocks.add(Block.empty(word("exception.none_loaded")));
        } else {
            // The game loads the textures of a mob only when it draws one, so a name that is not there can still be right.
            blocks.add(Block.empty(word("exception.nothing"), Button.of(word("exception.anyway", pattern),
                    () -> add(c, index, session.filter.covered(session.now(), c, pattern)))));
        }
        return Page.of(blocks).top(head, searchBar(everyButton(c, index)));
    }

    private Block searchBar(Button every) {
        return Block.bar(Control.search(word("exception.search"), typed), every);
    }

    private Button everyButton(Category c, int index) {
        if (all != null) {
            Text label = all.category() != c
                    ? word("exception.all_in", all.count(), Text.of(Places.text(all.category())))
                    : all.count() > 1 ? word("exception.all_count", all.count()) : word("exception.all");
            return Button.of(label, () -> add(c, index, all));
        }
        if (others.isEmpty() && !own.isEmpty()) return Button.of(word("exception.remove_all"), () -> remove(c, index));
        return Button.of(word("exception.all"), null);
    }

    private void find(Category c, Rule rule, String pattern) {
        Profile p = session.now();
        List<Category> places = rule.patterns().isEmpty() ? Places.together(c) : Collections.singletonList(c);
        List<TextureFilter.Found> next = session.filter.find(p, places, typed.get());
        if (next == found && rule.equals(tilesOf) && pattern.equals(text)) return;
        found = next;
        tilesOf = rule;
        text = pattern;
        own = new ArrayList<TextureFilter.Found>();
        others = new ArrayList<TextureFilter.Found>();
        all = null;
        for (String each : rule.patterns()) {
            if (Glob.isRegex(pattern) || each.contains(pattern.replace("*", ""))) own.add(session.filter.covered(p, c, each));
        }
        for (TextureFilter.Found f : next) {
            boolean mine = f.category() == c && (rule.patterns().contains(f.pattern()) || !f.all() && rule.matches(f.id()));
            if (mine || f.count() == 0) continue;
            if (!f.all() || f.particle() != null) others.add(f);
            else if (all == null) all = f;
        }
        if (all == null && others.size() == 1) all = others.get(0);
    }

    private Block tiles(Category c, int index, List<TextureFilter.Found> has, List<TextureFilter.Found> more) {
        return Block.tiles(has.size() + more.size(), i -> {
            boolean chosen = i < has.size();
            TextureFilter.Found f = chosen ? has.get(i) : more.get(i - has.size());
            return Tile.of(name(f), f.id() == null ? null : session.previews.icons().of(f.category(), f.id()), chosen,
                    chosen ? () -> remove(c, index, f.pattern()) : () -> add(c, index, f));
        });
    }

    private static Text name(TextureFilter.Found f) {
        String name = Exceptions.nameOf(f.pattern());
        if (f.particle() != null) return word("exception.particle", f.particle().replace('_', ' '), name.isEmpty() ? f.pattern() : name);
        boolean part = f.pattern().length() > 2 && f.pattern().equals("*" + f.pattern().replace("*", "") + "*");
        if (part) return word("exception.all_with", f.pattern().substring(1, f.pattern().length() - 1));
        if (name.isEmpty()) return Text.data(f.pattern());
        return f.all() ? word("exception.several", name) : Text.data(name);
    }

    private void remove(Category c, int index, String pattern) {
        session.edit(p -> Exceptions.withoutTexture(new Exceptions.At(p, c, index), pattern).profile());
    }

    private void remove(Category c, int index) {
        List<TextureFilter.Found> gone = new ArrayList<TextureFilter.Found>(own);
        session.edit(p -> {
            Exceptions.At at = new Exceptions.At(p, c, index);
            for (TextureFilter.Found f : gone) at = Exceptions.withoutTexture(at, f.pattern());
            return at.profile();
        });
    }

    private void add(Category c, int index, TextureFilter.Found f) {
        boolean moves = f.category() != c;
        session.edit(p -> Exceptions.withTexture(new Exceptions.At(p, c, index), f.category(), f.pattern(), f.id(), f.average()).profile());
        if (moves) opener.open(f.category(), 0);
    }
}
