// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.page.BlockData;
import dev.albedo.settingsui.internal.page.BlockData.Kind;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.List;

final class PageView {
    private static final float LEAST_THUMB = 24;

    private final MenuView view;
    private final Ui ui;
    private final Controls controls;
    private final Blocks blocks;
    private final PageData page;

    PageView(MenuView view, Ui ui, Controls controls, Blocks blocks) {
        this.view = view;
        this.ui = ui;
        this.controls = controls;
        this.blocks = blocks;
        this.page = view.page;
    }

    private float wide() {
        Sizes sizes = ui.sizes;
        return sizes.pageW() - 2 * sizes.padding;
    }

    float height() { return ui.sizes.top + blocks.height(page.blocks, wide()) + ui.sizes.bottom; }

    void draw() {
        Sizes sizes = ui.sizes;
        float x = sizes.pageX() + sizes.padding, width = wide(), y = sizes.pageY(), end = y + sizes.pageH();
        boolean isTop = !page.top.isEmpty() || !page.tabs.isEmpty(), fills = page.blocks.isEmpty() && page.bottom == null;
        if (isTop) y += sizes.compact ? 12 : 16;
        if (!page.tabs.isEmpty()) {
            tabs(x, y, width);
            y += Sizes.CONTROL + Sizes.GAP;
        }
        for (int i = 0; i < page.top.size(); i++) {
            BlockData block = page.top.get(i);
            float height = blocks.height(block, width);
            if (fills && i == page.top.size() - 1 && block.kind == Kind.PREVIEW) height = Math.max(height, end - sizes.bottom - y);
            blocks.draw(block, "top" + i, x, y, width, height);
            y += height + Sizes.GAP;
        }
        if (isTop) y -= Sizes.GAP;
        if (fills) view.scroll(y, 0, 0);
        else if (page.bottom == null) scroll(x, y, width, end - y);
        else withBottom(x, y, width, end - sizes.bottom);
        if (page.foot != null) foot(end);
    }

    private void foot(float y) {
        Sizes sizes = ui.sizes;
        float[] before = ui.area(sizes.x, y, sizes.w, sizes.y + sizes.h - y);
        ui.inside(sizes.x, sizes.y, sizes.w, sizes.h);
        ui.painter.shapes.box(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, ui.grounds.side);
        blocks.foot(page.foot, sizes.innerX(), y, sizes.innerW(), sizes.foot);
        ui.leave(before);
    }

    private void tabs(float x, float y, float width) {
        List<Text> names = new ArrayList<>();
        int chosen = -1;
        for (int i = 0; i < page.tabs.size(); i++) {
            PageData.Tab tab = page.tabs.get(i);
            names.add(tab.name);
            boolean isOpen = MenuView.beginsWith(view.path(), tab.path);
            if (isOpen && (chosen < 0 || tab.path.size() > page.tabs.get(chosen).path.size())) chosen = i;
        }
        controls.tabs("tab", names, chosen, x, y, width, index -> view.go(page.tabs.get(index).path));
    }

    private void withBottom(float x, float y, float width, float end) {
        Sizes sizes = ui.sizes;
        float below = page.bottom.isEmpty() ? 0 : blocks.height(page.bottom, width) + Sizes.GAP;
        float high = blocks.height(page.blocks, width), top = y + sizes.top;
        float shown = Math.max(0, Math.min(high, end - below - top));
        BlockData only = page.blocks.size() == 1 ? page.blocks.get(0) : null;
        if (only != null && Blocks.hasRows(only)) list(only, x, top, width, shown, high > shown + 0.5f);
        else scroll(x, y, width, shown + sizes.top);
        blocks.draw(page.bottom, "bottom", x, top + shown + Sizes.GAP, width);
    }

    private void list(BlockData block, float x, float y, float width, float shown, boolean isCut) {
        blocks.aside(isCut ? Sizes.SCROLL_BAR : 0);
        float high = blocks.height(block, width), most = isCut ? high - shown : 0, scroll = view.scroll(y, shown, most);
        int first = ui.state.hits.size();
        blocks.list(block, "block0", x, y, width, shown, scroll);
        blocks.aside(0);
        for (Hit hit : ui.state.hits.subList(first, ui.state.hits.size())) hit.scrolls = true;
        float step = ui.painter.pixel(), right = x + width - step;
        if (isCut) bar(right - Sizes.SCROLL_BAR, right - 3 * step, y + 3 * step, shown - 6 * step, high, scroll, most);
        if (ui.state.over == null) ui.state.follow(block.rows);
    }

    private void scroll(float x, float y, float width, float height) {
        Sizes sizes = ui.sizes;
        float content = sizes.top + blocks.height(page.blocks, width) + (page.bottom == null ? sizes.bottom : 0);
        float most = Math.max(0, content - height);
        float scroll = view.scroll(y, height, most);
        float[] before = ui.area(sizes.pageX(), y, sizes.pageW(), height);
        int first = ui.state.hits.size();
        blocks.draw(page.blocks, "block", x, y + sizes.top - scroll, width);
        for (Hit hit : ui.state.hits.subList(first, ui.state.hits.size())) hit.scrolls = true;
        ui.leave(before);
        float right = sizes.pageX() + sizes.pageW() - Sizes.SCROLL_BAR;
        if (most > 0 && !view.isHome()) bar(right, right + 1, y, height, content, scroll, most);
    }

    private void bar(float x, float left, float y, float height, float content, float scroll, float most) {
        float thumb = Math.max(Math.min(LEAST_THUMB, height / 2), height * height / content), way = height - thumb, top = y + way * scroll / most;
        if (way <= 0) return;
        Hit hit = ui.hit("scroll", x, y, Sizes.SCROLL_BAR, height, (px, py) -> {
            boolean isOnThumb = py >= top && py < top + thumb;
            view.holdBar(isOnThumb ? py - top : thumb / 2);
            view.scrollTo((py - y - (isOnThumb ? py - top : thumb / 2)) / way * most);
        });
        hit.hasFocus = false;
        hit.drag = (px, py) -> view.scrollTo((py - y - view.heldBar()) / way * most);
        ui.over(hit);
        ui.painter.fill(left, top, 2 * ui.painter.pixel(), thumb, ui.theme.faint(Theme.TRACK));
    }
}
