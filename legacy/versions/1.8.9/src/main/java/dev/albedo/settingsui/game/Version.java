// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.game;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;

import java.io.File;

final class Version {
    private Version() {}

    static FontRenderer font() { return Minecraft.getMinecraft().fontRendererObj; }

    static File gameFolder() { return Minecraft.getMinecraft().mcDataDir; }

    static boolean inWorld() { return Minecraft.getMinecraft().theWorld != null; }

    static String translate(String key) { return StatCollector.translateToLocal(key); }

    static void say(String text) {}
}
