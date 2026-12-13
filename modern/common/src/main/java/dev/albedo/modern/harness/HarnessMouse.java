package dev.albedo.modern.harness;

//? if >=1.17
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.albedo.modern.mixin.MouseHandlerInvoker;
import net.minecraft.client.Minecraft;

/** Development-only: mouse input for the test harness through the game's own path to the screen. */
public final class HarnessMouse {
    //? if >=1.17 {
    private static final int LEFT_BUTTON = InputConstants.MOUSE_BUTTON_LEFT;
    //?} else {
    /*private static final int LEFT_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
    *///?}

    private HarnessMouse() {}

    /** Calls the window callbacks of the mouse handler for a move to a GUI pixel and a press or release of the left button. */
    public static void leftButton(int guiX, int guiY, boolean down) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        MouseHandlerInvoker mouse = (MouseHandlerInvoker) mc.mouseHandler;
        // The center of the GUI pixel, in window pixels, which the handler scales back to GUI pixels.
        double x = (guiX + 0.5) * window.getScreenWidth() / window.getGuiScaledWidth();
        double y = (guiY + 0.5) * window.getScreenHeight() / window.getGuiScaledHeight();
        int action = down ? HarnessKeyboard.PRESS : HarnessKeyboard.RELEASE;
        long handle = HarnessWindow.handle();
        //? if >=26.3 {
        mouse.albedo$onMove(handle, x, y, 0, 0);
        //?} else {
        /*mouse.albedo$onMove(handle, x, y);
        *///?}
        //? if >=1.21.9 {
        mouse.albedo$onButton(handle, new net.minecraft.client.input.MouseButtonInfo(LEFT_BUTTON, 0), action);
        //?} else {
        /*mouse.albedo$onPress(handle, LEFT_BUTTON, action, 0);
        *///?}
    }
}
