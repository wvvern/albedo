// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.BlockData;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;

public interface Block {
    static Block card(Row... rows) { return card(Arrays.asList(rows)); }

    static Block card(List<Row> rows) { return BlockData.card(rows); }

    static Block grid(List<Row> rows) { return BlockData.grid(rows); }

    static Block rows(int count, IntFunction<Row> rows) { return BlockData.rows(count, rows); }

    static Block ordered(List<Row> rows, Move move) { return BlockData.ordered(rows, move); }

    static Block list(List<Row> rows) { return BlockData.list(rows); }

    static Block tiles(int count, IntFunction<Tile> tiles) { return BlockData.tiles(count, tiles); }

    static Block bar(Control... controls) { return BlockData.bar(controls); }

    static Block empty(Text text, Control... controls) { return BlockData.empty(text, controls); }

    static Block preview(Size size, Drawing drawing) { return BlockData.preview(size, drawing, false); }

    static Block moving(Size size, Drawing drawing) { return BlockData.preview(size, drawing, true); }

    static Block split(List<Block> left, List<Block> right) { return BlockData.split(left, right); }

    interface Move {
        void move(int from, int to);
    }

    enum Size { LOW, NORMAL, HIGH }
}
