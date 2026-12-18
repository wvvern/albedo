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

/** The page: its tabs and what stands still above, and the part that scrolls. */
final class PageView {
    private static final float LEAST_THUMB = 24;
    private static final int TRACK_HOVER = 0x8C;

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
        boolean isTop = !page.top.isEmpty() || !page.tabs.isEmpty(), fills = page.blocks.isEmpty() && page.bottom == null;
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
        if (fills) view.scroll(y, 0, 0);
        else if (page.bottom == null) scroll(x, y, w, end - y);
        else withBottom(x, y, w, end - s.bottom);
        if (page.foot != null) foot(end);
    }

    private void foot(float y) {
        Sizes s = ui.sizes;
        float[] before = ui.area(s.x, y, s.w, s.y + s.h - y);
        ui.inside(s.x, s.y, s.w, s.h);
        // Its lower corners are those of the window.
        ui.c.shapes.box(s.x, s.y, s.w, s.h, Corner.WINDOW, ui.grounds.side);
        blocks.foot(page.foot, s.innerX(), y, s.innerW(), s.foot);
        ui.leave(before);
    }

    private void tabs(float x, float y, float w) {
        List<PageData.Tab> main = new ArrayList<>(), aside = new ArrayList<>(), ordered = new ArrayList<>();
        List<Text> mainNames = new ArrayList<>(), asideNames = new ArrayList<>(), orderedNames = new ArrayList<>();
        for (PageData.Tab tab : page.tabs) {
            if (tab.aside) {
                aside.add(tab);
                asideNames.add(tab.name);
            } else {
                main.add(tab);
                mainNames.add(tab.name);
            }
        }
        ordered.addAll(main);
        ordered.addAll(aside);
        orderedNames.addAll(mainNames);
        orderedNames.addAll(asideNames);
        int chosen = -1;
        for (int i = 0; i < ordered.size(); i++) {
            PageData.Tab tab = ordered.get(i);
            boolean isOpen = MenuView.beginsWith(view.path(), tab.path);
            if (isOpen && (chosen < 0 || tab.path.size() > ordered.get(chosen).path.size())) chosen = i;
        }
        float actionW = page.tabAction == null ? 0 : controls.width(page.tabAction, "tab/action", w, true);
        float actionSpace = actionW > 0 ? actionW + Sizes.NEAR : 0;
        if (aside.isEmpty() || main.isEmpty()) {
            controls.tabs("tab", orderedNames, chosen, x, y, Math.max(0, w - actionSpace), index -> view.go(ordered.get(index).path));
            drawTabAction(x + w - actionW, y, actionW);
            return;
        }
        float mainW = controls.tabsWidth(mainNames), asideW = controls.tabsWidth(asideNames);
        if (mainW + Sizes.GAP + actionSpace + asideW <= w + 1) {
            int mainChosen = chosen >= 0 && chosen < main.size() ? chosen : -1;
            int asideChosen = chosen >= main.size() ? chosen - main.size() : -1;
            controls.tabGroup("tab", mainNames, mainChosen, 0, chosen < 0, x, y, index -> view.go(main.get(index).path));
            drawTabAction(x + w - asideW - actionSpace, y, actionW);
            controls.tabGroup("tab", asideNames, asideChosen, main.size(), false, x + w - asideW, y, index -> view.go(aside.get(index).path));
        } else {
            controls.tabs("tab", orderedNames, chosen, x, y, Math.max(0, w - actionSpace), index -> view.go(ordered.get(index).path));
            drawTabAction(x + w - actionW, y, actionW);
        }
    }

    private void drawTabAction(float x, float y, float w) {
        if (page.tabAction == null || w <= 0) return;
        float top = y + (Sizes.CONTROL - Controls.height(page.tabAction)) / 2;
        controls.draw(page.tabAction, "tab/action", null, false, true, x, top, w);
    }

    /** The blocks at the bottom follow the others, but they never lie deeper than end. */
    private void withBottom(float x, float y, float w, float end) {
        Sizes s = ui.sizes;
        float below = page.bottom.isEmpty() ? 0 : blocks.height(page.bottom, w) + Sizes.GAP, high = blocks.height(page.blocks, w), top = y + s.top;
        float shown = Math.max(0, Math.min(high, end - below - top));
        BlockData only = page.blocks.size() == 1 ? page.blocks.get(0) : null;
        if (only != null && Blocks.hasRows(only)) list(only, x, top, w, shown, high > shown + 0.5f);
        else scroll(x, y, w, shown + s.top);
        blocks.draw(page.bottom, "bottom", x, top + shown + Sizes.GAP, w);
    }

    /** One block whose rows scroll inside of it. */
    private void list(BlockData block, float x, float y, float w, float shown, boolean isCut) {
        blocks.aside(isCut ? Sizes.SCROLL_BAR : 0);
        float high = blocks.height(block, w), most = isCut ? high - shown : 0, scroll = view.scroll(y, shown, most);
        int first = ui.state.hits.size();
        blocks.list(block, "block0", x, y, w, shown, scroll);
        blocks.aside(0);
        for (Hit hit : ui.state.hits.subList(first, ui.state.hits.size())) hit.scrolls = true;
        float step = ui.c.pixel(), right = x + w - step;
        // Free of the border around it.
        if (isCut) bar(right - Sizes.SCROLL_BAR, right - 3 * step, y + 3 * step, shown - 6 * step, high, scroll, most);
        if (ui.state.over == null) ui.state.follow(block.rows);
    }

    private void scroll(float x, float y, float w, float h) {
        Sizes s = ui.sizes;
        // What stands below the blocks has that room below itself.
        float content = s.top + blocks.height(page.blocks, w) + (page.bottom == null ? s.bottom : 0), most = Math.max(0, content - h);
        float scroll = view.scroll(y, h, most);
        float[] before = ui.area(s.pageX(), y, s.pageW(), h);
        int first = ui.state.hits.size();
        blocks.draw(page.blocks, "block", x, y + s.top - scroll, w);
        for (Hit hit : ui.state.hits.subList(first, ui.state.hits.size())) hit.scrolls = true;
        ui.leave(before);
        float right = s.pageX() + s.pageW() - Sizes.SCROLL_BAR;
        if (most > 0) bar(right, right + 1, y, h, content, scroll, most);
    }

    /** left: of what is drawn. */
    private void bar(float x, float left, float y, float h, float content, float scroll, float most) {
        // In a short box the thumb is at most half of it, so that it can move.
        float thumb = Math.max(Math.min(LEAST_THUMB, h / 2), h * h / content), way = h - thumb, top = y + way * scroll / most;
        if (way <= 0) return;
        Hit hit = ui.hit("scroll", x, y, Sizes.SCROLL_BAR, h, (px, py) -> {
            boolean isOnThumb = py >= top && py < top + thumb;
            view.holdBar(isOnThumb ? py - top : thumb / 2);
            view.scrollTo((py - y - (isOnThumb ? py - top : thumb / 2)) / way * most);
        });
        hit.hasFocus = false;
        hit.drag = (px, py) -> view.scrollTo((py - y - view.heldBar()) / way * most);
        boolean lit = ui.over(hit) || ui.dragging(hit);
        ui.c.fill(left, top, 2 * ui.c.pixel(), thumb, ui.theme.faint(lit ? TRACK_HOVER : Theme.TRACK));
    }
}
