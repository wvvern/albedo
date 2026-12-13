// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;

import java.io.File;

/** What differs between 1.8.9 and 1.12.2. */
final class Version {
    private Version() {}

    static FontRenderer font() { return Minecraft.getMinecraft().fontRendererObj; }

    static File gameFolder() { return Minecraft.getMinecraft().mcDataDir; }

    static boolean inWorld() { return Minecraft.getMinecraft().theWorld != null; }

    static String translate(String key) { return StatCollector.translateToLocal(key); }

    /** This version has no narrator. */
    static void say(String text) {}
}
