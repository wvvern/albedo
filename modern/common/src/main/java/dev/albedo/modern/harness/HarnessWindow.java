package dev.albedo.modern.harness;

import net.minecraft.client.Minecraft;

public final class HarnessWindow {
    private HarnessWindow() {}

    public static long handle() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().getWindow().handle();
        //?} else {
        /*return Minecraft.getInstance().getWindow().getWindow();
        *///?}
    }
}
