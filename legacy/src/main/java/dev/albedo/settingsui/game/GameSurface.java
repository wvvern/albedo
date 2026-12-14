// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.port.Surface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

/** Draws the menu. The picture does not depend on the version, only the calls do. */
public final class GameSurface implements Surface {
    private static final int NUMBERS = 8;

    private static final class Texture {
        final int id = TextureUtil.glGenTextures(), width, height;

        Texture(int width, int height) {
            this.width = width;
            this.height = height;
            TextureUtil.allocateTexture(id, width, height);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        }
    }

    /** For tests: the part of the window that the menu gets, in real pixels. 0: all of it. */
    public static int width, height;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final Map<String, Texture> textures = new HashMap<>();
    private final Behind behind = new Behind();
    private int scale = 1;

    public GameSurface now() {
        scale = new ScaledResolution(mc).getScaleFactor();
        return this;
    }

    @Override public int width() { return width == 0 ? mc.displayWidth : width; }
    @Override public int height() { return height == 0 ? mc.displayHeight : height; }
    @Override public int scale() { return scale; }

    public float mouseX() { return (float) Mouse.getX() / scale; }
    public float mouseY() { return (float) (mc.displayHeight - 1 - Mouse.getY()) / scale; }

    @Override
    public void upload(String name, int width, int height, int[] argb, int left, int top, int right, int bottom) {
        Texture texture = textures.get(name);
        if (texture == null || texture.width != width || texture.height != height) {
            if (texture != null) TextureUtil.deleteTexture(texture.id);
            texture = new Texture(width, height);
            textures.put(name, texture);
        }
        int w = right - left;
        IntBuffer pixels = BufferUtils.createIntBuffer(w * (bottom - top));
        for (int y = top; y < bottom; y++) pixels.put(argb, y * width + left, w);
        pixels.flip();
        GlStateManager.bindTexture(texture.id);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, left, top, w, bottom - top, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
    }

    @Override public boolean blur(float deviation, boolean isSharp) { return behind.draw(width(), height(), deviation, isSharp); }

    @Override
    public void free(String name) {
        if (name.equals(GAME)) behind.free();
        else TextureUtil.deleteTexture(textures.remove(name).id);
    }

    @Override
    public void quads(String texture, float[] at, int[] argb, int count) {
        float unit = 1f / scale;
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        // The alpha test throws away what is less than a tenth opaque.
        GlStateManager.disableAlpha();
        // The pictures of the game begin at the bottom.
        Framebuffer game = texture.equals(GAME) ? behind.result() : texture.equals(SHARP) ? behind.sharp() : null;
        boolean isUpsideDown = game != null;
        GlStateManager.bindTexture(isUpsideDown ? game.framebufferTexture : textures.get(texture).id);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < count; i++) {
            int o = i * NUMBERS, color = argb[i];
            float x0 = at[o] * unit, y0 = at[o + 1] * unit, x1 = at[o + 2] * unit, y1 = at[o + 3] * unit;
            float v0 = isUpsideDown ? 1 - at[o + 5] : at[o + 5], v1 = isUpsideDown ? 1 - at[o + 7] : at[o + 7];
            GL11.glColor4ub((byte) (color >> 16), (byte) (color >> 8), (byte) color, (byte) (color >>> 24));
            GL11.glTexCoord2f(at[o + 4], v0);
            GL11.glVertex2f(x0, y0);
            GL11.glTexCoord2f(at[o + 4], v1);
            GL11.glVertex2f(x0, y1);
            GL11.glTexCoord2f(at[o + 6], v1);
            GL11.glVertex2f(x1, y1);
            GL11.glTexCoord2f(at[o + 6], v0);
            GL11.glVertex2f(x1, y0);
        }
        GL11.glEnd();
        // The game remembers the last color and does not know of these.
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableAlpha();
    }

    @Override
    public void text(String text, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom) {
        float unit = 1f / scale, font = size * unit;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, mc.displayHeight - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
        GlStateManager.enableBlend();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x * unit, y * unit, 0);
        GlStateManager.scale(font, font, 1);
        Version.font().drawString(text, 0, 0, argb, shadow);
        GlStateManager.popMatrix();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override public int textWidth(String text) { return Version.font().getStringWidth(text); }
}
