// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Tile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

/** A block with every part that any kind of block can have. */
public final class BlockData implements Block {
    public enum Kind { CARD, GRID, ROWS, LIST, TILES, BAR, EMPTY, PREVIEW, SPLIT }

    public final Kind kind;
    public List<RowData> rows = Collections.emptyList();
    /** Of rows and tiles that are made when they are in view. */
    public int count;
    public IntFunction<Row> row;
    public IntFunction<Tile> tile;
    /** Null for a list that has no order. */
    public Move move;
    public Text text;
    public Size size;
    public Drawing drawing;
    public boolean moves;
    public List<BlockData> left = Collections.emptyList(), right = Collections.emptyList();

    private BlockData(Kind kind) {
        this.kind = kind;
    }

    private static BlockData of(Kind kind, List<Row> rows) {
        BlockData block = new BlockData(kind);
        block.rows = new ArrayList<>();
        for (Row row : rows) block.rows.add((RowData) row);
        return block;
    }

    static List<BlockData> of(List<Block> blocks) {
        List<BlockData> all = new ArrayList<>();
        for (Block block : blocks) all.add((BlockData) block);
        return all;
    }

    public static Block card(List<Row> rows) { return of(Kind.CARD, rows); }

    public static Block grid(List<Row> rows) { return of(Kind.GRID, rows); }

    public static Block bar(Control... controls) {
        String id = "bar";
        for (int i = controls.length - 1; i >= 0; i--) {
            Text name = controls[i] instanceof Button ? ((Button) controls[i]).name() : ((ControlData) controls[i]).name;
            if (name != null) id = RowData.idOf(name);
        }
        return of(Kind.BAR, Collections.singletonList(Row.of(id, controls)));
    }

    public static Block rows(int count, IntFunction<Row> rows) {
        BlockData block = new BlockData(Kind.ROWS);
        block.count = count;
        block.row = rows;
        return block;
    }

    public static Block list(List<Row> rows) { return of(Kind.LIST, rows); }

    public static Block ordered(List<Row> rows, Move move) {
        BlockData block = of(Kind.LIST, rows);
        block.move = move;
        return block;
    }

    public static Block tiles(int count, IntFunction<Tile> tiles) {
        BlockData block = new BlockData(Kind.TILES);
        block.count = count;
        block.tile = tiles;
        return block;
    }

    public static Block empty(Text text, Control... controls) {
        BlockData block = of(Kind.EMPTY, Collections.singletonList(Row.of("empty", controls)));
        block.text = text;
        return block;
    }

    public static Block preview(Size size, Drawing drawing, boolean moves) {
        BlockData block = new BlockData(Kind.PREVIEW);
        block.size = size;
        block.drawing = drawing;
        block.moves = moves;
        return block;
    }

    public static Block split(List<Block> left, List<Block> right) {
        BlockData block = new BlockData(Kind.SPLIT);
        block.left = of(left);
        block.right = of(right);
        return block;
    }
}
