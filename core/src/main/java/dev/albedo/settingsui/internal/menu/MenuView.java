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

/**
 * The menu of one mod, or the first page. An input meets the menu as it was drawn. After it, the next frame asks for the page again and draws
 * it; frames in which nothing changed show the same.
 */
public final class MenuView implements Game.View, Menu {
    private static final int BLINK = 500, NOTE = 5000, TIP = 600, FADE = 100, SWITCH = 120, NANOS = 1_000_000, TRIES = 4, REFRESH = 5;
    /** Units for each step of the wheel. */
    private static final float WHEEL = 100, LINE = 46;
    /** How far the mouse may move in a tap. */
    private static final float STILL = 4;

    final Host host;
    final State state = new State();
    final History<?> store;
    PageData page = new PageData(Collections.emptyList());
    List<PlaceData> places = Collections.emptyList();
    private final Pages pages;
    private final Memory memory;
    private final Runnable back;
    /** To the screen from which the first menu was opened. Null for the game. */
    private final Runnable origin;
    private final HeldKeys held;
    private final boolean isHome;

    private Sizes sizes;
    private Ui ui;
    private Popovers over;
    /** The part that scrolls: its upper side, its height, and the farthest that it goes. */
    private float viewTop, viewHeight, mostScroll, mostSideScroll;
    private float[] sideBox;
    private float heldBar;
    private float homeHeight = 1;
    /** Units of the menu for each GUI unit of the game. */
    private float zoom = 1, tipX, tipY;
    private boolean changed = true, isGone, isSaved = true;
    private Consumer<String> takesKey;
    /** The key that closed the menu, until it is up. */
    private String closedWith;
    /** When it was first shown, or long ago. */
    private long opened;
    /** How much of the menu is not there yet, from 1 to 0. */
    private float hidden;
    private long moves, blink, tipSince = Long.MAX_VALUE;
    private String tip, said = "";
    private final boolean followsAnother;
    private boolean showsTip;
    private int frames, builds, ticks;

    /** back: to the page before this menu. Null for the first page. parent: to the screen that is open now and no menu, or null. */
    MenuView(Host host, Function<Menu, Pages> pages, Memory memory, Runnable back, Runnable parent) {
        this.host = host;
        this.memory = memory;
        this.back = back;
        this.pages = pages.apply(this);
        this.store = (History<?>) this.pages.store();
        isHome = back == null;
        // Such a menu does not fade in, because all but its page is there already.
        followsAnother = host.meeting.isShown();
        origin = followsAnother ? host.meeting.origin() : parent;
        held = new HeldKeys(host.game);
    }

    // For the pages.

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

    @Override public void say(Text text) { note(text, false, false); }

    @Override public void sayWithUndo(Text text) { note(text, true, false); }

    @Override public void sayError(Text text) { note(text, false, true); }

    private void note(Text text, boolean hasUndo, boolean isError) {
        state.note = new State.Note(text.get(), hasUndo, isError, now() + NOTE);
        host.game.say(state.note.text);
        changed = true;
    }

    // Drawing.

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
        // The game can show a screen again that it closed before.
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
        // Words come when the mouse rests, and then stay until it leaves the part.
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

    /** One that is down before the menu is there, or while the mouse is, does not close it. The game may not tell of it. */
    private void holdKeys() {
        held.hold(host.game.menuKey());
        held.hold(host.game.inventoryKey());
    }

    private boolean isNoteOld(long now) {
        return state.note != null && !state.down && memory.path != null && state.note.isOld(now, memory.path, store.next());
    }

    private void build(Surface surface, float mouseX, float mouseY, long now) {
        // Closed by a build before it in the same frame.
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
                // What fails is not the page, such as the settings that the bar asks whether Undo can go back. Closing saves what it can.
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
        sideBox = null;
        mostSideScroll = 0;
        Frame frame = new Frame(this, ui, over);
        frame.draw(1 - veil);
        body.draw();
        frame.border();
        over.draw();
        // Only over the window, because the picture has nothing of what the game draws over its world.
        if (veil > 0) ui.c.shapes.veil(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, Math.round(255 * veil) << 24 | 0xFFFFFF);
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

    /** Words beside the mouse come after it stood still for a moment. */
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

    /** The field that was asked for, see Menu.edit. */
    private void start() {
        if (state.start == null) return;
        String id = state.start;
        state.start = null;
        for (Hit hit : new ArrayList<>(state.hits)) {
            if (!hit.isField || !hit.id.startsWith(id + "/") && !hit.spoken.startsWith(Text.of(id).get())) continue;
            hit.click();
            if (state.edit != null) state.edit.selectAll();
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

    /** What a mod draws. An error costs only the picture. */
    void picture(BlockData block, Ui in, float x, float y, float w, float h) {
        Consumer<Throwable> failed = problem -> host.failed("A picture of the page " + memory.path + " of the settings menu failed", problem);
        if (block.moves) {
            in.c.moving(block.drawing, x, y, w, h, failed);
            return;
        }
        try {
            in.c.draw(block.drawing, x, y, w, h);
        } catch (Exception | LinkageError problem) {
            failed.accept(problem);
        }
    }

    /** Tells the game where letters go now. */
    private void typing() {
        Hit hit = state.edit == null ? null : state.hit(state.edit.id);
        host.game.typing(hit == null ? null : new float[] {hit.x / zoom, hit.y / zoom, (hit.x + hit.w) / zoom, (hit.y + hit.h) / zoom});
    }

    // The places and the page.

    private void ask() {
        try {
            List<PlaceData> asked = new ArrayList<>();
            for (Place place : pages.places()) asked.add((PlaceData) place);
            places = asked;
            if (memory.path == null) memory.path = first();
            // A thing that is gone: its list, then the first page.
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

    /** The place with the longest path that the open path begins with, or null. */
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

    // Scrolling.

    /** Says where the page scrolls, and gets how far it is. */
    float scroll(float top, float height, float most) {
        viewTop = top;
        viewHeight = height;
        mostScroll = most;
        return memory.scroll = Math.max(0, Math.min(most, memory.scroll));
    }

    float sideView(float x, float y, float w, float h, float most) {
        sideBox = new float[] {x, y, x + w, y + h};
        mostSideScroll = most;
        return memory.side = Math.max(0, Math.min(most, memory.side));
    }

    void scrollTo(float y) {
        memory.scroll = Math.max(0, Math.min(mostScroll, y));
        changed = true;
    }

    /** The keyboard comes to the first or to the last part of what scrolls. */
    void enter(int by) {
        scrollTo(by > 0 ? 0 : mostScroll);
        state.enters = by;
    }

    void scrollBy(int lines) { scrollTo(memory.scroll + lines * LINE); }

    void holdBar(float from) { heldBar = from; }

    float heldBar() { return heldBar; }

    /** Scrolls until a part can be seen. */
    void reveal(Hit hit) {
        if (state.over != null) {
            float[] box = state.over.box;
            changed |= hit.y < box[1] || hit.y + hit.h > box[3];
            if (hit.y < box[1] + Sizes.NEAR) state.over.scroll -= box[1] + Sizes.NEAR - hit.y;
            else if (hit.y + hit.h > box[3] - Sizes.NEAR) state.over.scroll += hit.y + hit.h - box[3] + Sizes.NEAR;
        } else if (hit.group != null && hit.group.equals("side")) {
            Sizes s = ui.sizes;
            if (hit.y < s.pageY()) memory.side -= s.pageY() - hit.y + Sizes.NEAR;
            else if (hit.y + hit.h > s.pageY() + s.pageH()) memory.side += hit.y + hit.h - s.pageY() - s.pageH() + Sizes.NEAR;
            changed = true;
        } else if (hit.scrolls && (hit.y < viewTop || hit.y + hit.h > viewTop + viewHeight)) {
            if (hit.y < viewTop) scrollTo(memory.scroll - (viewTop - hit.y) - Sizes.GAP);
            else scrollTo(memory.scroll + hit.y + hit.h - viewTop - viewHeight + Sizes.GAP);
        }
    }

    // Input.

    /** Runs what a mod wrote. When it fails, the menu goes on and says so. */
    void run(Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError failed) {
            host.failed("A control of the settings menu failed", failed);
            say(Text.of("albedo.ui.failed"));
        }
        changed = true;
    }

    /** One step for Undo. kind: see History.begin. */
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
        else if (sideBox != null && mostSideScroll > 0 && tipX >= sideBox[0] && tipX < sideBox[2] && tipY >= sideBox[1] && tipY < sideBox[3]) {
            memory.side = Math.max(0, Math.min(mostSideScroll, memory.side + by * WHEEL));
        } else {
            scrollTo(memory.scroll + by * WHEEL);
        }
        changed = true;
    }

    @Override
    public void tick() {
        // A theme that is being picked is not in the file yet.
        if (!state.down) host.tick();
        // What the mod shows can change without an input, such as a sound that ended.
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

    /** The key of the menu, and the one that closes the inventory too. A field that is open takes their letters. */
    boolean isToClose(String key) {
        return state.edit == null && (key.equals(host.game.menuKey()) || key.equals(host.game.inventoryKey()));
    }

    /** The menu is gone at once, but its screen takes the key until it is up. Else the game would open the inventory with a repeat of it. */
    void closeWith(String key) {
        left();
        closedWith = key;
    }

    @Override public boolean takesKey() { return state.waiting != null; }

    @Override
    public void type(String text) {
        if (ui != null && !state.down) run(() -> new Keyboard(this).type(text));
    }

    /** The next key is for this button. */
    void waitFor(String id) { state.waiting = id; }

    /** The button that waits says what the key is for. */
    void takes(Consumer<String> key) { takesKey = key; }

    void take(String key) {
        Consumer<String> takes = takesKey;
        state.waiting = null;
        if (takes != null) step(null, () -> takes.accept(key));
    }

    /** What was typed counts; a wrong text is dropped. */
    void takeEdit() {
        Edit edit = state.edit;
        if (edit == null) return;
        if (edit.field.live) {
            state.edit = null;
            return;
        }
        step(null, () -> edit.field.put.test(edit.text));
    }

    /** A switch began to move. */
    void turned(String id) {
        state.turned = new State.Turned(id, now());
        moves = now() + SWITCH;
    }

    /** How far a switch is on its way, from 0 to 1. */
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
            // A step from outside of the menu, such as a key of the mod, has no page.
            if (!store.path().isEmpty() && !store.path().equals(memory.path)) go(store.path());
        });
    }

    /** One step back: from a thing to its list, from a tab to the first one, from a place to the page before this menu. */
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
        // First of all, so that nothing that fails here costs a change of the player.
        run(store::left);
        host.game.typing(null);
        state.resetForPage();
        ui = null;
        if (host.shows != this) return;
        host.shows = null;
        run(host.painter::clear);
    }

    /** Reads what has the keyboard, else what is under the mouse, once. */
    private void narrate(float mouseX, float mouseY) {
        Hit hit = state.byKey ? state.hit(state.focus) : state.hitAt(mouseX, mouseY);
        String words = hit == null || state.edit != null ? "" : hit.spoken;
        if (words.equals(said)) return;
        said = words;
        if (!words.isEmpty() && !state.down) host.game.say(words);
    }

    // For the checks.

    /** The middle of a part such as "close" or "lamps.color/0" in GUI units of the game, or null when it is not on the screen. */
    public float[] middleOf(String id) {
        Hit hit = state.hit(id);
        return hit == null || !hit.isSeen() ? null : new float[] {(hit.x + hit.w / 2) / zoom, (hit.y + hit.h / 2) / zoom};
    }

    /** What the narrator would say of each part that takes the mouse, by its id. */
    public Map<String, String> parts() {
        Map<String, String> parts = new LinkedHashMap<>();
        for (Hit hit : state.hits) parts.put(hit.id, hit.spoken);
        return parts;
    }

    /** The part that has the keyboard, or null. */
    public String focus() { return state.byKey ? state.focus : null; }

    public List<String> path() { return memory.path; }

    /** The places, and the tabs of the open page. */
    public List<List<String>> paths() {
        List<List<String>> paths = new ArrayList<>();
        for (PlaceData place : places) paths.add(place.path);
        for (PageData.Tab tab : page.tabs) paths.add(tab.path);
        return paths;
    }

    /** How often it was shown, and how often it was drawn anew for that. */
    public int frames() { return frames; }

    public int builds() { return builds; }

    /** Opens a page, as a click on the way to it would. */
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
