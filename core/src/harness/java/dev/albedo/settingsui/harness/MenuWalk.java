// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import dev.albedo.settingsui.internal.menu.MenuView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Opens every page of the home page and of one mod at five sizes, scrolls each to its end, measures whether words lie over others or are cut,
 * and saves a picture. It finds the pages by itself: all places, their tabs, and the pages that it is told.
 */
public final class MenuWalk {
    /** Width, height and scale. They fit into a window of 1600 x 900. */
    private static final int[][] SIZES = {{320, 240, 3}, {427, 240, 3}, {480, 270, 3}, {640, 360, 2}, {960, 540, 1}};
    private static final List<String> THEME = Collections.singletonList("theme");
    private static final int FRAMES = 3, ROWS = 3, MOST_SCROLLS = 40;

    private final MenuGame game;
    private final Consumer<String> picture;
    private final List<List<String>> more;
    private final Set<String> problems = new TreeSet<>();
    private final Deque<List<String>> open = new ArrayDeque<>();
    private final Set<List<String>> seen = new HashSet<>();
    private MenuView view;
    private int size = -1, frame, scrolls;
    private boolean atHome, isNew;
    private List<String> before;

    /** more: pages below the places and tabs. */
    public MenuWalk(MenuGame game, Consumer<String> picture, List<List<String>> more) {
        this.game = game;
        this.picture = picture;
        this.more = more;
    }

    /** One small step. Call it between frames until it returns false. */
    public boolean step() {
        if (view != null && view.frames() < frame) return true;
        if (isNew) return find();
        if (view == null || open.isEmpty()) return next();
        List<String> path = open.peek();
        measure(path);
        if (scrolls == 0) picture.accept(name(path));
        List<String> now = new ArrayList<>(view.parts().keySet());
        if (scrolls++ < MOST_SCROLLS && !now.equals(before)) {
            before = now;
            view.wheel(ROWS);
        } else {
            view.wheel(-MOST_SCROLLS * ROWS * 100);
            if (!atHome) for (List<String> found : view.paths()) add(found);
            open.remove(path);
            go();
        }
        await();
        return true;
    }

    /** Null until something is wrong. */
    public Set<String> problems() { return problems; }

    /** The home page at the next size, or the mod after it. */
    private boolean next() {
        if (atHome) {
            game.open();
            atHome = false;
        } else {
            if (++size == SIZES.length) {
                game.size(0, 0, 0);
                return false;
            }
            game.size(SIZES[size][0], SIZES[size][1], SIZES[size][2]);
            game.home();
            atHome = true;
        }
        view = (MenuView) game.view();
        isNew = true;
        await();
        return true;
    }

    /** The places are known when the menu was drawn. */
    private boolean find() {
        isNew = false;
        seen.clear();
        if (atHome) {
            add(Collections.emptyList());
            add(THEME);
        } else {
            for (List<String> path : view.paths()) add(path);
            if (open.isEmpty()) problems.add("no page of the mod was found");
            for (List<String> path : more) add(path);
        }
        go();
        await();
        return true;
    }

    private void add(List<String> path) { if (seen.add(path)) open.add(path); }

    private void go() {
        scrolls = 0;
        before = null;
        if (!open.isEmpty()) view.open(open.peek());
    }

    private void await() { frame = view.frames() + FRAMES; }

    private String name(List<String> path) {
        return "menu-" + SIZES[size][0] + "-" + (atHome ? "home" : "mod") + (path.isEmpty() ? "" : "-" + String.join("-", path));
    }

    private void measure(List<String> path) {
        if (!view.path().equals(path)) problems.add(name(path) + ": the page " + view.path() + " is open");
        for (String overlap : view.overlaps()) problems.add(name(path) + ": " + overlap);
        for (String cut : view.cuts()) problems.add(name(path) + ": cut: " + cut);
    }
}
