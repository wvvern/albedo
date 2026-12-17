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

final class Ui {
    static final float OFF = 0.35f;
    private static final float EDGE = 1.01f;
    private static final float SQUARE = 4;
    private static final int GAME = 0xFF000000 | (255 - (Theme.BEHIND >>> 24)) * 0x010101;
    private static final int DARK_SQUARE = 0xFF8F8F8F, LIGHT_SQUARE = 0xFFC4C4C4;
    private static final char ELLIPSIS = 0x2026;
    private static final int CAPITALS = 5;
    private static final float SHADOW = 8;

    final Painter painter;
    final Theme theme;
    final Theme.Grounds grounds;
    final Sizes sizes;
    final State state;
    private final float mouseX, mouseY;
    private final List<Hit> watched = new ArrayList<>();
    private final List<Boolean> inside = new ArrayList<>();
    private float[] area;
    private float[] container;
    private final float[] cover;
    private int coverFrom = Integer.MAX_VALUE;
    String tip;
    Hit tipOf;
    boolean isTipBeside;

    Ui(Painter painter, Theme theme, Sizes sizes, State state, float mouseX, float mouseY) {
        this.painter = painter;
        this.theme = theme;
        grounds = painter.isGlass() ? theme.glass : theme.solid;
        this.sizes = sizes;
        this.state = state;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        cover = state.over == null ? null : state.over.box;
        area = new float[] {0, 0, sizes.width, sizes.height};
    }

    void darkenBackdrop() { painter.fill(0, 0, sizes.width, sizes.height, Theme.BEHIND); }

    void ground(float x, float y, float width, float height, Corner corner, int argb) {
        if (painter.isGlass()) painter.shapes.glass(x, y, width, height, corner, GAME);
        painter.shapes.box(x, y, width, height, corner, argb);
    }

    void raised(float x, float y, float width, float height, Corner corner, int argb) {
        painter.shapes.box(x, y, width, height, corner, argb);
        painter.shapes.border(x, y, width, height, corner, theme.edge, theme.top);
    }

    void container(float x, float y, float width, float height, Runnable rows) {
        inside(x, y, width, height);
        painter.shapes.box(x, y, width, height, Corner.CARD, grounds.card);
        rows.run();
        painter.shapes.border(x, y, width, height, Corner.CARD, theme.edge, theme.top);
    }

    void inside(float x, float y, float width, float height) { container = new float[] {x, y, x + width, y + height}; }

    void rowGround(float x, float y, float width, float height, int argb) {
        float left = x - container[0] > EDGE ? x : container[0], top = y - container[1] > EDGE ? y : container[1];
        float right = container[2] - x - width > EDGE ? x + width : container[2];
        float bottom = container[3] - y - height > EDGE ? y + height : container[3];
        float[] before = area(left, top, right - left, bottom - top);
        painter.shapes.box(container[0], container[1], container[2] - container[0], container[3] - container[1], Corner.CARD, argb);
        leave(before);
    }

    void rowLine(float x, float y, float width) {
        float left = Math.max(x, container[0] + painter.pixel());
        painter.line(left, y, Math.min(x + width, container[2] - painter.pixel()) - left, theme.line);
    }

    void frame(float x, float y, float width, float height, int argb, Runnable draw) {
        painter.shapes.box(x, y, width, height, Corner.CARD, argb);
        draw.run();
        if (painter.isGlass()) painter.shapes.cutGlass(x, y, width, height, Corner.CARD, GAME);
        painter.shapes.cut(x, y, width, height, Corner.CARD, grounds.window);
        painter.shapes.border(x, y, width, height, Corner.CARD, theme.edge, theme.top);
    }

    void squares(float x, float y, float width, float height) {
        painter.fill(x, y, width, height, DARK_SQUARE);
        painter.shapes.squares(x, y, width, height, painter.pixels(SQUARE), LIGHT_SQUARE);
    }

    void edge(float x, float y, float size, int argb, int bright) {
        painter.line(x + painter.pixel(), y + painter.pixel(), size - 2 * painter.pixel(), bright);
        painter.frame(x, y, size, size, argb);
    }

    void popup(float x, float y, float width, float height) {
        painter.shapes.shadow(x, y, width, height, Corner.CARD, SHADOW, 8, 22, -6, theme.shade);
        painter.shapes.shadow(x, y, width, height, Corner.CARD, SHADOW, 1, 4, 0, Theme.NEAR_POPUP);
        ground(x, y, width, height, Corner.CARD, grounds.popup);
        painter.shapes.border(x, y, width, height, Corner.CARD, theme.edge, theme.top);
    }

    void ring(Hit hit) {
        float x = hit.x - hit.ringX, y = hit.y - hit.ringY, width = hit.w + 2 * hit.ringX, height = hit.h + 2 * hit.ringY;
        painter.shapes.border(x, y, width, height, Corner.SHARP, theme.ring, theme.ring);
    }

    float width(String text, Weight weight) { return painter.writer.width(text, weight); }

    float width(Text text, Weight weight) { return width(text.get(), weight); }

    float text(Text words, Weight weight, float x, float y, float width, float height, int argb, float align) {
        return text(words.get(), words.isData(), weight, x, y, width, height, argb, align);
    }

    float text(Text words, Weight weight, float x, float y, float width, float height, int argb) {
        return text(words, weight, x, y, width, height, argb, 0);
    }

    float text(String text, boolean isData, Weight weight, float x, float y, float width, float height, int argb, float align) {
        String part = cut(text, weight, width);
        float wide = width(part, weight), left = x + Math.max(0, width - wide) * align, top = y + (height - Writer.LINE) / 2;
        if (text.isEmpty() || top >= area[3] || top + Writer.LINE <= area[1]) return wide;
        painter.writer.write(part, weight, left, top, argb);
        boolean isWhole = top + CAPITALS >= area[1] && top + Writer.LINE - CAPITALS <= area[3];
        if (isWhole) state.labels.add(new Label(part, text, isData, left, top + CAPITALS, wide));
        if (!part.equals(text)) tip(text, x, y, width, height);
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

    void tip(String text, float x, float y, float width, float height) {
        Hit part = new Hit("", x, y, width, height, area);
        if (over(part)) tip(text, part);
    }

    void tipBeside(String text, float x, float y, float width, float height, float words) {
        if (!over(x, y, width, height)) return;
        tip(text, new Hit("", x, y, words, height, area));
        isTipBeside = true;
    }

    void tip(String text, Hit of) {
        tip = text;
        tipOf = of;
        isTipBeside = false;
    }

    void icon(Icon icon, float x, float y, float height, float size, int argb) { painter.icon(icon, x, y + (height - size) / 2, size, argb); }

    float[] area(float x, float y, float width, float height) {
        float[] before = area;
        area = new float[] {Math.max(x, before[0]), Math.max(y, before[1]), Math.min(x + width, before[2]), Math.min(y + height, before[3])};
        painter.clip(x, y, width, height);
        return before;
    }

    void leave(float[] before) {
        area = before;
        painter.unclip();
    }

    boolean isSeen(float y, float height) { return y < area[3] && y + height > area[1]; }

    float areaTop() { return area[1]; }

    float areaBottom() { return area[3]; }

    void cover() {
        coverFrom = watched.size();
        area = new float[] {0, 0, sizes.width, sizes.height};
    }

    Hit hit(String id, float x, float y, float width, float height, Runnable click) {
        return hit(id, x, y, width, height, click == null ? null : (px, py) -> click.run());
    }

    Hit hit(String id, float x, float y, float width, float height, Hit.Point click) {
        Hit hit = new Hit(id, x, y, width, height, area);
        hit.click = click;
        state.hits.add(hit);
        return hit;
    }

    boolean over(float x, float y, float width, float height) { return over(new Hit("", x, y, width, height, area)); }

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

    boolean isSameAt(float x, float y) {
        for (int i = 0; i < watched.size(); i++) if (takes(i, watched.get(i), x, y) != inside.get(i)) return false;
        return true;
    }

    static String say(String kind, Object... words) { return Text.of("albedo.ui.say." + kind, words).get(); }

    Hit iconButton(String id, Icon icon, String name, float x, float y, int argb, Runnable action) {
        Hit hit = hit(id, x, y, Sizes.SMALL_BUTTON, Sizes.SMALL_BUTTON, action);
        hit.hasFocus = action != null;
        if (name != null) hit.spoken = say("button", name);
        boolean over = over(hit), lit = over && action != null;
        if (lit) painter.shapes.box(x, y, hit.w, hit.h, Corner.KEY, theme.control);
        if (over && name != null) tip(name, hit);
        painter.fade(action == null ? OFF : 1);
        icon(icon, x + (hit.w - Sizes.ICON) / 2, y, hit.h, Sizes.ICON, lit && argb == theme.quiet ? theme.ink : argb);
        painter.unfade();
        return hit;
    }

    static final float BUTTON_PADDING = 13, ICON_GAP = 7, ARROW = 14;

    float buttonWidth(Text name, Icon icon, boolean arrow) {
        float words = name == null ? 0 : width(name, Weight.STRONG) + (icon == null ? 0 : ICON_GAP);
        return 2 * BUTTON_PADDING + words + (icon == null ? 0 : Sizes.ICON) + (arrow ? ARROW + ICON_GAP : 0);
    }

    Hit button(String id, Icon icon, Text name, boolean arrow, boolean main, float x, float y, float width, Runnable action) {
        Hit hit = hit(id, x, y, width, Sizes.CONTROL, action);
        hit.hasFocus = action != null;
        if (name != null) hit.spoken = say("button", name.get());
        boolean over = over(hit) && action != null;
        painter.fade(action == null ? OFF : main && over ? 0.9f : 1);
        if (main) painter.shapes.box(x, y, width, hit.h, Corner.KEY, theme.accent);
        else raised(x, y, width, hit.h, Corner.KEY, over ? theme.hover : theme.control);
        int ink = main ? theme.onAccent : theme.ink;
        float at = x + (width - buttonWidth(name, icon, arrow)) / 2 + BUTTON_PADDING;
        if (icon != null) icon(icon, at, y, hit.h, Sizes.ICON, ink);
        if (icon != null) at += Sizes.ICON + ICON_GAP;
        if (name != null) at += text(name, Weight.STRONG, at, y, width(name, Weight.STRONG) + 1, hit.h, ink) + ICON_GAP;
        if (arrow) icon(Icon.DOWN, at, y, hit.h, ARROW, ink);
        painter.unfade();
        return hit;
    }
}
