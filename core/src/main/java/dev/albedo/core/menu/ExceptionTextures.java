package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Glob;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Tile;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** Chooses the textures of an exception: those that it has come first, then all others that fit the search. */
final class ExceptionTextures {
    interface Opener {
        void open(Category c, int index);
    }

    private final Session session;
    private final Opener opener;
    private final Value<String> typed = Value.of("");
    /** What the last tiles were made of, because the menu asks for the page in each tick. */
    private Rule tilesOf;
    private List<TextureFilter.Found> found = Collections.emptyList();
    private String text = "";
    private List<TextureFilter.Found> own = Collections.emptyList(), others = Collections.emptyList();
    /** The pattern for all textures that fit the search, or null. */
    private TextureFilter.Found all;

    ExceptionTextures(Session session, Opener opener) {
        this.session = session;
        this.opener = opener;
    }

    void clear() { typed.set(""); }

    Page page(Category c, int index, Rule rule, Block head) {
        String pattern = TextureFilter.toPattern(typed.get());
        Button every = Button.of(word("exception.all"), null);
        Block tiles;
        if (Glob.problem(pattern) != null) {
            tiles = Block.empty(word("exception.wrong"));
        } else {
            find(c, rule, pattern);
            if (own.isEmpty() && others.isEmpty()) {
                // The game loads the textures of a mob only when it draws one, so a name that is not there can still be right.
                tiles = Block.empty(word("exception.nothing"), Button.of(word("exception.anyway", pattern),
                        () -> add(c, index, session.filter.covered(session.now(), c, pattern))));
            } else {
                tiles = tiles(c, index, own, others);
            }
            if (all != null) every = Button.of(word("exception.all"), () -> add(c, index, all));
            else if (others.isEmpty() && !own.isEmpty()) every = Button.of(word("exception.remove_all"), () -> remove(c, index));
        }
        return Page.of(tiles).top(head, Block.bar(Control.search(word("exception.search"), typed), every));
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
