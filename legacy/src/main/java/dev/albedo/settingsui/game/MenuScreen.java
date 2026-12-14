// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.menu.Host;
import dev.albedo.settingsui.internal.port.Game;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** Gives the input of the game to the menu. */
public final class MenuScreen extends GuiScreen {
    private static final int LEFT_BUTTON = 0, RIGHT_BUTTON = 1;
    private final Game.View view;
    private final GameSurface surface;
    private final GuiScreen parent;

    /** Forge 1.8.9 makes the screen of a mod by itself, from its class, also when the menu cannot run. */
    public MenuScreen(GuiScreen parent) {
        Host host = SettingsMenu.host();
        view = host == null ? null : host.menu(() -> SettingsMenu.show(parent));
        surface = host == null ? null : ((MinecraftGame) host.game()).surface;
        this.parent = parent;
    }

    MenuScreen(Game.View view, GameSurface surface) {
        this.view = view;
        this.surface = surface;
        parent = null;
    }

    /** For tests. */
    public Game.View view() { return view; }

    @Override
    public void initGui() {
        if (view == null) SettingsMenu.show(parent);
        else Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        if (view == null) return;
        // This also drops the repeats that wait, with which the game would open the inventory.
        Keyboard.enableRepeatEvents(false);
        view.left();
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void updateScreen() { view.tick(); }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // Without a world nothing is behind the menu: the game leaves the last frame there.
        if (!Version.inWorld()) drawBackground(0);
        surface.now();
        view.draw(surface, surface.mouseX(), surface.mouseY());
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == LEFT_BUTTON) view.press(surface.mouseX(), surface.mouseY());
        else if (button == RIGHT_BUTTON) view.pressRight(surface.mouseX(), surface.mouseY());
        else view.pressOther(KeyIds.ofButton(button));
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long since) {
        if (button == LEFT_BUTTON) view.drag(surface.mouseX(), surface.mouseY());
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        if (button == LEFT_BUTTON) view.release();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) view.wheel(wheel > 0 ? -1 : 1);
    }

    /** The game acts on its own keys after the screen, such as F2 and F11, but not on one that a setting takes. */
    @Override
    public void handleKeyboardInput() throws IOException {
        if (view.takesKey() && Keyboard.getEventKeyState()) keyTyped(Keyboard.getEventCharacter(), Keyboard.getEventKey());
        else super.handleKeyboardInput();
    }

    @Override
    protected void keyTyped(char letter, int code) {
        // AltGr, which writes letters, comes as Ctrl and Alt.
        String id = KeyIds.of(code);
        // Keys wait for the next tick, so the last repeat can come when the key is up already. It is no new press.
        boolean isLate = Keyboard.isRepeatEvent() && !SettingsMenu.isDown(code);
        if (id != null && !isLate) view.key(id, isCtrlKeyDown() && !isAltKeyDown(), isShiftKeyDown());
        if (letter >= ' ') view.type(String.valueOf(letter));
    }
}
