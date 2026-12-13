// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.chat.NarratorChatListener;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.translation.I18n;

import java.io.File;

/** What differs between 1.8.9 and 1.12.2. */
final class Version {
    private Version() {}

    static FontRenderer font() { return Minecraft.getMinecraft().fontRenderer; }

    static File gameFolder() { return Minecraft.getMinecraft().gameDir; }

    static boolean inWorld() { return Minecraft.getMinecraft().world != null; }

    static String translate(String key) { return I18n.translateToLocal(key); }

    static void say(String text) {
        NarratorChatListener.INSTANCE.clear();
        NarratorChatListener.INSTANCE.say(ChatType.SYSTEM, new TextComponentString(text));
    }
}
