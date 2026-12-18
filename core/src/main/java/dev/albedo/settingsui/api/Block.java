// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.BlockData;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;

/** A part of a page. Blocks stand one under the other, and the menu places and draws them. */
public interface Block {
    /** Rows that belong together. */
    static Block card(Row... rows) { return card(Arrays.asList(rows)); }

    static Block card(List<Row> rows) { return BlockData.card(rows); }

    /** Two rows side by side, such as a switch for each of 16 teams. A chip stands before the name. */
    static Block grid(List<Row> rows) { return BlockData.grid(rows); }

    /**
     * Very many rows, such as all sounds. The menu asks only for those in view. They are all of one height, and a
     * name has more room beside a slider than in a card.
     */
    static Block rows(int count, IntFunction<Row> rows) { return BlockData.rows(count, rows); }

    /** A list that the player puts in order, by dragging or with the menu of Button.more. */
    static Block ordered(List<Row> rows, Move move) { return BlockData.ordered(rows, move); }

    /** Things of the player of which one is in use, such as profiles: the one that is Row.chosen gets a check mark. */
    static Block list(List<Row> rows) { return BlockData.list(rows); }

    /** Things to pick from, in columns. The menu asks only for those in view. */
    static Block tiles(int count, IntFunction<Tile> tiles) { return BlockData.tiles(count, tiles); }

    /**
     * Controls without a card, such as a button that adds something, or a field for a search. Its id is the key of the first name in it, such as
     * that of the button.
     */
    static Block bar(Control... controls) { return BlockData.bar(controls); }

    /** There is nothing yet, and what to do about it. */
    static Block empty(Text text, Control... controls) { return BlockData.empty(text, controls); }

    /** A tinted callout banner with an icon, message, and optional action controls (such as Retry). */
    static Block notice(Icon icon, Text text, Control... controls) { return BlockData.notice(icon, text, controls); }

    /** A picture that the mod draws. As the last block of Page.top on a page with nothing else, it takes all the room. */
    static Block preview(Size size, Drawing drawing) { return BlockData.preview(size, drawing, false); }

    /** The same for a picture that moves by itself: it is drawn in each frame. */
    static Block moving(Size size, Drawing drawing) { return BlockData.preview(size, drawing, true); }

    /** A list at the left and the settings of what is chosen in it. One under the other when the window is narrow. */
    static Block split(List<Block> left, List<Block> right) { return BlockData.split(left, right); }

    interface Move {
        /** Both count from 0. to: where it stands afterwards. */
        void move(int from, int to);
    }

    /** 100, 128 and 176 units high, or 80, 80 and 120 in a small window. */
    enum Size { LOW, NORMAL, HIGH }
}
