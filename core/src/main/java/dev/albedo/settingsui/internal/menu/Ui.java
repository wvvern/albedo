// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Painter;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/** The small parts that everything is made of. It draws, and it remembers what takes the mouse. */
final class Ui {
    static final float OFF = 0.35f;
    private static final float SQUARE = 4;
    private static final int DARK_SQUARE = 0xFF8F8F8F, LIGHT_SQUARE = 0xFFC4C4C4;
    private static final char ELLIPSIS = 0x2026;
    private static final int SHADE = 0x1F000000, LIGHT_SHADE = 0x1A000000, CAPITALS = 5;

    final Painter c;
    final Theme theme;
    final Sizes sizes;
    final State state;
    private final float mouseX, mouseY;
    /** Rectangles that look different under the mouse, and whether it was there. */
    private final List<Hit> watched = new ArrayList<>();
    private final List<Boolean> inside = new ArrayList<>();
    private float[] area;
    /** Where something lies over the page, and from which rectangle on they belong to it. */
    private final float[] cover;
    private int coverFrom = Integer.MAX_VALUE;
    /** The words that show whole, or a technical name, after the mouse stood still over them. */
    String tip;
    /** What the words belong to. */
    Hit tipOf;
    /** Right of it and not below, where the next row is. */
    boolean isTipBeside;

    Ui(Painter painter, Theme theme, Sizes sizes, State state, float mouseX, float mouseY) {
        this.c = painter;
        this.theme = theme;
        this.sizes = sizes;
        this.state = state;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        cover = state.over == null ? null : state.over.box;
        area = new float[] {0, 0, sizes.width, sizes.height};
    }

    // Surfaces.

    /** Raised, with a border that is brighter above. */
    void raised(float x, float y, float w, float h, float round, int argb) {
        c.shapes.round(x, y, w, h, round, argb);
        c.shapes.border(x, y, w, h, round, c.thin(), theme.edge, theme.top);
    }

    /** A container, a chosen tab or place. */
    void card(float x, float y, float w, float h, float round, int argb) {
        c.shapes.shadow(x, y, w, h, round, 1, 2, 0, SHADE);
        raised(x, y, w, h, round, argb);
    }

    /** The same with the border around what draw puts into it. */
    void frame(float x, float y, float w, float h, int argb, Runnable draw) {
        c.shapes.shadow(x, y, w, h, Sizes.ROUND_CARD, 1, 2, 0, SHADE);
        c.shapes.round(x, y, w, h, Sizes.ROUND_CARD, argb);
        draw.run();
        c.shapes.cut(x, y, w, h, Sizes.ROUND_CARD, theme.ground);
        c.shapes.border(x, y, w, h, Sizes.ROUND_CARD, c.thin(), theme.edge, theme.top);
    }

    /** Gray squares, which show how see-through a color over them is. */
    void squares(float x, float y, float w, float h, float round) {
        c.shapes.round(x, y, w, h, round, DARK_SQUARE);
        c.shapes.squares(x, y, w, h, round, SQUARE, LIGHT_SQUARE);
    }

    void button(float x, float y, float w, float h, int argb) {
        c.shapes.shadow(x, y, w, h, Sizes.ROUND, 1, 2, 0, LIGHT_SHADE);
        raised(x, y, w, h, Sizes.ROUND, argb);
    }

    /** What lies over the page. */
    void popup(float x, float y, float w, float h) {
        c.shapes.shadow(x, y, w, h, Sizes.ROUND_POPUP, 8, 22, -6, theme.shade);
        c.shapes.shadow(x, y, w, h, Sizes.ROUND_POPUP, 1, 4, 0, 0x22000000);
        raised(x, y, w, h, Sizes.ROUND_POPUP, theme.popup);
    }

    /** The ring around what has the keyboard. */
    void ring(Hit hit) {
        int thick = Math.max(1, Math.round(2 * c.scale()));
        float x = hit.x - hit.ringX, y = hit.y - hit.ringY, w = hit.w + 2 * hit.ringX, h = hit.h + 2 * hit.ringY;
        c.shapes.border(x, y, w, h, hit.round + 2, thick, theme.ring, theme.ring);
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

    /** Whether the menu would look the same with the mouse here. */
    boolean isSameAt(float x, float y) {
        for (int i = 0; i < watched.size(); i++) if (takes(i, watched.get(i), x, y) != inside.get(i)) return false;
        return true;
    }

    // Buttons, which are at the top of the window, on pages and over them.

    static String say(String kind, Object... words) { return Text.of("albedo.ui.say." + kind, words).get(); }

    /** Only an icon. action: null while it is off. */
    Hit iconButton(String id, Icon icon, String name, float x, float y, int argb, Runnable action) {
        Hit hit = hit(id, x, y, Sizes.SMALL_BUTTON, Sizes.SMALL_BUTTON, action);
        hit.hasFocus = action != null;
        hit.spoken = say("button", name);
        boolean over = over(hit), lit = over && action != null;
        if (lit) c.shapes.round(x, y, hit.w, hit.h, Sizes.ROUND, theme.control);
        if (over) tip(name, hit);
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
        boolean over = over(hit) && action != null;
        c.fade(action == null ? OFF : main && over ? 0.9f : 1);
        if (main) c.shapes.round(x, y, w, hit.h, Sizes.ROUND, theme.accent);
        else button(x, y, w, hit.h, over ? theme.hover : theme.control);
        int ink = main ? theme.onAccent : theme.ink;
        float at = x + (w - buttonWidth(name, icon, arrow)) / 2 + BUTTON_PADDING;
        if (icon != null) icon(icon, at, y, hit.h, Sizes.ICON, ink);
        if (icon != null) at += Sizes.ICON + ICON_GAP;
        if (name != null) at += text(name, Weight.STRONG, at, y, width(name, Weight.STRONG) + 1, hit.h, ink) + ICON_GAP;
        if (arrow) icon(Icon.DOWN, at, y, hit.h, ARROW, ink);
        c.unfade();
        return hit;
    }
}
