// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PageData;

import java.util.List;
import java.util.function.Predicate;

/** What one page shows. It says what there is, and the menu places and draws it. */
public interface Page {
    static Page of(Row... rows) {
        return new PageData().add(rows);
    }

    static Page of(List<Row> rows) {
        return of(rows.toArray(new Row[0]));
    }

    Page add(Row... rows);

    /** One of the words above the page. The tab with the longest path that the open path starts with is the chosen one. */
    Page tab(Text name, String... path);

    /** With a number behind the name, as long as there is room for it. */
    Page tab(Text name, int count, String... path);

    /** This page is about one thing of a list. The arrow and Escape lead to the page of the path. */
    Page back(String... path);

    /** The name of the one thing that the page is about. */
    Page title(Text title);

    /** The same as a field. A text that is not valid stays in the field, in red. */
    Page title(Value<String> name, Predicate<String> valid);

    /** Buttons that move the thing in its list; null turns one off. */
    Page order(Runnable up, Runnable down);

    /** A button that takes the thing away. There is no question, because Undo brings it back. */
    Page remove(Runnable remove);

    /** The picture above the rows. */
    Page picture(Drawing drawing);

    /** The picture is also a way to set a place: gets each click and drag, from (0, 0) at the top left to (1, 1). */
    Page picture(Drawing drawing, Pointer pointer);

    /** Puts the picture at the right of the rows where there is room, with these rows under it. */
    Page beside(Row... rows);

    /** A button in the bottom line. */
    Page button(Button button);

    interface Pointer {
        void at(float x, float y);
    }
}
