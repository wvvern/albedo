// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.menu.State.Region;
import dev.albedo.settingsui.internal.page.History;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.page.RowData.Kind;
import dev.albedo.settingsui.internal.port.Game;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The menu of one mod, or the home page: an arrow in the corner, the places at the left, one page, and a line at the bottom. An input meets
 * the menu as it was drawn. After it, the next frame asks for the page again and draws it; frames in which nothing changed show the same.
 */
public final class MenuView implements Game.View, Menu {
    private static final int BLINK = 500, NOTICE = 3500, NANOS = 1_000_000;
    private static final int LEAST_WIDTH = 320, LEAST_HEIGHT = 240;
    private static final float HOME = 258, THEME = 292;

    final Host host;
    final State state = new State();
    final Pages pages;
    final History<?> store;
    final Memory memory;
    private final Runnable back;
    private final boolean isHome;
    private final Changes changes;

    // As it was drawn.
    Sizes sizes;
    PageData page = new PageData();
    List<PlaceData> places = Collections.emptyList();
    Rows rows;
    private Ui ui;
    private List<Float> stops = Collections.emptyList();
    private float scroll, mostScroll;
    /** Real pixels for each unit of the menu, the most that this window has room for, and the units of the menu in one of the game. */
    private int scale, mostScale = 1;
    private float zoom = 1;
    private boolean changed = true, isGone;
    int changeCount;
    private int frames;
    private long blink;
    private String said = "";

    /** back: to the page before this menu. Null for the home page, which closes to the game. */
    MenuView(Host host, Function<Menu, Pages> pages, Memory memory, Runnable back) {
        this.host = host;
        this.memory = memory;
        this.back = back;
        this.pages = pages.apply(this);
        this.store = (History<?>) this.pages.store();
        this.changes = new Changes(this.pages);
        isHome = back == null;
        if (memory.path == null) memory.path = firstOf(this.pages.places());
    }

    @Override public void go(String... path) { go(Arrays.asList(path)); }

    void go(List<String> path) {
        memory.path = path;
        state.forget();
        changed = true;
    }

    @Override
    public void start(String rowId) {
        state.byKey = true;
        state.region = Region.PAGE;
        state.focus = state.reveal = rowId;
        state.sub = 0;
        // A row that is no field has no hit with this id, and nothing starts.
        state.start = rowId + "/0";
        changed = true;
    }

    @Override
    public void unfold(String foldId) {
        memory.folds.put(pathKey() + "/" + foldId, true);
        changed = true;
    }

    @Override public void say(Text text) { notice(text, false); }

    void notice(Text text, boolean bad) {
        state.notice = text.get();
        state.noticeIsBad = bad;
        state.noticeUntil = now() + NOTICE;
        host.game.say(state.notice);
        changed = true;
    }

    /** Runs what a mod wrote. When it fails, the menu goes on and says so. */
    void run(Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError failed) {
            host.failed("A control of the settings menu failed", failed);
            notice(Text.of("albedo.ui.failed"), true);
        }
        changed = true;
    }

    void redraw() { changed = true; }

    long now() { return host.clock.getAsLong() / NANOS; }

    @Override
    public void draw(Surface surface, float gameX, float gameY) {
        frames++;
        // The game can show a screen again that it closed before.
        isGone = false;
        mostScale = Math.max(1, Math.min(surface.width() / LEAST_WIDTH, surface.height() / LEAST_HEIGHT));
        // While the slider of the scale is held, it stays under the mouse.
        int wanted = host.looks.now().scale;
        if (!state.down || scale == 0) scale = wanted == 0 ? surface.scale() : Math.min(wanted, mostScale);
        zoom = (float) surface.scale() / scale;
        float width = (float) surface.width() / scale, height = (float) surface.height() / scale, mouseX = gameX * zoom, mouseY = gameY * zoom;
        long now = now(), phase = state.edit == null ? 0 : now / BLINK;
        boolean noticeEnds = state.notice != null && now >= state.noticeUntil;
        if (noticeEnds) state.notice = null;
        boolean resized = sizes == null || sizes.width != width || sizes.height != height || host.painter.scale() != scale;
        if (changed || resized || noticeEnds || phase != blink || host.shows != this || !ui.isSameAt(mouseX, mouseY)) {
            blink = phase;
            changed = false;
            build(surface, width, height, mouseX, mouseY);
            // What opened in this build can change what was drawn before it.
            if (changed) build(surface, width, height, mouseX, mouseY);
            changed = false;
            host.shows = this;
        }
        host.painter.show(surface);
    }

    private void build(Surface surface, float width, float height, float mouseX, float mouseY) {
        ask();
        boolean longNames = false;
        for (PlaceData place : places) longNames |= place.name.isData();
        sizes = isHome ? Sizes.ofHome(width, height, memory.path.isEmpty() ? HOME : THEME) : Sizes.of(width, height, longNames);
        boolean wasStarting = state.start != null;
        try {
            record(surface, mouseX, mouseY);
        } catch (Exception | LinkageError failed) {
            pageFailed(failed);
            record(surface, mouseX, mouseY);
        }
        if (state.region == Region.PAGE && state.focus != null && state.indexOf(state.focus) < 0) new Keyboard(this).refocus();
        if (!ui.finish()) changed = true;
        host.painter.end();
        state.start = state.startWith = null;
        if (wasStarting) changed = true;
        float[] letters = takesLetters();
        for (int i = 0; letters != null && i < letters.length; i++) letters[i] /= zoom;
        host.game.typing(letters);
        narrate(mouseX, mouseY);
    }

    private void record(Surface surface, float mouseX, float mouseY) {
        state.hits.clear();
        state.labels.clear();
        state.ring = null;
        state.order.clear();
        host.painter.begin(surface, scale, host.looks.theme()::color);
        ui = new Ui(host.painter, host.looks.theme(), sizes, state, mouseX, mouseY);
        rows = new Rows(ui, host, this::turnFold, now() / BLINK % 2 == 0);
        new Frame(this, ui).draw();
    }

    private void pageFailed(Throwable problem) {
        host.failed("The page " + memory.path + " of the settings menu failed", problem);
        page = (PageData) Page.of(Row.problem(Text.of("albedo.ui.failed")));
    }

    /** The open field, or the row where typing opens one. */
    private float[] takesLetters() {
        RowData row = state.byKey ? state.focused() : null;
        boolean starts = row != null && (row.kind == Kind.COLOR || row.kind == Kind.SLIDER);
        Hit hit = state.edit != null ? state.hit(state.edit.id) : null;
        if (hit != null) return new float[] {hit.x, hit.y, hit.x + hit.w, hit.y + hit.h};
        return state.edit != null || starts ? new float[] {sizes.left, sizes.top, sizes.right, sizes.bottom} : null;
    }

    /** Asks the mod for the places and the open page. */
    private void ask() {
        try {
            List<Place> all = pages.places();
            List<PlaceData> asked = new ArrayList<>();
            for (Place place : all) asked.add((PlaceData) place);
            places = asked;
            // A thing that is gone: one step up, then the first page.
            PageData next = pageAt(memory.path, all);
            for (int steps = 0; next == null && steps < 2; steps++) {
                List<String> path = steps == 0 && memory.path.size() > 2 ? memory.path.subList(0, 2) : firstOf(all);
                go(path);
                next = pageAt(path, all);
            }
            page = next == null ? new PageData() : next;
            for (PlaceData place : places) if (place.isChanges()) changeCount = changes.count(store.get(), all);
        } catch (Exception | LinkageError failed) {
            pageFailed(failed);
        }
    }

    private static List<String> firstOf(List<Place> places) {
        return places.isEmpty() ? Collections.emptyList() : ((PlaceData) places.get(0)).path;
    }

    private PageData pageAt(List<String> path, List<Place> all) {
        return path.equals(PlaceData.CHANGES) ? (PageData) changes.page(store.get(), all) : (PageData) pages.page(path);
    }

    /** Puts the rows of open folds behind them. */
    List<RowData> flat(List<RowData> from) {
        List<RowData> all = new ArrayList<>();
        for (RowData row : from) {
            all.add(row);
            if (row.kind != Kind.FOLD) continue;
            row.isOpen = memory.folds.getOrDefault(foldKey(row), row.isOpen && sizes.tall);
            if (!row.isOpen) continue;
            for (int i = 0; i < row.rows.size(); i++) {
                RowData inner = row.rows.get(i);
                if (i == 0) inner.section = false;
                all.add(inner);
            }
        }
        return all;
    }

    private String foldKey(RowData fold) { return pathKey() + "/" + fold.id; }

    String pathKey() { return String.join("/", memory.path); }

    Runnable turnFold(RowData fold) {
        boolean open = fold.isOpen;
        return () -> {
            memory.folds.put(foldKey(fold), !open);
            if (!open) state.revealTop = fold.id;
        };
    }

    /** spots: the rows of the page. room: the height that there is for them. Returns how far the page is scrolled: always to a whole row. */
    float scroll(List<Spot> spots, float width, float room) {
        stops = new ArrayList<>();
        float end = 0;
        for (Spot spot : spots) {
            boolean cells = !spot.isOfList() && spot.row().kind == Kind.CELLS;
            float each = Sizes.CONTROL + 2;
            for (float y = 0; y == 0 || cells && y < spot.h; y += each) {
                if (stops.isEmpty() || stops.get(stops.size() - 1) < spot.y + y) stops.add(spot.y + y);
            }
            end = Math.max(end, spot.y + spot.h);
        }
        float over = end - room;
        mostScroll = over <= 0 ? 0 : stopFrom(over);
        boolean isNew = !memory.scroll.containsKey(pathKey());
        scroll = isNew ? 0 : memory.scroll.get(pathKey());
        int sub = state.sub;
        Spot shown = spot(spots, state.reveal), first = spot(spots, state.revealTop);
        if (isNew && shown == null) {
            // A page opens where the chosen name is.
            for (Spot spot : spots) {
                int chosen = spot.isOfList() ? -1 : spot.row().chosenCell();
                if (chosen < 0 || shown != null) continue;
                shown = spot;
                sub = chosen;
            }
        }
        if (shown != null) {
            float top = shown.y - 4, bottom = shown.y + Math.min(shown.h, room - 12) + 6, before = scroll;
            if (!shown.isOfList() && shown.row().kind == Kind.CELLS) {
                top = shown.y + sub / rows.columns(shown.row(), width) * (Sizes.CONTROL + 2) - 4;
                bottom = top + Sizes.CONTROL + 10;
            }
            scroll = scroll > top ? Math.max(0, top) : scroll < bottom - room ? bottom - room : scroll;
            if (scroll > before) scroll = stopFrom(scroll);
        }
        if (first != null) scroll = first.y;
        state.reveal = state.revealTop = null;
        float nearest = 0;
        for (float stop : stops) if (Math.abs(stop - scroll) < Math.abs(nearest - scroll)) nearest = stop;
        scroll = Math.min(nearest, mostScroll);
        memory.scroll.put(pathKey(), scroll);
        return scroll;
    }

    private float stopFrom(float y) {
        for (float stop : stops) if (stop >= y) return stop;
        return stops.isEmpty() ? 0 : stops.get(stops.size() - 1);
    }

    private static Spot spot(List<Spot> spots, String id) {
        if (id == null) return null;
        for (Spot spot : spots) if (!spot.isOfList() && spot.row().id.equals(id)) return spot;
        for (Spot spot : spots) if (spot.isOfList() && spot.row().id.equals(id)) return spot;
        return null;
    }

    float mostScroll() { return mostScroll; }

    void scrollTo(float y) {
        memory.scroll.put(pathKey(), y);
        changed = true;
    }

    void scrollBy(int rows) {
        int at = 0;
        while (at < stops.size() - 1 && stops.get(at) < scroll) at++;
        if (!stops.isEmpty()) scrollTo(Math.min(mostScroll, stops.get(Math.max(0, Math.min(stops.size() - 1, at + rows)))));
    }

    @Override
    public void press(float gameX, float gameY) {
        if (sizes == null) return;
        float x = gameX * zoom, y = gameY * zoom;
        state.hadInput = true;
        Hit hit = null;
        for (Hit each : state.hits) if (each.has(x, y)) hit = each;
        state.byKey = false;
        if (state.edit != null && !(hit != null && hit.id.equals(state.edit.id))) takeEdit();
        if (state.waiting != null && !(hit != null && hit.id.equals(state.waiting.id))) state.waiting = null;
        state.down = true;
        state.pressed = hit == null ? "" : hit.id;
        state.dragging = hit == null ? null : hit.drag;
        store.begin(null, memory.path);
        changed = true;
        if (state.list != null && (state.listBox == null || !state.listBox.has(x, y))) {
            // A click outside only closes the list.
            state.closeList();
            return;
        }
        if (hit == null) return;
        if (hit.row != null) {
            state.focus = hit.row;
            state.region = Region.PAGE;
            state.sub = hit.sub;
        }
        State.Point click = hit.click;
        if (click != null) run(() -> click.at(x, y));
    }

    @Override
    public void drag(float x, float y) {
        State.Point drag = state.dragging;
        if (drag != null) run(() -> drag.at(x * zoom, y * zoom));
    }

    @Override
    public void release() {
        if (!state.down) return;
        state.down = false;
        state.pressed = null;
        state.dragging = null;
        run(store::end);
    }

    @Override
    public void wheel(int by) {
        if (state.list == null) scrollBy(by * 2);
        else state.listTop += by;
        changed = true;
    }

    @Override
    public void tick() {
        // A look that is being dragged is not in the file yet.
        if (!state.down) host.tick();
        changed = true;
    }

    @Override
    public boolean key(String key, boolean ctrl, boolean shift) {
        if (sizes == null || state.down) return true;
        boolean[] used = {true};
        run(() -> used[0] = new Keyboard(this).key(key, ctrl, shift));
        state.hadInput = true;
        return used[0];
    }

    @Override public boolean takesKey() { return state.waiting != null; }

    @Override
    public void type(String text) {
        if (sizes == null || state.down) return;
        run(() -> new Keyboard(this).type(text));
        state.hadInput = true;
    }

    /** What was typed counts; a wrong text is dropped. */
    void takeEdit() {
        Edit edit = state.edit;
        state.edit = null;
        if (edit == null || edit.field.live || edit.text.equals(edit.field.value)) return;
        step(null, () -> edit.field.put.test(edit.text));
    }

    /** One step for Undo. kind: see History.begin. */
    void step(Object kind, Runnable action) {
        store.begin(kind, memory.path);
        run(action);
        run(store::end);
    }

    void undo(boolean redo) {
        takeEdit();
        state.closeList();
        run(() -> {
            if (!(redo ? store.redo() : store.undo())) return;
            // A step from outside of the menu, such as a key of the mod, has no page.
            if ((isHome || !store.path().isEmpty()) && !store.path().equals(memory.path)) go(store.path());
            state.edit = null;
        });
    }

    /** One step back: from a thing to its list, from a place to the page before this menu. */
    void up() {
        takeEdit();
        if (page.back != null) go(page.back);
        else if (isHome) host.game.close();
        else back.run();
    }

    boolean hasArrow() { return !isHome || page.back != null; }

    boolean isHome() { return isHome; }

    int mostScale() { return mostScale; }

    void close() { host.game.close(); }

    @Override
    public void left() {
        if (isGone) return;
        isGone = true;
        takeEdit();
        // First of all, so that nothing that fails here costs a change of the player.
        run(store::left);
        host.game.typing(null);
        if (host.shows == this) run(host.painter::clear);
    }

    /** Reads what has the keyboard, else what is under the mouse, once. */
    private void narrate(float mouseX, float mouseY) {
        Hit hit = null;
        RowData row = state.byKey ? state.focused() : null;
        if (state.byKey && row == null) hit = state.hit(focusedHit());
        if (!state.byKey) for (Hit each : state.hits) if (each.has(mouseX, mouseY)) hit = each;
        String words = state.byKey && state.edit != null ? "" : row != null ? rows.spoken(row) : hit == null ? "" : hit.spoken;
        if (words.equals(said)) return;
        said = words;
        if (!words.isEmpty() && !state.down) host.game.say(words);
    }

    /** The middle of a part of the menu such as "done" or "Color#hex" in GUI units of the game, or null when it is not on the screen. */
    public float[] middleOf(String id) {
        Hit hit = state.hit(id);
        return hit == null ? null : new float[] {(hit.x + hit.w / 2) / zoom, (hit.y + hit.h / 2) / zoom};
    }

    /** What the narrator would say of each part that takes the mouse, by its id. */
    public Map<String, String> parts() {
        Map<String, String> parts = new LinkedHashMap<>();
        for (Hit hit : state.hits) parts.put(hit.id, hit.spoken);
        return parts;
    }

    /** What has the keyboard: the id of a row, or of a button or place. Null without one. */
    public String focus() { return state.byKey ? focusedHit() : null; }

    public List<String> path() { return memory.path; }

    /** The places, and the tabs of the open page. */
    public List<List<String>> paths() {
        List<List<String>> paths = new ArrayList<>();
        for (PlaceData place : places) paths.add(place.path);
        for (PageData.Tab tab : page.tabs) paths.add(tab.path);
        return paths;
    }

    /** How often it was drawn. */
    public int frames() { return frames; }

    /** Opens a page, as a click on the way to it would. */
    public void open(List<String> path) { go(path); }

    public String notice() { return state.notice; }

    /** Words over other words or outside of the menu, and parts over parts of other rows. */
    public List<String> overlaps() {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < state.labels.size(); i++) {
            State.Label a = state.labels.get(i);
            boolean inside = a.x >= sizes.left && a.x + a.w <= sizes.right + 1 && a.y >= sizes.top && a.y + 7 <= sizes.bottom;
            if (!inside) found.add(a.text + " is outside of the menu");
            for (State.Label b : state.labels.subList(0, i)) {
                if (a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + 7 && b.y < a.y + 7) found.add(a.text + " lies over " + b.text);
            }
            if (isCut(a, state.ring)) found.add("the ring cuts through " + a.text);
        }
        return found;
    }

    private static boolean isCut(State.Label label, float[] ring) {
        if (ring == null || label.x >= ring[2] || label.x + label.w <= ring[0] || label.y >= ring[3] || label.y + 7 <= ring[1]) return false;
        return label.x < ring[0] || label.x + label.w > ring[2] || label.y < ring[1] || label.y + 7 > ring[3];
    }

    /** Words that were too long for their place, without names from outside. */
    public List<String> cuts() {
        List<String> cuts = new ArrayList<>();
        for (State.Label label : state.labels) if (!label.mayBeCut && !label.text.equals(label.whole)) cuts.add(label.whole);
        return cuts;
    }

    private String focusedHit() {
        return state.region == Region.SIDE ? "place/" + openPlace() : state.focus;
    }

    /** The place with the longest path that the open path begins with, or -1. */
    int openPlace() {
        int best = -1;
        for (int i = 0; i < places.size(); i++) {
            List<String> path = places.get(i).path;
            if (beginsWith(memory.path, path) && (best < 0 || path.size() > places.get(best).path.size())) best = i;
        }
        return best;
    }

    static boolean beginsWith(List<String> path, List<String> start) {
        return path.size() >= start.size() && path.subList(0, start.size()).equals(start);
    }
}
