package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Rule;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The textures with a look of their own: their list, and a page for each. */
final class ExceptionPages {
    static final String EXCEPTIONS = "exceptions";
    private static final int MOST_NAME = 32, MOST_PICTURES = 5;
    /** The field with the name of the open exception. */
    private static final String NAME = "albedo.name_hint";

    private final Session session;
    private final LookPages looks;
    private final ExceptionTextures textures;
    /** The last word of the path of the open exception, and whether its page shows the textures in place of the look. */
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

    /** @param place the place in the list at the side, whose textures can be in several categories */
    Page list(Category place) {
        open = "";
        List<Block> blocks = new ArrayList<Block>();
        for (Category c : Places.together(place)) {
            List<Row> rows = rows(c);
            if (!rows.isEmpty()) blocks.add(Block.ordered(rows, (from, to) -> session.edit(p -> new Exceptions.At(p, c, from).movedTo(to))));
        }
        Button add = Button.of(word("exception.add"), () -> add(place)).icon(Icon.PLUS);
        if (blocks.isEmpty()) return Page.of(Block.empty(word("exception.none"), add.main()));
        blocks.add(Block.bar(add));
        return Page.of(blocks);
    }

    private List<Row> rows(Category c) {
        CategorySettings cs = session.now().get(c);
        List<Row> rows = new ArrayList<Row>();
        Set<String> ids = new HashSet<String>();
        for (int i = 0; i < cs.rules().size(); i++) {
            int index = i;
            Rule rule = cs.rules().get(i);
            String id = Places.id(c) + "/" + rule.displayName();
            while (!ids.add(id)) id += "+";
            Runnable edit = () -> open(c, index);
            Style style = Style.of(cs, rule);
            Button copy = Button.of(word("copy"), () -> session.edit(p -> new Exceptions.At(p, c, index).copied())).icon(Icon.COPY);
            Button delete = Button.of(word("delete"), () -> delete(c, index)).icon(Icon.TRASH).red().gap();
            rows.add(Row.of(name(rule), Control.pictures(pictures(c, i)), Control.word(Look.of(session, c, i).name(style)),
                    Button.of(word("edit"), edit).icon(Icon.PENCIL), Button.more(copy, delete)).id(id).opens(edit));
        }
        return rows;
    }

    private List<Image> pictures(Category c, int index) {
        List<Image> out = new ArrayList<Image>();
        List<String> ids = session.owners.textures(session.now(), c, index);
        for (String id : ids.subList(0, Math.min(MOST_PICTURES, ids.size()))) {
            Image img = session.previews.icons().of(c, id);
            if (img != null) out.add(img);
        }
        return out;
    }

    private static Text name(Rule rule) {
        return rule.name().isEmpty() && rule.patterns().isEmpty() ? word("exception.new") : Text.data(rule.displayName());
    }

    private void add(Category c) {
        session.edit(p -> Exceptions.added(p, c).profile());
        open(c, 0);
        session.menu.edit(NAME);
    }

    private void delete(Category c, int index) {
        Text name = name(session.now().get(c).rules().get(index));
        session.edit(p -> new Exceptions.At(p, c, index).removed());
        session.menu.sayWithUndo(word("deleted", name));
    }

    /** Null for one that is gone. */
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
        if (showsTextures) return textures.page(c, index, rule, head).title(name(rule));
        Look look = Look.of(session, c, index);
        return Page.of(looks.cards(look)).title(name(rule))
                .top(head, LookPages.style(look), session.previews.exception(c, session.owners.textures(session.now(), c, index)));
    }

    private Value<Boolean> part() {
        return new Value<Boolean>() {
            @Override public Boolean get() { return showsTextures; }

            @Override public void set(Boolean next) { showsTextures = next; }
        };
    }
}
