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

    /** Two rows side by side where there is room, such as a color and a switch for each of 16 teams. */
    static Block grid(List<Row> rows) { return BlockData.grid(rows); }

    /**
     * Very many rows, such as all sounds. The menu asks only for those in view. They are all of one height, and a
     * name has more room beside a slider than in a card.
     */
    static Block rows(int count, IntFunction<Row> rows) { return BlockData.rows(count, rows); }

    /** A list that the player puts in order, by dragging or with the menu of Button.more. */
    static Block ordered(List<Row> rows, Move move) { return BlockData.ordered(rows, move); }

    /** Things of the player of which one is in use, such as profiles. Its icon is Icon.CHECK, that of the others Icon.NONE. */
    static Block list(List<Row> rows) { return BlockData.list(rows); }

    /** Things to pick from, in columns. The menu asks only for those in view. */
    static Block tiles(int count, IntFunction<Tile> tiles) { return BlockData.tiles(count, tiles); }

    /** Controls without a card, such as a button that adds something, or a field for a search. */
    static Block bar(Control... controls) { return BlockData.bar(Row.of("bar", controls)); }

    /** The same with an id, for Menu.edit. */
    static Block bar(String id, Control... controls) { return BlockData.bar(Row.of(id, controls)); }

    /** There is nothing yet, and what to do about it. */
    static Block empty(Text text, Control... controls) { return BlockData.empty(text, controls); }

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

    /** WORDS is for a sample of letters: two lines of 29 units, or of 23 in a small window. */
    enum Size { WORDS, NORMAL, HIGH }
}
