// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import com.mojang.blaze3d.platform.InputConstants;
import dev.albedo.settingsui.internal.meet.Family;
import dev.albedo.settingsui.internal.port.Game;
import net.minecraft.client.gui.screens.Screen;

public final class MenuScreen extends Screen {
    //? if >=1.17 {
    private static final int LEFT_BUTTON = InputConstants.MOUSE_BUTTON_LEFT, RIGHT_BUTTON = InputConstants.MOUSE_BUTTON_RIGHT;
    //?} else {
    /*private static final int LEFT_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT, RIGHT_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    *///?}

    private final Game.View view;
    private final GameSurface surface;
    //? if >=26.1
    private net.minecraft.client.input.PreeditEvent composed;

    MenuScreen(Game.View view, GameSurface surface) {
        //? if >=1.19 {
        super(net.minecraft.network.chat.Component.literal(Family.KEY));
        //?} else {
        /*super(new net.minecraft.network.chat.TextComponent(Family.KEY));
        *///?}
        this.view = view;
        this.surface = surface;
    }

    /** For tests. */
    public Game.View view() { return view; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() { view.tick(); }

    @Override
    public void removed() {
        view.left();
        super.removed();
    }

    //? if >=26.1 {
    private void drawState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        view.draw(surface.on(g), surface.mouseX(), surface.mouseY());
        float[] field = surface.typing;
        if (composed == null || field == null) return;
        var overlay = new net.minecraft.client.gui.components.IMEPreeditOverlay(composed, font, (int) (field[3] - field[1]));
        overlay.updateInputPosition((int) field[0], (int) field[1]);
        g.setPreeditOverlay(overlay);
    }

    /** What an input method, such as that for Chinese, has composed so far. Null: nothing. */
    @Override
    public boolean preeditUpdated(net.minecraft.client.input.PreeditEvent event) {
        composed = event;
        return true;
    }
    //?}

    //? if >=26.4 {
    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) { drawState(g); }

    /** The world stays sharp behind the menu. Without one, the game has a picture for it. */
    @Override
    public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
    }
    //?} elif >=26.1 {
    /*@Override
    public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) { drawState(g); }

    /^* The world stays sharp behind the menu. Without one, the game has a picture for it. ^/
    @Override
    public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) super.extractBackground(g, mouseX, mouseY, partialTick);
    }
    *///?} elif >=1.21.6 {
    /*@Override
    public void render(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        view.draw(surface.on(g), surface.mouseX(), surface.mouseY());
    }

    /^* The world stays sharp behind the menu. Without one, the game has a picture for it. ^/
    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) super.renderBackground(g, mouseX, mouseY, partialTick);
    }
    *///?} elif >=1.20.2 {
    /*@Override
    public void render(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) renderBackground(g, mouseX, mouseY, partialTick);
        view.draw(surface.on(g), surface.mouseX(), surface.mouseY());
    }
    *///?} elif >=1.20 {
    /*@Override
    public void render(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) renderBackground(g);
        view.draw(surface.on(g), surface.mouseX(), surface.mouseY());
    }
    *///?} else {
    /*@Override
    public void render(com.mojang.blaze3d.vertex.PoseStack g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) renderBackground(g);
        view.draw(surface.on(g), surface.mouseX(), surface.mouseY());
    }
    *///?}

    private boolean scroll(double by) {
        view.wheel((float) -by);
        return true;
    }

    /** Alt: AltGr, which writes letters, comes as Ctrl and Alt. F2 and F11 never get here: the game takes them before a screen. */
    private boolean key(InputConstants.Key key, boolean ctrl, boolean shift, boolean alt) {
        view.key(key.getName(), ctrl && !alt, shift);
        return true;
    }

    private boolean type(String text) {
        view.type(text);
        return true;
    }

    private boolean press(double x, double y, int button) {
        if (button == LEFT_BUTTON) view.press((float) x, (float) y);
        else if (button == RIGHT_BUTTON) view.pressRight((float) x, (float) y);
        else view.pressOther(InputConstants.Type.MOUSE.getOrCreate(button).getName());
        return true;
    }

    private boolean drag(double x, double y, int button) {
        if (button == LEFT_BUTTON) view.drag((float) x, (float) y);
        return true;
    }

    private boolean release(int button) {
        if (button == LEFT_BUTTON) view.release();
        return true;
    }

    //? if >=1.20.2 {
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) { return scroll(vertical); }
    //?} else {
    /*@Override public boolean mouseScrolled(double x, double y, double vertical) { return scroll(vertical); }
    *///?}

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return press(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double byX, double byY) {
        return drag(event.x(), event.y(), event.button());
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) { return release(event.button()); }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        return key(InputConstants.getKey(event), event.hasControlDown(), event.hasShiftDown(), event.hasAltDown());
    }

    @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event) { return type(event.codepointAsString()); }
    //?} else {
    /*@Override public boolean mouseClicked(double x, double y, int button) { return press(x, y, button); }

    @Override public boolean mouseDragged(double x, double y, int button, double byX, double byY) { return drag(x, y, button); }

    @Override public boolean mouseReleased(double x, double y, int button) { return release(button); }

    @Override
    public boolean keyPressed(int code, int scanCode, int modifiers) {
        return key(InputConstants.getKey(code, scanCode), hasControlDown(), hasShiftDown(), hasAltDown());
    }

    @Override public boolean charTyped(char letter, int modifiers) { return type(String.valueOf(letter)); }
    *///?}
}
