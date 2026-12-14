// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.page.BlockData;
import dev.albedo.settingsui.internal.page.BlockData.Kind;
import dev.albedo.settingsui.internal.page.PageData;

import java.util.ArrayList;
import java.util.List;

/** The page: its tabs and what stands still above, and the part that scrolls. */
final class PageView {
    private static final float THUMB = 4, LEAST_THUMB = 24;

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
        Sizes s = ui.sizes;
        return s.pageW() - 2 * s.padding;
    }

    /** Of the first page, whose window is as high as its content. */
    float height() { return ui.sizes.top + blocks.height(page.blocks, wide()) + ui.sizes.bottom; }

    void draw() {
        Sizes s = ui.sizes;
        float x = s.pageX() + s.padding, w = wide(), y = s.pageY(), end = y + s.pageH();
        boolean isTop = !page.top.isEmpty() || !page.tabs.isEmpty(), fills = page.blocks.isEmpty();
        if (isTop) y += s.compact ? 12 : 16;
        if (!page.tabs.isEmpty()) {
            tabs(x, y, w);
            y += Sizes.CONTROL + Sizes.GAP;
        }
        for (int i = 0; i < page.top.size(); i++) {
            BlockData block = page.top.get(i);
            float h = blocks.height(block, w);
            if (fills && i == page.top.size() - 1 && block.kind == Kind.PREVIEW) h = Math.max(h, end - s.bottom - y);
            blocks.draw(block, "top" + i, x, y, w, h);
            y += h + Sizes.GAP;
        }
        if (isTop) y -= Sizes.GAP;
        if (!fills) scroll(x, y, w, end - y);
        if (page.foot != null) foot(end);
    }

    private void foot(float y) {
        Sizes s = ui.sizes;
        float[] before = ui.area(s.innerX(), y, s.innerW(), s.foot);
        // Its lower corners are those of the window.
        ui.c.shapes.round(s.innerX(), y - Sizes.ROUND_WINDOW, s.innerW(), s.foot + Sizes.ROUND_WINDOW, Sizes.ROUND_WINDOW - 1, ui.theme.side);
        blocks.foot(page.foot, s.innerX(), y, s.innerW(), s.foot);
        ui.leave(before);
    }

    private void tabs(float x, float y, float w) {
        List<Text> names = new ArrayList<>();
        int chosen = -1;
        for (int i = 0; i < page.tabs.size(); i++) {
            PageData.Tab tab = page.tabs.get(i);
            names.add(tab.name);
            boolean isOpen = MenuView.beginsWith(view.path(), tab.path);
            if (isOpen && (chosen < 0 || tab.path.size() > page.tabs.get(chosen).path.size())) chosen = i;
        }
        controls.tabs("tab", names, chosen, x, y, w, index -> view.go(page.tabs.get(index).path));
    }

    private void scroll(float x, float y, float w, float h) {
        Sizes s = ui.sizes;
        float content = s.top + blocks.height(page.blocks, w) + s.bottom, most = Math.max(0, content - h);
        float scroll = view.scroll(y, h, most);
        float[] before = ui.area(s.pageX(), y, s.pageW(), h);
        int first = ui.state.hits.size();
        blocks.draw(page.blocks, "block", x, y + s.top - scroll, w);
        for (Hit hit : ui.state.hits.subList(first, ui.state.hits.size())) hit.scrolls = true;
        ui.leave(before);
        if (most > 0 && !view.isHome()) bar(s.pageX() + s.pageW() - Sizes.SCROLL_BAR, y, h, content, scroll, most);
    }

    private void bar(float x, float y, float h, float content, float scroll, float most) {
        float thumb = Math.max(LEAST_THUMB, h * h / content), way = h - thumb, top = y + way * scroll / most;
        Hit hit = ui.hit("scroll", x, y, Sizes.SCROLL_BAR, h, (px, py) -> {
            boolean isOnThumb = py >= top && py < top + thumb;
            view.holdBar(isOnThumb ? py - top : thumb / 2);
            view.scrollTo((py - y - (isOnThumb ? py - top : thumb / 2)) / way * most);
        });
        hit.hasFocus = false;
        hit.drag = (px, py) -> view.scrollTo((py - y - view.heldBar()) / way * most);
        ui.over(hit);
        ui.c.shapes.round(x + (Sizes.SCROLL_BAR - THUMB) / 2, top, THUMB, thumb, THUMB / 2, ui.theme.hover);
    }
}
