// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PageData;

import java.util.Arrays;
import java.util.List;

/** What one page shows. It says what there is, and the menu places and draws it. */
public interface Page {
    /** The blocks that scroll. */
    static Page of(Block... blocks) { return of(Arrays.asList(blocks)); }

    static Page of(List<Block> blocks) { return new PageData(blocks); }

    /** Blocks above the others, which stand still: a style and its picture, or a search. */
    Page top(Block... blocks);

    /**
     * Blocks below the others, always in view: what adds something to a list. If there is only one other block, and it has rows, they scroll
     * inside of it: it is as high as its rows, or as the room between the blocks above and below. Without blocks for that alone.
     */
    Page bottom(Block... blocks);

    /** One of the words above the page. The tab with the longest path that the open path starts with is the chosen one. */
    Page tab(Text name, String... path);

    /** A secondary tab placed off to the right, visually separated from the main tabs. */
    Page sideTab(Text name, String... path);

    /** A quiet auxiliary button placed on the tab row, directly to the left of any side tab. */
    Page tabAction(Button action);

    /** This page is about one thing, and the trail at the top ends with its name. */
    Page title(Text name);
}
