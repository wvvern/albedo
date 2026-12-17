// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.port.Blur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

final class Behind extends Blur<Framebuffer> {
    private final Minecraft mc = Minecraft.getMinecraft();
    private boolean isImpossible;

    boolean draw(int width, int height, float deviation, boolean isSharp) {
        if (isImpossible || !OpenGlHelper.isFramebufferEnabled() || !GLContext.getCapabilities().OpenGL30) {
            free();
            return false;
        }
        try {
            use(width, height, deviation);
            keep(isSharp);
            run();
            // Force opaque alpha on the blurred target regardless of main framebuffer alpha.
            GlStateManager.colorMask(false, false, false, true);
            GlStateManager.clearColor(0, 0, 0, 1);
            fill(result());
            if (sharp() != null) fill(sharp());
            GlStateManager.colorMask(true, true, true, true);
        } catch (RuntimeException | LinkageError problem) {
            isImpossible = true;
            LogManager.getLogger("settings").warn("Blur backdrop unavailable; falling back to opaque window", problem);
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
        }
        return !isImpossible;
    }

    private static void fill(Framebuffer picture) {
        OpenGlHelper.glBindFramebuffer(GL30.GL_FRAMEBUFFER, picture.framebufferObject);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
    }

    @Override
    protected Framebuffer make(int width, int height) {
        Framebuffer made = new Framebuffer(width, height, false);
        made.setFramebufferFilter(GL11.GL_LINEAR);
        return made;
    }

    @Override protected void free(Framebuffer picture) { picture.deleteFramebuffer(); }

    @Override
    protected void copy(Framebuffer from, Framebuffer to) {
        Framebuffer source = from == null ? mc.getFramebuffer() : from;
        OpenGlHelper.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.framebufferObject);
        OpenGlHelper.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.framebufferObject);
        GL30.glBlitFramebuffer(0, 0, source.framebufferWidth, source.framebufferHeight, 0, 0, to.framebufferWidth, to.framebufferHeight,
            GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }
}
