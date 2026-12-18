// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Painter;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/** The small parts that everything is made of. It draws, and it remembers what takes the mouse. */
final class Ui {
    static final float OFF = 0.35f;
    /** What the layout counts for the border of a box, and a little more for what was rounded. */
    private static final float EDGE = 1.01f;
    private static final float SQUARE = 4;
    /** White behind the same darkness, for the game behind glass. */
    private static final int GAME = 0xFF000000 | (255 - (Theme.BEHIND >>> 24)) * 0x010101;
    private static final int DARK_SQUARE = 0xFF8F8F8F, LIGHT_SQUARE = 0xFFC4C4C4;
    private static final char ELLIPSIS = 0x2026;
    private static final int CAPITALS = 5;
    /** How round the shadow of what opens is. */
    private static final float SHADOW = 8;

    final Painter c;
    final Theme theme;
    final Theme.Grounds grounds;
    final Sizes sizes;
    final State state;
    private final float mouseX, mouseY;
    /** Rectangles that look different under the mouse, and whether it was there. */
    private final List<Hit> watched = new ArrayList<>();
    private final List<Boolean> inside = new ArrayList<>();
    private float[] area;
    /** Left, top, right and bottom of the box around the rows that are drawn now. */
    private float[] container;
    /** Where something lies over the page, and from which rectangle on they belong to it. */
    private final float[] cover;
    private int coverFrom = Integer.MAX_VALUE;
    /** The words that show whole, or a technical name, after the mouse stood still over them. */
    String tip;
    /** What the words belong to. */
    Hit tipOf;
    /** Right of it and not below, where the next row is. */
    boolean isTipBeside;
    /** True while drawing controls of a disabled row, suppressing hover/press feedback. */
    boolean disabled;

    Ui(Painter painter, Theme theme, Sizes sizes, State state, float mouseX, float mouseY) {
        this.c = painter;
        this.theme = theme;
        grounds = painter.isGlass() ? theme.glass : theme.solid;
        this.sizes = sizes;
        this.state = state;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        cover = state.over == null ? null : state.over.box;
        area = new float[] {0, 0, sizes.width, sizes.height};
    }

    // Surfaces.

    /** The game around the window. */
    void darken() { c.fill(0, 0, sizes.width, sizes.height, Theme.BEHIND); }

    /** One of the grounds that have nothing of the menu behind them. */
    void ground(float x, float y, float w, float h, Corner corner, int argb) {
        if (c.isGlass()) c.shapes.glass(x, y, w, h, corner, GAME);
        c.shapes.box(x, y, w, h, corner, argb);
    }

    /** Raised, with a border that is brighter above: containers, buttons, a chosen tab or place. */
    void raised(float x, float y, float w, float h, Corner corner, int argb) {
        c.shapes.box(x, y, w, h, corner, argb);
        c.shapes.border(x, y, w, h, corner, theme.edge, theme.top);
    }

    /** Draws rows in a box, whose border lies on them. */
    void container(float x, float y, float w, float h, Runnable rows) {
        inside(x, y, w, h);
        c.shapes.shadow(x, y, w, h, Corner.CARD, 6, 3, 12, -3, Theme.NEAR_POPUP);
        c.shapes.box(x, y, w, h, Corner.CARD, grounds.card);
        rows.run();
        c.shapes.border(x, y, w, h, Corner.CARD, theme.edge, theme.top);
    }

    /** The box for rowGround and rowLine. */
    void inside(float x, float y, float w, float h) { container = new float[] {x, y, x + w, y + h}; }

    /** The ground of a row, within the corners of the box and up to its outer edge, so that its border has one ground. */
    void rowGround(float x, float y, float w, float h, int argb) {
        float left = x - container[0] > EDGE ? x : container[0], top = y - container[1] > EDGE ? y : container[1];
        float right = container[2] - x - w > EDGE ? x + w : container[2], bottom = container[3] - y - h > EDGE ? y + h : container[3];
        float[] before = area(left, top, right - left, bottom - top);
        c.shapes.box(container[0], container[1], container[2] - container[0], container[3] - container[1], Corner.CARD, argb);
        leave(before);
    }

    /** A divider, which ends at the border of the box. */
    void rowLine(float x, float y, float w) {
        float left = Math.max(x, container[0] + c.pixel());
        c.line(left, y, Math.min(x + w, container[2] - c.pixel()) - left, theme.line);
    }

    /** The same with the border around what draw puts into it. */
    void frame(float x, float y, float w, float h, int argb, Runnable draw) {
        c.shapes.box(x, y, w, h, Corner.CARD, argb);
        draw.run();
        if (c.isGlass()) c.shapes.cutGlass(x, y, w, h, Corner.CARD, GAME);
        c.shapes.cut(x, y, w, h, Corner.CARD, grounds.window);
        c.shapes.border(x, y, w, h, Corner.CARD, theme.edge, theme.top);
    }

    /** Gray squares, which show how see-through a color over them is. */
    void squares(float x, float y, float w, float h) {
        c.fill(x, y, w, h, DARK_SQUARE);
        c.shapes.squares(x, y, w, h, c.pixels(SQUARE), LIGHT_SQUARE);
    }

    /** Around a square of one color. bright: the line at its upper side. */
    void edge(float x, float y, float size, int argb, int bright) {
        float p = c.pixel();
        c.line(x + p, y + p, size - 2 * p, bright);
        c.frame(x, y, size, size, argb);
    }

    /** What lies over the page. */
    void popup(float x, float y, float w, float h) {
        c.shapes.shadow(x, y, w, h, Corner.CARD, SHADOW, 8, 22, -6, theme.shade);
        c.shapes.shadow(x, y, w, h, Corner.CARD, SHADOW, 1, 4, 0, Theme.NEAR_POPUP);
        ground(x, y, w, h, Corner.CARD, grounds.popup);
        c.shapes.border(x, y, w, h, Corner.CARD, theme.edge, theme.top);
    }

    /** The ring around what has the keyboard, clipped to its viewport. */
    void ring(Hit hit) {
        float x = hit.x - hit.ringX, y = hit.y - hit.ringY, w = hit.w + 2 * hit.ringX, h = hit.h + 2 * hit.ringY;
        float[] before = area(hit.clip[0], hit.clip[1], hit.clip[2] - hit.clip[0], hit.clip[3] - hit.clip[1]);
        c.shapes.border(x, y, w, h, Corner.KEY, theme.ring, theme.ring);
        leave(before);
    }

    /** Draws a scrollbar thumb within [y, y + h) for content scrolled by scroll out of most. */
    void thumb(float left, float y, float h, float content, float scroll, float most, int argb) {
        float thumb = Math.max(Math.min(24, h / 2), h * h / content), way = h - thumb;
        if (way > 0) c.fill(left, y + way * scroll / most, 2 * c.pixel(), thumb, argb);
    }

    // Words and icons.

    float width(String text, Weight weight) { return c.writer.width(text, weight); }

    float width(Text text, Weight weight) { return width(text.get(), weight); }

    /** One line in the middle of a height. align: 0 left, 0.5 middle, 1 right. Returns its width. */
    float text(Text words, Weight weight, float x, float y, float w, float h, int argb, float align) {
        return text(words.get(), words.isData(), weight, x, y, w, h, argb, align);
    }

    float text(Text words, Weight weight, float x, float y, float w, float h, int argb) { return text(words, weight, x, y, w, h, argb, 0); }

    float text(String text, boolean isData, Weight weight, float x, float y, float w, float h, int argb, float align) {
        String part = cut(text, weight, w);
        float wide = width(part, weight), left = x + Math.max(0, w - wide) * align, top = y + (h - Writer.LINE) / 2;
        if (text.isEmpty() || top >= area[3] || top + Writer.LINE <= area[1]) return wide;
        c.writer.write(part, weight, left, top, argb);
        boolean isWhole = top + CAPITALS >= area[1] && top + Writer.LINE - CAPITALS <= area[3];
        if (isWhole) state.labels.add(new Label(part, text, isData, left, top + CAPITALS, wide));
        if (!part.equals(text)) tip(text, x, y, w, h);
        return wide;
    }

    private String cut(String text, Weight weight, float room) {
        if (width(text, weight) <= room + 0.5f) return text;
        int from = 0, to = text.length();
        while (from < to) {
            int middle = (from + to + 1) / 2;
            if (width(text.substring(0, middle) + ELLIPSIS, weight) <= room) from = middle;
            else to = middle - 1;
        }
        if (from > 0 && Character.isHighSurrogate(text.charAt(from - 1))) from--;
        return from == 0 ? "" : text.substring(0, from).trim() + ELLIPSIS;
    }

    /** Says it while the mouse rests here. */
    void tip(String text, float x, float y, float w, float h) {
        Hit part = new Hit("", x, y, w, h, area);
        if (over(part)) tip(text, part);
    }

    /** Says it beside words of this width, while the mouse rests on their place in a row. */
    void tipBeside(String text, float x, float y, float w, float h, float words) {
        if (!over(x, y, w, h)) return;
        tip(text, new Hit("", x, y, words, h, area));
        isTipBeside = true;
    }

    void tip(String text, Hit of) {
        tip = text;
        tipOf = of;
        isTipBeside = false;
    }

    void icon(Icon icon, float x, float y, float h, float size, int argb) { c.icon(icon, x, y + (h - size) / 2, size, argb); }

    // The mouse.

    /** Nothing outside of it shows or takes the mouse. Returns the one before. */
    float[] area(float x, float y, float w, float h) {
        float[] before = area;
        area = new float[] {Math.max(x, before[0]), Math.max(y, before[1]), Math.min(x + w, before[2]), Math.min(y + h, before[3])};
        c.clip(x, y, w, h);
        return before;
    }

    void leave(float[] before) {
        area = before;
        c.unclip();
    }

    boolean isSeen(float y, float h) { return y < area[3] && y + h > area[1]; }

    float areaTop() { return area[1]; }

    float areaBottom() { return area[3]; }

    /** From here on everything lies over the page. */
    void cover() {
        coverFrom = watched.size();
        area = new float[] {0, 0, sizes.width, sizes.height};
    }

    Hit hit(String id, float x, float y, float w, float h, Runnable click) { return hit(id, x, y, w, h, click == null ? null : (px,
        py) -> click.run()); }

    Hit hit(String id, float x, float y, float w, float h, Hit.Point click) {
        Hit hit = new Hit(id, x, y, w, h, area);
        hit.click = click;
        state.hits.add(hit);
        return hit;
    }

    boolean over(float x, float y, float w, float h) { return over(new Hit("", x, y, w, h, area)); }

    /** While a button is held, only what it was pressed on looks different. */
    boolean over(Hit hit) {
        if (disabled) return false;
        if (state.down && (state.pressed == null || !state.pressed.id.equals(hit.id))) return false;
        boolean now = takes(watched.size(), hit, mouseX, mouseY);
        watched.add(hit);
        inside.add(now);
        return now;
    }

    private boolean takes(int index, Hit hit, float x, float y) {
        boolean isFree = index >= coverFrom || cover == null || x < cover[0] || y < cover[1] || x >= cover[2] || y >= cover[3];
        return isFree && hit.has(x, y);
    }

    /** Whether this hit is currently being held/dragged (even if the pointer moved outside its box). */
    boolean dragging(Hit hit) {
        return !disabled && state.down && state.pressed != null && state.pressed.id.equals(hit.id);
    }

    /** Whether the menu would look the same with the mouse here. */
    boolean isSameAt(float x, float y) {
        for (int i = 0; i < watched.size(); i++) if (takes(i, watched.get(i), x, y) != inside.get(i)) return false;
        return true;
    }

    // Buttons, which are at the top of the window, on pages and over them.

    static String say(String kind, Object... words) { return Text.of("albedo.ui.say." + kind, words).get(); }

    /** Only an icon. name: null when the words beside it say the same. action: null while it is off. */
    Hit iconButton(String id, Icon icon, String name, float x, float y, int argb, Runnable action) {
        Hit hit = hit(id, x, y, Sizes.SMALL_BUTTON, Sizes.SMALL_BUTTON, action);
        hit.hasFocus = action != null;
        if (name != null) hit.spoken = say("button", name);
        boolean over = over(hit), lit = over && action != null, down = lit && state.down;
        if (down) c.shapes.box(x, y, hit.w, hit.h, Corner.KEY, theme.sunk);
        else if (lit) c.shapes.box(x, y, hit.w, hit.h, Corner.KEY, theme.control);
        if (over && name != null) tip(name, hit);
        c.fade(action == null ? OFF : 1);
        icon(icon, x + (hit.w - Sizes.ICON) / 2, y, hit.h, Sizes.ICON, lit && argb == theme.quiet ? theme.ink : argb);
        c.unfade();
        return hit;
    }

    static final float BUTTON_PADDING = 13, ICON_GAP = 7, ARROW = 14;

    float buttonWidth(Text name, Icon icon, boolean arrow) {
        float words = name == null ? 0 : width(name, Weight.STRONG) + (icon == null ? 0 : ICON_GAP);
        return 2 * BUTTON_PADDING + words + (icon == null ? 0 : Sizes.ICON) + (arrow ? ARROW + ICON_GAP : 0);
    }

    /** icon and name: one of them may be null. */
    Hit button(String id, Icon icon, Text name, boolean arrow, boolean main, float x, float y, float w, Runnable action) {
        Hit hit = hit(id, x, y, w, Sizes.CONTROL, action);
        hit.hasFocus = action != null;
        if (name != null) hit.spoken = say("button", name.get());
        boolean over = over(hit) && action != null, down = over && state.down;
        c.fade(action == null ? OFF : main && down ? 0.8f : main && over ? 0.9f : 1);
        if (main) c.shapes.box(x, y, w, hit.h, Corner.KEY, theme.accent);
        else raised(x, y, w, hit.h, Corner.KEY, down ? theme.sunk : over ? theme.hover : theme.control);
        int ink = main ? theme.onAccent : theme.ink;
        float contentW = buttonWidth(name, icon, arrow);
        float at = Math.max(x + BUTTON_PADDING, x + (w - contentW) / 2 + BUTTON_PADDING);
        float textRoom = Math.max(0, x + w - BUTTON_PADDING - (arrow ? ARROW + ICON_GAP : 0) - at - (icon == null ? 0 : Sizes.ICON + ICON_GAP));
        if (icon != null) icon(icon, at, y, hit.h, Sizes.ICON, ink);
        if (icon != null) at += Sizes.ICON + ICON_GAP;
        if (name != null) {
            float tw = text(name, Weight.STRONG, at, y, Math.min(width(name, Weight.STRONG) + 1, textRoom), hit.h, ink);
            if (tw > 0) at += tw + ICON_GAP;
        }
        if (arrow) icon(Icon.DOWN, at, y, hit.h, ARROW, ink);
        c.unfade();
        return hit;
    }
}
