// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** A picture on a page that the mod draws. It is drawn again only after an input, in a client tick, or when the mouse gets to another control. */
public interface Drawing {
    /** In GUI units. menuHeight: that of the whole menu, from 232 to 460. */
    float height(float width, float menuHeight);

    /** (0, 0) is the top left corner of the picture. Nothing outside of it is shown. */
    void draw(Canvas canvas, float width, float height);
}
