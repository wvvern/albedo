package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Tile;
import dev.albedo.settingsui.internal.page.BlockData;
import dev.albedo.settingsui.internal.page.ControlData;
import dev.albedo.settingsui.internal.page.History;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.text.Words;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The pages of Albedo without the window around them: a test uses their rows and buttons by their names. */
final class OpenMenu implements Menu {
    private final Pages pages;
    private List<String> path;
    /** What the menu said last, and the row whose field it opened last. */
    String said, editing;

    OpenMenu(Albedo albedo, String... path) {
        Words.install(Albedo.MOD_ID, key -> null, problem -> {
            throw new AssertionError(problem);
        });
        pages = new AlbedoMenu(albedo).pages(this);
        go(path);
    }

    @Override public void go(String... words) { path = Arrays.asList(words); }

    @Override public void edit(String id) { editing = id; }

    @Override public void say(Text text) { said = text.get(); }

    @Override public void sayWithUndo(Text text) { say(text); }

    OpenMenu open(String at) {
        go(at.split("/"));
        return this;
    }

    String path() { return String.join("/", path); }

    /** Null when the path has none. */
    PageData page() { return (PageData) pages.page(path); }

    private List<BlockData> blocks() {
        PageData page = page();
        List<BlockData> all = new ArrayList<BlockData>(page.top);
        all.addAll(page.blocks);
        if (page.bottom != null) all.addAll(page.bottom);
        for (int i = 0; i < all.size(); i++) {
            all.addAll(all.get(i).left);
            all.addAll(all.get(i).right);
        }
        return all;
    }

    List<RowData> rows() {
        List<RowData> out = new ArrayList<RowData>();
        for (BlockData block : blocks()) out.addAll(block.rows);
        return out;
    }

    boolean has(String id) { return rows().stream().anyMatch(row -> row.id.equals(id)); }

    RowData row(String id) { return rows().stream().filter(row -> row.id.equals(id)).findFirst().orElseThrow(() -> new AssertionError("no " + id)); }

    List<String> tabs() {
        List<String> out = new ArrayList<String>();
        for (PageData.Tab tab : page().tabs) out.add(tab.name.get());
        return out;
    }

    /** The first control of a row that has a value. */
    ControlData control(String id) {
        for (Control c : row(id).controls) if (c instanceof ControlData && ((ControlData) c).value() != null) return (ControlData) c;
        throw new AssertionError("no value in " + id);
    }

    OpenMenu set(String id, Object value) {
        control(id).value().set(value);
        return this;
    }

    List<String> options(String id) {
        List<String> out = new ArrayList<String>();
        for (Text each : choice(id).options) out.add(each.get());
        return out;
    }

    private ControlData choice(String id) {
        for (Control c : row(id).controls) if (c instanceof ControlData && !((ControlData) c).options.isEmpty()) return (ControlData) c;
        throw new AssertionError("no choice in " + id);
    }

    OpenMenu choose(String id, String word) {
        int at = options(id).indexOf(word);
        if (at < 0) throw new AssertionError(word + " is not in " + options(id));
        choice(id).choose(at);
        return this;
    }

    /** Presses a button of a row, or an entry of the menu of one. */
    OpenMenu press(String id, String name) {
        button(id, name).action().run();
        return this;
    }

    Button button(String id, String name) {
        List<String> names = new ArrayList<String>();
        for (Control c : row(id).controls) {
            if (!(c instanceof Button)) continue;
            Button button = (Button) c;
            names.add(button.name().get());
            if (button.name().get().equals(name)) return button;
            Popup popup = button.popup() == null ? null : button.popup().get();
            if (popup == null || !popup.isMenu()) continue;
            for (Button entry : popup.entries()) {
                names.add(entry.name().get());
                if (entry.name().get().equals(name)) return entry;
            }
        }
        throw new AssertionError("no " + name + " in " + names);
    }

    private BlockData tilesBlock() {
        for (BlockData block : blocks()) if (block.kind == BlockData.Kind.TILES) return block;
        return null;
    }

    /** The names of the tiles, where a chosen one has a * after it. */
    List<String> tiles() {
        List<String> out = new ArrayList<String>();
        BlockData block = tilesBlock();
        for (int i = 0; block != null && i < block.count; i++) {
            Tile tile = block.tile.apply(i);
            out.add(tile.name().get() + (tile.isChosen() ? "*" : ""));
        }
        return out;
    }

    OpenMenu tile(String name) {
        tilesBlock().tile.apply(tiles().indexOf(name)).press().run();
        return this;
    }

    /** Moves a row of the list that has it. */
    OpenMenu move(String id, int to) {
        for (BlockData block : blocks()) {
            for (int i = 0; i < block.rows.size(); i++) {
                if (!block.rows.get(i).id.equals(id) || block.move == null) continue;
                block.move.move(i, to);
                return this;
            }
        }
        throw new AssertionError("no " + id);
    }

    OpenMenu undo() {
        if (!((History<?>) pages.store()).undo()) throw new AssertionError("nothing to take back");
        return this;
    }

    Pages pages() { return pages; }
}
