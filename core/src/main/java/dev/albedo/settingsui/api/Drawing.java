// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** A picture that the mod draws. It is drawn again only after an input, in a client tick, and in each frame for Block.moving. */
public interface Drawing {
    /** In real pixels. (0, 0) is the top left corner of the picture. Nothing outside of it is shown. */
    void draw(Canvas canvas, int width, int height);
}
