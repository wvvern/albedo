// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Tile;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.menu.RowPlan.Place;
import dev.albedo.settingsui.internal.menu.State.Carried;
import dev.albedo.settingsui.internal.page.BlockData;
import dev.albedo.settingsui.internal.page.BlockData.Kind;
import dev.albedo.settingsui.internal.page.RowData;

import java.util.ArrayList;
import java.util.List;

/** Draws the blocks of a page, one under the other, and says how high they are. */
final class Blocks {
    private static final float EDGE = 1, EMPTY = 34, LEAST_TILE = 150, TILE_PADDING = 9, TILE_PICTURE = 24, TILE_CHECK = 14;
    private static final float PICTURE = 128, PICTURE_COMPACT = 80, HIGH = 176, HIGH_COMPACT = 120, WORDS = 84, WORDS_COMPACT = 64;
    private static final float WORDS_X = 16, WORDS_Y = 12, WORDS_X_COMPACT = 12, WORDS_Y_COMPACT = 8, INSIDE = 0.45f, HELD = 0.4f;
    private static final int WORDS_GROUND = 0xFF23262D;

    private final MenuView view;
    private final Ui ui;
    private final Controls controls;
    private final Rows rows;

    Blocks(MenuView view, Ui ui, Controls controls, Rows rows) {
        this.view = view;
        this.ui = ui;
        this.controls = controls;
        this.rows = rows;
    }

    float height(List<BlockData> blocks, float w) {
        float high = 0;
        for (BlockData block : blocks) high += height(block, w) + Sizes.GAP;
        return Math.max(0, high - Sizes.GAP);
    }

    /** id: of the first one. Returns the end of the last one. */
    void draw(List<BlockData> blocks, String id, float x, float y, float w) {
        float at = y;
        for (int i = 0; i < blocks.size(); i++) {
            float h = height(blocks.get(i), w);
            draw(blocks.get(i), id + i, x, at, w, h);
            at += h + Sizes.GAP;
        }
    }

    private float leftWidth(float w) { return ui.sizes.narrow ? w : ui.sizes.left; }

    private float rightWidth(float w) { return ui.sizes.narrow ? w : w - ui.sizes.left - Sizes.GAP; }

    float height(BlockData block, float w) {
        switch (block.kind) {
            case BAR:
                return rows.height(block.rows.get(0), Place.BAR, w, false);
            case ROWS:
                return block.count == 0 ? 0 : block.count * rowHeight(block, w) + 2 * EDGE;
            case TILES:
                int columns = columns(w), lines = (block.count + columns - 1) / columns;
                return Math.max(0, lines * (Sizes.TILE + Sizes.TILE_GAP) - Sizes.TILE_GAP);
            case EMPTY:
                boolean hasControls = !block.rows.get(0).controls.isEmpty();
                return 2 * (EMPTY + EDGE) + Writer.LINE + (hasControls ? Sizes.GAP + Sizes.CONTROL : 0);
            case PREVIEW:
                return pictureHeight(block);
            case SPLIT:
                float left = height(block.left, leftWidth(w)), right = height(block.right, rightWidth(w));
                return ui.sizes.narrow ? left + (left > 0 && right > 0 ? Sizes.GAP : 0) + right : Math.max(left, right);
            case GRID:
                return (block.rows.size() + 1) / 2 * ui.sizes.row + 2 * EDGE;
            default:
                float high = 2 * EDGE;
                List<RowData> all = flat(block);
                for (int i = 0; i < all.size(); i++) high += rowHeight(block, all, i, w);
                return all.isEmpty() ? 0 : high;
        }
    }

    private float pictureHeight(BlockData block) {
        boolean compact = ui.sizes.compact;
        switch (block.size) {
            case WORDS:
                return compact ? WORDS_COMPACT : WORDS;
            case HIGH:
                return compact ? HIGH_COMPACT : HIGH;
            default:
                return compact ? PICTURE_COMPACT : PICTURE;
        }
    }

    void draw(BlockData block, String id, float x, float y, float w, float h) {
        if (h <= 0) return;
        switch (block.kind) {
            case BAR:
                rows.draw(block.rows.get(0), Place.BAR, null, x, y, w, h, false);
                break;
            case ROWS:
                manyRows(block, x, y, w, h);
                break;
            case TILES:
                tiles(block, x, y, w);
                break;
            case EMPTY:
                empty(block, x, y, w, h);
                break;
            case PREVIEW:
                if (ui.isSeen(y, h)) picture(block, x, y, w, h);
                break;
            case SPLIT:
                draw(block.left, id + "/left", x, y, leftWidth(w));
                float left = height(block.left, leftWidth(w)) + Sizes.GAP, rightWide = rightWidth(w);
                draw(block.right, id + "/right", x + w - rightWide, ui.sizes.narrow ? y + left : y, rightWide);
                break;
            case GRID:
                grid(block, x, y, w, h);
                break;
            default:
                card(block, id, x, y, w, h);
        }
    }

    /** The row at the foot of the window. */
    void foot(RowData row, float x, float y, float w, float h) { rows.draw(row, Place.FOOT, null, x, y, w, h, true); }

    private void container(float x, float y, float w, float h) { ui.card(x, y, w, h, Sizes.ROUND_CARD, ui.theme.card); }

    /** With the rows inside of those that are open. */
    private List<RowData> flat(BlockData block) {
        List<RowData> all = new ArrayList<>();
        for (RowData row : block.rows) {
            all.add(row);
            if (row.inside != null && view.isOpen(row)) all.addAll(row.inside);
        }
        return all;
    }

    private Place placeOf(BlockData block, RowData row) {
        if (block.kind == Kind.LIST) return block.move == null ? Place.LIST : Place.ORDERED;
        if (view.isHome()) return Place.MODS;
        return block.rows.contains(row) ? Place.CARD : Place.INSIDE;
    }

    private float rowHeight(BlockData block, List<RowData> all, int index, float w) {
        return rows.height(all.get(index), placeOf(block, all.get(index)), w - 2 * EDGE, index > 0);
    }

    private void card(BlockData block, String id, float x, float y, float w, float h) {
        container(x, y, w, h);
        List<RowData> all = flat(block);
        Carried carried = ui.state.carried != null && ui.state.carried.list.equals(id) ? ui.state.carried : null;
        float at = y + EDGE, inner = x + EDGE, wide = w - 2 * EDGE;
        boolean picks = all.stream().anyMatch(row -> row.chosen);
        float[] tops = new float[all.size() + 1];
        for (int i = 0; i < all.size(); i++) {
            RowData row = all.get(i);
            float high = rowHeight(block, all, i, w);
            tops[i] = at;
            Place place = placeOf(block, row);
            ground(row, place, inner, at, wide, high, i == 0, i == all.size() - 1);
            if (place == Place.ORDERED) {
                int index = i;
                ui.c.fade(carried != null && carried.from == i ? HELD : 1);
                rows.draw(row, place, new Rows.Order(i, all.size(), picks, to -> block.move.move(index, to)), inner, at, wide, high, i > 0);
                ui.c.unfade();
                grip(block, id, row, i, all.size(), inner, at, high, tops);
            } else {
                rows.draw(row, place, null, inner, at, wide, high, i > 0);
            }
            at += high;
        }
        tops[all.size()] = at;
        if (carried == null || carried.to == carried.from) return;
        ui.c.fill(inner, tops[carried.to > carried.from ? carried.to + 1 : carried.to] - 1, wide, 2, ui.theme.accent);
    }

    /** Behind a row that is chosen, or that stands inside of another one. */
    private void ground(RowData row, Place place, float x, float y, float w, float h, boolean isFirst, boolean isLast) {
        boolean isChosen = place == Place.ORDERED && row.chosen;
        if (!isChosen && place != Place.INSIDE) return;
        int sunk = ui.theme.sunk, argb = isChosen ? ui.theme.control : Math.round(255 * INSIDE) << 24 | sunk & 0xFFFFFF;
        // The container is round, and so are the first and the last row in it.
        float round = Sizes.ROUND_CARD - EDGE, over = isFirst ? 0 : round, under = isLast ? 0 : round;
        float[] before = ui.area(x, y, w, h);
        ui.c.shapes.round(x, y - over, w, h + over + under, round, argb);
        ui.leave(before);
    }

    /** tops: the upper sides of all rows, which are known when the mouse moves. */
    private void grip(BlockData block, String list, RowData row, int index, int count, float x, float y, float h, float[] tops) {
        Hit hit = ui.hit(row.id + "/grip", x + 4, y, RowPlan.GRIP, h, () -> ui.state.carried = new Carried(list, index));
        hit.hasFocus = false;
        hit.drag = (px, py) -> {
            int to = 0;
            for (int i = 0; i < count; i++) if (i != index && py > (tops[i] + tops[i + 1]) / 2) to++;
            if (ui.state.carried != null) ui.state.carried.to = to;
        };
        hit.release = (px, py) -> {
            Carried carried = ui.state.carried;
            ui.state.carried = null;
            if (carried != null && carried.to != index) block.move.move(index, carried.to);
        };
        ui.over(hit);
        ui.icon(Icon.GRIP, x + 4 + (RowPlan.GRIP - 15) / 2, y, h, 15, ui.theme.faint);
    }

    private void grid(BlockData block, float x, float y, float w, float h) {
        container(x, y, w, h);
        float half = (w - 2 * EDGE) / 2, high = ui.sizes.row;
        for (int i = 0; i < block.rows.size(); i++) {
            float left = x + EDGE + i % 2 * half, top = y + EDGE + i / 2 * high;
            rows.draw(block.rows.get(i), Place.GRID, null, left, top, i % 2 == 0 ? half - 1 : half, high, i > 1);
            if (i % 2 == 0) ui.c.upright(left + half - 1, top, high, ui.theme.line);
        }
    }

    private float rowHeight(BlockData block, float w) { return rows.height((RowData) block.row.apply(0), Place.ROWS, w - 2 * EDGE, true); }

    private void manyRows(BlockData block, float x, float y, float w, float h) {
        container(x, y, w, h);
        float high = rowHeight(block, w), top = y + EDGE;
        // One more at each end for the keyboard, and always one, to which it can go.
        int from = Math.max(0, Math.min(block.count, (int) ((ui.areaTop() - top) / high)) - 1);
        int to = Math.min(block.count, Math.max(0, (int) ((ui.areaBottom() - top) / high) + 1) + 1);
        for (int i = from; i < to; i++) {
            Row row = block.row.apply(i);
            rows.draw((RowData) row, Place.ROWS, null, x + EDGE, top + i * high, w - 2 * EDGE, high, i > 0);
        }
    }

    private static int columns(float w) { return Math.max(1, (int) ((w + Sizes.TILE_GAP) / (LEAST_TILE + Sizes.TILE_GAP))); }

    private void tiles(BlockData block, float x, float y, float w) {
        int columns = columns(w);
        float wide = (w + Sizes.TILE_GAP) / columns - Sizes.TILE_GAP, line = Sizes.TILE + Sizes.TILE_GAP;
        int lines = (block.count + columns - 1) / columns;
        int from = Math.max(0, Math.min(lines, (int) ((ui.areaTop() - y) / line)) - 1);
        int to = Math.max(0, (int) ((ui.areaBottom() - y) / line) + 1) + 1;
        for (int i = from * columns; i < Math.min(block.count, to * columns); i++) {
            tile(block.tile.apply(i), "tile/" + i, x + i % columns * (wide + Sizes.TILE_GAP), y + i / columns * line, wide);
        }
    }

    private void tile(Tile tile, String id, float x, float y, float w) {
        Hit hit = ui.hit(id, x, y, w, Sizes.TILE, tile.press());
        hit.spoken = Ui.say(tile.isChosen() ? "chosen" : "button", tile.name().get());
        boolean over = ui.over(hit), chosen = tile.isChosen();
        if (chosen) ui.c.shapes.round(x, y, w, hit.h, Sizes.ROUND, ui.theme.control);
        int edge = chosen ? ui.theme.ring : over ? ui.theme.top : ui.theme.line;
        ui.c.shapes.border(x, y, w, hit.h, Sizes.ROUND, ui.c.thin(), edge, edge);
        float at = x + EDGE + TILE_PADDING, end = x + w - EDGE - TILE_PADDING;
        Image picture = tile.picture();
        if (picture != null) {
            controls.picture(picture, at, y + (hit.h - TILE_PICTURE) / 2, TILE_PICTURE);
            at += TILE_PICTURE + TILE_PADDING;
        }
        if (chosen) {
            end -= TILE_CHECK;
            ui.icon(Icon.CHECK, end, y, hit.h, TILE_CHECK, ui.theme.ink);
            end -= TILE_PADDING;
        }
        ui.text(tile.name(), Weight.TEXT, at, y, end - at, hit.h, chosen || over ? ui.theme.ink : ui.theme.quiet);
    }

    private void empty(BlockData block, float x, float y, float w, float h) {
        container(x, y, w, h);
        float top = y + EDGE + EMPTY;
        ui.text(block.text, Weight.TEXT, x + Sizes.GAP, top, w - 2 * Sizes.GAP, Writer.LINE, ui.theme.quiet, 0.5f);
        RowData row = block.rows.get(0);
        float wide = -Sizes.NEAR;
        for (int i = 0; i < row.controls.size(); i++) wide += controls.width(row.controls.get(i), row.id + "/" + i, w, false) + Sizes.NEAR;
        rows.draw(row, Place.BAR, null, x + (w - wide) / 2, top + Writer.LINE + Sizes.GAP, wide, Sizes.CONTROL, false);
    }

    void picture(BlockData block, float x, float y, float w, float h) {
        boolean isWords = block.size == dev.albedo.settingsui.api.Block.Size.WORDS, compact = ui.sizes.compact;
        float aroundX = EDGE + (isWords ? compact ? WORDS_X_COMPACT : WORDS_X : 0), aroundY = EDGE + (isWords ? compact ? WORDS_Y_COMPACT : WORDS_Y
            : 0);
        ui.frame(x, y, w, h, isWords ? WORDS_GROUND : ui.theme.picture(), () ->
            view.picture(block, ui, x + aroundX, y + aroundY, w - 2 * aroundX, h - 2 * aroundY));
    }
}
