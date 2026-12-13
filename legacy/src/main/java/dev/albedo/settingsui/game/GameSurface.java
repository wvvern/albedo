// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.port.Surface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Draws the menu. The picture does not depend on the version, only the calls do. */
public final class GameSurface implements Surface {
    private static final int NUMBERS = 8;
    /** For tests: the part of the window that the menu gets, in GUI units. 0: all of it. */
    public static int width, height;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final Map<String, DynamicTexture> textures = new HashMap<>();
    private final Map<String, int[]> sizes = new HashMap<>();
    private int scale = 1;

    public GameSurface now() {
        scale = new ScaledResolution(mc).getScaleFactor();
        return this;
    }

    @Override public int width() { return width == 0 ? mc.displayWidth : width * scale(); }
    @Override public int height() { return height == 0 ? mc.displayHeight : height * scale(); }
    @Override public int scale() { return scale; }

    public float mouseX() { return (float) Mouse.getX() / scale; }
    public float mouseY() { return (float) (mc.displayHeight - 1 - Mouse.getY()) / scale; }

    @Override
    public void upload(String name, int width, int height, int[] argb) {
        DynamicTexture texture = textures.get(name);
        int[] size = sizes.get(name);
        if (texture == null || size[0] != width || size[1] != height) {
            if (texture != null) texture.deleteGlTexture();
            texture = new DynamicTexture(width, height);
            textures.put(name, texture);
            sizes.put(name, new int[] {width, height});
        }
        System.arraycopy(argb, 0, texture.getTextureData(), 0, argb.length);
        texture.updateDynamicTexture();
    }

    @Override
    public void free(String name) {
        sizes.remove(name);
        textures.remove(name).deleteGlTexture();
    }

    @Override
    public void quads(String texture, float[] at, int[] argb, int count) {
        float unit = 1f / scale;
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        // The alpha test throws away what is less than a tenth opaque.
        GlStateManager.disableAlpha();
        GlStateManager.bindTexture(textures.get(texture).getGlTextureId());
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < count; i++) {
            int o = i * NUMBERS, color = argb[i];
            float x0 = at[o] * unit, y0 = at[o + 1] * unit, x1 = at[o + 2] * unit, y1 = at[o + 3] * unit;
            GL11.glColor4ub((byte) (color >> 16), (byte) (color >> 8), (byte) color, (byte) (color >>> 24));
            GL11.glTexCoord2f(at[o + 4], at[o + 5]);
            GL11.glVertex2f(x0, y0);
            GL11.glTexCoord2f(at[o + 4], at[o + 7]);
            GL11.glVertex2f(x0, y1);
            GL11.glTexCoord2f(at[o + 6], at[o + 7]);
            GL11.glVertex2f(x1, y1);
            GL11.glTexCoord2f(at[o + 6], at[o + 5]);
            GL11.glVertex2f(x1, y0);
        }
        GL11.glEnd();
        // The game remembers the last color and does not know of these.
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableAlpha();
    }

    @Override
    public void text(String text, boolean unifont, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom) {
        float unit = 1f / scale, font = size * unit;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, mc.displayHeight - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
        GlStateManager.enableBlend();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x * unit, y * unit, 0);
        GlStateManager.scale(font, font, 1);
        as(unifont, () -> Version.font().drawString(text, 0, 0, argb, shadow));
        GlStateManager.popMatrix();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public int textWidth(String text, boolean unifont) {
        return as(unifont, () -> Version.font().getStringWidth(text));
    }

    private int as(boolean unifont, Supplier<Integer> call) {
        FontRenderer font = Version.font();
        boolean unicode = font.getUnicodeFlag(), bidi = font.getBidiFlag();
        font.setUnicodeFlag(unicode || unifont);
        font.setBidiFlag(bidi || unifont);
        try {
            return call.get();
        } finally {
            font.setUnicodeFlag(unicode);
            font.setBidiFlag(bidi);
        }
    }
}
