// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.menu.State.Over;
import dev.albedo.settingsui.internal.page.BlockData;
import dev.albedo.settingsui.internal.page.History;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.port.Game;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public final class MenuView implements Game.View, Menu {
    private static final int BLINK = 500, NOTE = 5000, TIP = 600, FADE = 100, SWITCH = 120, NANOS = 1_000_000, TRIES = 4, REFRESH = 5;
    private static final float WHEEL = 100, LINE = 46;
    private static final float STILL = 4;

    final Host host;
    final State state = new State();
    final History<?> store;
    PageData page = new PageData(Collections.emptyList());
    List<PlaceData> places = Collections.emptyList();
    private final Pages pages;
    private final Memory memory;
    private final Runnable back;
    private final Runnable origin;
    private final HeldKeys held;
    private final boolean isHome;

    private Sizes sizes;
    private Ui ui;
    private Popovers over;
    private float viewTop, viewHeight, mostScroll;
    private float heldBar;
    private float homeHeight = 1;
    private float zoom = 1, tipX, tipY;
    private boolean changed = true, isGone, isSaved = true;
    private Consumer<String> takesKey;
    private String closedWith;
    private long opened;
    private float hidden;
    private long moves, blink, tipSince = Long.MAX_VALUE;
    private String tip, said = "";
    private final boolean followsAnother;
    private boolean showsTip;
    private int frames, builds, ticks;

    MenuView(Host host, Function<Menu, Pages> pages, Memory memory, Runnable back, Runnable parent) {
        this.host = host;
        this.memory = memory;
        this.back = back;
        this.pages = pages.apply(this);
        this.store = (History<?>) this.pages.store();
        isHome = back == null;
        // Skip fade-in when transitioning from another open settings menu.
        followsAnother = host.meeting.isShown();
        origin = followsAnother ? host.meeting.origin() : parent;
        held = new HeldKeys(host.game);
    }

    @Override public void go(String... path) { go(Arrays.asList(path)); }

    void go(List<String> path) {
        memory.path = path;
        memory.scroll = 0;
        mostScroll = 0;
        String focus = state.focus;
        state.resetForPage();
        state.focus = focus;
        changed = true;
    }

    @Override
    public void edit(String id) {
        state.start = id;
        changed = true;
    }

    @Override public void say(Text text) { note(text, false); }

    @Override public void sayWithUndo(Text text) { note(text, true); }

    private void note(Text text, boolean hasUndo) {
        state.note = new State.Note(text.get(), hasUndo, now() + NOTE);
        host.game.say(state.note.text);
        changed = true;
    }

    private long now() { return host.clock.getAsLong() / NANOS; }

    @Override
    public void draw(Surface surface, float gameX, float gameY) {
        if (closedWith != null) {
            if (!host.game.isDown(closedWith)) close();
            return;
        }
        long now = now();
        if (ui == null) begin(now);
        held.look();
        float left = Math.max(0, 1 - (now - opened) / (float) FADE);
        hidden = left * left;
        frames++;
        // Minecraft can re-display a previously closed screen instance.
        isGone = false;
        long phase = state.edit == null ? 0 : now / BLINK;
        if (isNoteOld(now)) {
            state.note = null;
            changed = true;
        }
        boolean isNew = ui == null || host.shows != this;
        if (sizes == null || !sizes.isFor(surface.width(), surface.height())) {
            sizes = new Sizes(surface.width(), surface.height(), isHome ? homeHeight : 0);
            changed = true;
        }
        zoom = surface.scale() / sizes.scale;
        float x = gameX * zoom, y = gameY * zoom;
        if ((x != tipX || y != tipY) && tip != null && !showsTip) tipSince = now;
        tipX = x;
        tipY = y;
        if (host.painter.blur(surface, sizes.scale, hidden > 0)) changed = true;
        boolean tips = tip != null && !showsTip && now - tipSince >= TIP;
        if (isNew || changed || phase != blink || moves > 0 || tips || host.painter.isFull() || !ui.isSameAt(x, y)) {
            blink = phase;
            if (now >= moves) moves = 0;
            for (int i = 0; i < TRIES && (i == 0 || changed); i++) build(surface, x, y, now);
            if (isGone) return;
            changed = false;
            host.shows = this;
            narrate(x, y);
        }
        host.painter.show(surface);
    }

    private void begin(long now) {
        holdKeys();
        opened = followsAnother ? now - FADE : now;
        moves = opened + FADE;
    }

    private void holdKeys() {
        held.hold(host.game.menuKey());
        held.hold(host.game.inventoryKey());
    }

    private boolean isNoteOld(long now) {
        return state.note != null && !state.down && memory.path != null && state.note.isOld(now, memory.path, store.next());
    }

    private void build(Surface surface, float mouseX, float mouseY, long now) {
        if (isGone) return;
        builds++;
        changed = false;
        ask();
        try {
            record(surface, mouseX, mouseY, now);
        } catch (Exception | LinkageError failed) {
            pageFailed(failed);
            try {
                record(surface, mouseX, mouseY, now);
            } catch (Exception | LinkageError again) {
                host.failed("The settings menu failed", again);
                close();
                return;
            }
        }
        typing();
    }

    private void record(Surface surface, float mouseX, float mouseY, long now) {
        state.hits.clear();
        state.labels.clear();
        takesKey = null;
        float[] box = state.over == null ? null : state.over.box;
        host.painter.begin(surface, sizes.scale);
        ui = new Ui(host.painter, host.looks.now(), sizes, state, mouseX, mouseY);
        Fields fields = new Fields(ui, now / BLINK % 2 == 0);
        over = new Popovers(this, ui, fields);
        Controls controls = new Controls(this, ui, fields, over);
        PageView body = new PageView(this, ui, controls, new Blocks(this, ui, controls, new Rows(this, ui, controls, over)));
        if (isHome && homeHeight != body.height()) {
            homeHeight = body.height();
            sizes = new Sizes(surface.width(), surface.height(), homeHeight);
            changed = true;
        }
        float veil = host.painter.isGlass() ? hidden : 0;
        new Frame(this, ui, over).draw(1 - veil);
        body.draw();
        over.draw();
        if (veil > 0) ui.painter.shapes.veil(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, Math.round(255 * veil) << 24 | 0xFFFFFF);
        if (state.byKey) {
            Hit focus = state.hit(state.focus);
            if (focus != null && !focus.isField && focus.isSeen()) ui.ring(focus);
        }
        tip(now);
        start();
        int enters = state.enters;
        state.enters = 0;
        if (enters != 0) new Keyboard(this).enter(enters);
        Hit reveal = state.hit(state.reveal);
        state.reveal = null;
        if (reveal != null) reveal(reveal);
        if (!Arrays.equals(box, state.over == null ? null : state.over.box)) changed = true;
        if (!host.painter.end()) changed = true;
    }

    private void tip(long now) {
        showsTip = false;
        if (ui.tip == null || state.down) tip = null;
        else if (!ui.tip.equals(tip)) {
            tip = ui.tip;
            tipSince = now;
        } else if (now - tipSince >= TIP) {
            over.tip();
            showsTip = true;
            return;
        }
        if (tip == null) tipSince = Long.MAX_VALUE;
    }

    private void start() {
        if (state.start == null) return;
        String id = state.start;
        state.start = null;
        for (Hit hit : new ArrayList<>(state.hits)) {
            if (!hit.isField || !hit.id.startsWith(id + "/") && !hit.spoken.startsWith(Text.of(id).get())) continue;
            hit.click();
            if (state.edit != null) state.edit.all = !state.edit.text.isEmpty();
            state.focus = hit.id;
            reveal(hit);
            changed = true;
            return;
        }
    }

    private void pageFailed(Throwable problem) {
        host.failed("The page " + memory.path + " of the settings menu failed", problem);
        page = (PageData) Page.of(Block.empty(Text.of("albedo.ui.failed")));
    }

    void picture(BlockData block, Ui in, float x, float y, float width, float height) {
        Consumer<Throwable> failed = problem -> host.failed("A picture of the page " + memory.path + " of the settings menu failed", problem);
        if (block.moves) {
            in.painter.moving(block.drawing, x, y, width, height, failed);
            return;
        }
        try {
            in.painter.draw(block.drawing, x, y, width, height);
        } catch (Exception | LinkageError problem) {
            failed.accept(problem);
        }
    }

    private void typing() {
        Hit hit = state.edit == null ? null : state.hit(state.edit.id);
        host.game.typing(hit == null ? null : new float[] {hit.x / zoom, hit.y / zoom, (hit.x + hit.w) / zoom, (hit.y + hit.h) / zoom});
    }

    private void ask() {
        try {
            List<PlaceData> asked = new ArrayList<>();
            for (Place place : pages.places()) asked.add((PlaceData) place);
            places = asked;
            if (memory.path == null) memory.path = first();
            PageData next = (PageData) pages.page(memory.path);
            while (next == null && memory.path.size() > 1) {
                go(memory.path.subList(0, memory.path.size() - 1));
                next = (PageData) pages.page(memory.path);
            }
            if (next == null) {
                go(first());
                next = (PageData) pages.page(memory.path);
            }
            page = next;
        } catch (Exception | LinkageError failed) {
            pageFailed(failed);
        }
    }

    private List<String> first() {
        for (PlaceData place : places) if (place.first) return place.path;
        return places.isEmpty() ? Collections.emptyList() : places.get(0).path;
    }

    PlaceData openPlace() {
        PlaceData best = null;
        for (PlaceData place : places) {
            if (beginsWith(memory.path, place.path) && (best == null || place.path.size() > best.path.size())) best = place;
        }
        return best;
    }

    static boolean beginsWith(List<String> path, List<String> start) {
        return path.size() >= start.size() && path.subList(0, start.size()).equals(start);
    }

    boolean isHome() { return isHome; }

    boolean isOpen(RowData row) { return memory.open.contains(openKey(row)); }

    void turnInside(RowData row) { if (!memory.open.remove(openKey(row))) memory.open.add(openKey(row)); }

    private String openKey(RowData row) { return String.join("/", memory.path) + "/" + row.id; }

    float scroll(float top, float height, float most) {
        viewTop = top;
        viewHeight = height;
        mostScroll = most;
        return memory.scroll = Math.max(0, Math.min(most, memory.scroll));
    }

    float sideScroll(float most) { return memory.side = Math.max(0, Math.min(most, memory.side)); }

    void scrollTo(float y) {
        memory.scroll = Math.max(0, Math.min(mostScroll, y));
        changed = true;
    }

    void enter(int by) {
        scrollTo(by > 0 ? 0 : mostScroll);
        state.enters = by;
    }

    void scrollBy(int lines) { scrollTo(memory.scroll + lines * LINE); }

    void holdBar(float from) { heldBar = from; }

    float heldBar() { return heldBar; }

    void reveal(Hit hit) {
        if (state.over != null) {
            float[] box = state.over.box;
            changed |= hit.y < box[1] || hit.y + hit.h > box[3];
            if (hit.y < box[1] + Sizes.NEAR) state.over.scroll -= box[1] + Sizes.NEAR - hit.y;
            else if (hit.y + hit.h > box[3] - Sizes.NEAR) state.over.scroll += hit.y + hit.h - box[3] + Sizes.NEAR;
        } else if (hit.group != null && hit.group.equals("side")) {
            Sizes sizes = ui.sizes;
            if (hit.y < sizes.pageY()) memory.side -= sizes.pageY() - hit.y + Sizes.NEAR;
            else if (hit.y + hit.h > sizes.pageY() + sizes.pageH()) memory.side += hit.y + hit.h - sizes.pageY() - sizes.pageH() + Sizes.NEAR;
            changed = true;
        } else if (hit.scrolls && (hit.y < viewTop || hit.y + hit.h > viewTop + viewHeight)) {
            if (hit.y < viewTop) scrollTo(memory.scroll - (viewTop - hit.y) - Sizes.GAP);
            else scrollTo(memory.scroll + hit.y + hit.h - viewTop - viewHeight + Sizes.GAP);
        }
    }

    void run(Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError failed) {
            host.failed("A control of the settings menu failed", failed);
            say(Text.of("albedo.ui.failed"));
        }
        changed = true;
    }

    void step(Object kind, Runnable action) {
        store.begin(kind, memory.path);
        run(action);
        end();
    }

    private void end() {
        run(store::end);
        if (!store.isSaved() && isSaved) say(Text.of("albedo.ui.not_saved"));
        isSaved = store.isSaved();
    }

    @Override
    public void press(float gameX, float gameY) {
        if (ui == null) return;
        float x = gameX * zoom, y = gameY * zoom;
        Hit hit = state.hitAt(x, y);
        state.byKey = false;
        state.waiting = null;
        if (state.edit != null && !(hit != null && hit.id.equals(state.edit.id)) && (state.over == null || state.edit.field.live)) {
            takeEdit();
        }
        state.down = true;
        state.pressed = hit;
        state.tap = new float[] {x, y};
        store.begin(null, memory.path);
        changed = true;
        if (hit == null) return;
        if (hit.hasFocus || hit.group != null) state.focus = hit.id;
        if (hit.click != null) run(() -> hit.click.at(x, y));
    }

    @Override
    public void pressRight(float gameX, float gameY) {
        if (ui == null || state.down) return;
        float x = gameX * zoom, y = gameY * zoom;
        takeEdit();
        state.byKey = false;
        state.waiting = null;
        changed = true;
        if (state.over != null) {
            closeOver();
            return;
        }
        for (int i = state.hits.size() - 1; i >= 0; i--) {
            Hit hit = state.hits.get(i);
            if (!hit.has(x, y) || hit.isField || hit.more == null) continue;
            run(hit.more);
            if (state.over != null) state.over = new Over(state.over.owner, state.focus, new float[] {x, y});
            return;
        }
    }

    @Override
    public void drag(float gameX, float gameY) {
        float x = gameX * zoom, y = gameY * zoom;
        if (state.tap != null && Math.hypot(x - state.tap[0], y - state.tap[1]) > STILL) state.tap = null;
        Hit hit = state.pressed;
        if (hit != null && hit.drag != null) run(() -> hit.drag.at(x, y));
    }

    @Override
    public void release() {
        if (!state.down) return;
        holdKeys();
        Hit hit = state.pressed;
        state.down = false;
        state.pressed = null;
        if (hit != null && hit.release != null) run(hit.release);
        if (hit != null && hit.tap != null && state.tap != null) run(hit.tap);
        end();
    }

    @Override
    public void wheel(float by) {
        state.tap = null;
        if (state.over != null) over.wheel(by);
        else scrollTo(memory.scroll + by * WHEEL);
        changed = true;
    }

    @Override
    public void tick() {
        if (!state.down) host.tick();
        changed |= ++ticks % REFRESH == 0;
    }

    @Override
    public boolean key(String key, boolean ctrl, boolean shift) {
        if (ui == null || state.down) return true;
        boolean[] used = {true};
        boolean isNew = held.press(key);
        run(() -> used[0] = new Keyboard(this).key(key, isNew, ctrl, shift));
        return used[0];
    }

    @Override public void pressOther(String button) { if (ui != null && !state.down && state.waiting == null && isToClose(button)) close(); }

    boolean isToClose(String key) {
        return state.edit == null && (key.equals(host.game.menuKey()) || key.equals(host.game.inventoryKey()));
    }

    // Keep absorbing key repeats until key-up so closing with the inventory key does not reopen inventory.
    void closeWith(String key) {
        left();
        closedWith = key;
    }

    @Override public boolean takesKey() { return state.waiting != null; }

    @Override
    public void type(String text) {
        if (ui != null && !state.down) run(() -> new Keyboard(this).type(text));
    }

    void waitFor(String id) { state.waiting = id; }

    void takes(Consumer<String> key) { takesKey = key; }

    void take(String key) {
        Consumer<String> takes = takesKey;
        state.waiting = null;
        if (takes != null) step(null, () -> takes.accept(key));
    }

    void takeEdit() {
        Edit edit = state.edit;
        if (edit == null) return;
        if (edit.field.live) {
            state.edit = null;
            return;
        }
        step(null, () -> edit.field.put.test(edit.text));
    }

    void turned(String id) {
        state.turned = new State.Turned(id, now());
        moves = now() + SWITCH;
    }

    float turning(String id) { return state.turned == null || !state.turned.id.equals(id) ? 1 : Controls.way(now() - state.turned.since); }

    void toggleOver(String owner) {
        boolean isOpen = state.over != null && state.over.owner.equals(owner);
        closeOver();
        if (!isOpen) openOver(owner, owner);
    }

    void openOver(String owner, String anchor) {
        state.edit = null;
        state.over = new Over(owner, anchor, null);
    }

    void closeOver() { state.closeOver(); }

    void undo(boolean redo) {
        state.closeOver();
        state.edit = null;
        state.note = null;
        run(() -> {
            if (!(redo ? store.redo() : store.undo())) return;
            if (!store.path().isEmpty() && !store.path().equals(memory.path)) go(store.path());
        });
    }

    void back() {
        if (memory.path.size() > 1) go(memory.path.subList(0, memory.path.size() - 1));
        else if (isHome) close();
        else back.run();
    }

    void home() { host.meeting.openHome(); }

    void close() {
        if (origin == null) host.game.close();
        else origin.run();
    }

    Runnable origin() { return origin; }

    @Override
    public void left() {
        closedWith = null;
        if (isGone) return;
        isGone = true;
        state.edit = null;
        run(store::left);
        host.game.typing(null);
        state.resetForPage();
        ui = null;
        if (host.shows != this) return;
        host.shows = null;
        run(host.painter::clear);
    }

    private void narrate(float mouseX, float mouseY) {
        Hit hit = state.byKey ? state.hit(state.focus) : state.hitAt(mouseX, mouseY);
        String words = hit == null || state.edit != null ? "" : hit.spoken;
        if (words.equals(said)) return;
        said = words;
        if (!words.isEmpty() && !state.down) host.game.say(words);
    }

    public float[] middleOf(String id) {
        Hit hit = state.hit(id);
        return hit == null || !hit.isSeen() ? null : new float[] {(hit.x + hit.w / 2) / zoom, (hit.y + hit.h / 2) / zoom};
    }

    public Map<String, String> parts() {
        Map<String, String> parts = new LinkedHashMap<>();
        for (Hit hit : state.hits) parts.put(hit.id, hit.spoken);
        return parts;
    }

    public String focus() { return state.byKey ? state.focus : null; }

    public List<String> path() { return memory.path; }

    public List<List<String>> paths() {
        List<List<String>> paths = new ArrayList<>();
        for (PlaceData place : places) paths.add(place.path);
        for (PageData.Tab tab : page.tabs) paths.add(tab.path);
        return paths;
    }

    public int frames() { return frames; }

    public int builds() { return builds; }

    public void open(List<String> path) { go(path); }

    /** The words beside the mouse. */
    String tip() { return tip; }

    public String notice() { return state.note == null ? null : state.note.text; }

    /** Words over other words, and parts with the same name. */
    public List<String> overlaps() {
        List<String> found = new ArrayList<>();
        // Over the page it is meant to be so.
        if (state.over != null) return found;
        for (int i = 0; i < state.labels.size(); i++) {
            Label a = state.labels.get(i);
            if (a.x < ui.sizes.x || a.x + a.w > ui.sizes.x + ui.sizes.w) found.add(a.text + " is outside of the menu");
            for (Label b : state.labels.subList(0, i)) if (a.isOver(b)) found.add(a.text + " lies over " + b.text);
        }
        List<String> ids = new ArrayList<>();
        for (Hit hit : state.hits) {
            if (ids.contains(hit.id)) found.add("two parts are called " + hit.id);
            ids.add(hit.id);
        }
        return found;
    }

    /** Words that were too long for their place, without names from outside. */
    public List<String> cuts() {
        List<String> cuts = new ArrayList<>();
        for (Label label : state.labels) if (!label.mayBeCut && !label.text.equals(label.whole)) cuts.add(label.whole);
        return cuts;
    }
}
