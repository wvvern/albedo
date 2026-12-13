// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
//? if <1.21.6 {
/*import com.mojang.blaze3d.systems.RenderSystem;
*///?}
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
*///?}
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.albedo.settingsui.internal.port.Surface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

import java.util.HashMap;
import java.util.Map;

/** Draws the menu. The picture does not depend on the version, only the calls do. */
public final class GameSurface implements Surface {
    private static final int NUMBERS = 8;
    private static final int WEAK = 26;
    /** For tests: the part of the window that the menu gets, in GUI units. 0: all of it. */
    public static int width, height;
    private static final Style UNIFONT = unifont();

    // Own textures for each mod, because each brings its own copy of this class.
    private final String namespace;
    private final Minecraft mc = Minecraft.getInstance();
    private final Map<String, DynamicTexture> textures = new HashMap<>();
    /** Where letters go now, see Game.typing. */
    float[] typing;
    //? if >=26.1 {
    private net.minecraft.client.gui.GuiGraphicsExtractor g;
    //?} elif >=1.20 {
    /*private net.minecraft.client.gui.GuiGraphics g;
    *///?} else {
    /*private com.mojang.blaze3d.vertex.PoseStack g;
    *///?}

    GameSurface(String namespace) {
        this.namespace = namespace;
    }

    //? if >=26.1 {
    public GameSurface on(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
    //?} elif >=1.20 {
    /*public GameSurface on(net.minecraft.client.gui.GuiGraphics graphics) {
    *///?} else {
    /*public GameSurface on(com.mojang.blaze3d.vertex.PoseStack graphics) {
    *///?}
        g = graphics;
        return this;
    }

    @Override public int width() { return width == 0 ? mc.getWindow().getWidth() : width * scale(); }
    @Override public int height() { return height == 0 ? mc.getWindow().getHeight() : height * scale(); }
    @Override public int scale() { return (int) mc.getWindow().getGuiScale(); }

    // The mouse in GUI units, with the part that the game's own whole numbers lose.
    public float mouseX() {
        Window window = mc.getWindow();
        return (float) (mc.mouseHandler.xpos() * window.getWidth() / window.getScreenWidth() / scale());
    }

    public float mouseY() {
        Window window = mc.getWindow();
        return (float) (mc.mouseHandler.ypos() * window.getHeight() / window.getScreenHeight() / scale());
    }

    @Override
    public void upload(String texture, int width, int height, int[] argb) {
        DynamicTexture known = textures.get(texture);
        if (known != null && (known.getPixels().getWidth() != width || known.getPixels().getHeight() != height)) known = null;
        NativeImage image = known == null ? new NativeImage(width, height, false) : known.getPixels();
        for (int i = 0; i < argb.length; i++) {
            //? if >=1.21.2 {
            image.setPixel(i % width, i / width, argb[i]);
            //?} else {
            /*image.setPixelRGBA(i % width, i / width, argb[i] & 0xFF00FF00 | argb[i] >> 16 & 0xFF | (argb[i] & 0xFF) << 16);
            *///?}
        }
        if (known != null) {
            known.upload();
            return;
        }
        //? if >=1.21.5 {
        DynamicTexture made = new DynamicTexture(() -> namespace + " " + texture, image);
        //?} else {
        /*DynamicTexture made = new DynamicTexture(image);
        *///?}
        textures.put(texture, made);
        // This also closes the one that had the name.
        mc.getTextureManager().register(id(texture), made);
    }

    @Override
    public void free(String texture) {
        DynamicTexture known = textures.remove(texture);
        mc.getTextureManager().release(id(texture));
        // Older versions only free it on the graphics card.
        //? if <1.20
        /*known.close();*/
    }

    @Override
    public void quads(String texture, float[] at, int[] argb, int count) {
        float unit = 1f / scale();
        //? if >=1.21.6 {
        Quads quads = new Quads(textures.get(texture), at, argb, count, unit, g.guiWidth(), g.guiHeight());
        //? if >=26.1 {
        stateOf(g).addGuiElement(quads);
        //?} else {
        /*stateOf(g).submitGuiElement(quads);
        *///?}
        //?} elif >=1.21.2 {
        /*g.drawSpecial(source -> corners(source.getBuffer(net.minecraft.client.renderer.RenderType.guiTextured(id(texture))), at, argb, 0, count, unit, 0, true));
        *///?} elif >=1.17 {
        /*//? if >=1.20
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, id(texture));
        for (int from = 0, to; from < count; from = to) {
            // This shader throws away what is less than a tenth opaque. That is never a letter, so the one without a texture can draw it.
            boolean weak = argb[from] >>> 24 < WEAK;
            to = from + 1;
            while (to < count && argb[to] >>> 24 < WEAK == weak) to++;
            VertexFormat format = weak ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.POSITION_TEX_COLOR;
            if (weak) RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
            else RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
            //? if >=1.21 {
            com.mojang.blaze3d.vertex.BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, format);
            corners(buffer, at, argb, from, to, unit, 0, !weak);
            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.buildOrThrow());
            //?} else {
            /^Tesselator.getInstance().getBuilder().begin(VertexFormat.Mode.QUADS, format);
            corners(Tesselator.getInstance().getBuilder(), at, argb, from, to, unit, 0, !weak);
            Tesselator.getInstance().end();
            ^///?}
        }
        *///?} else {
        /*mc.getTextureManager().bind(id(texture));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // The alpha test throws away what is less than a tenth opaque.
        RenderSystem.disableAlphaTest();
        Tesselator.getInstance().getBuilder().begin(org.lwjgl.opengl.GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        corners(Tesselator.getInstance().getBuilder(), at, argb, 0, count, unit, 0, true);
        Tesselator.getInstance().end();
        RenderSystem.enableAlphaTest();
        *///?}
    }

    //? if >=26.1 {
    private static final java.lang.reflect.Field STATE = stateOf(net.minecraft.client.gui.GuiGraphicsExtractor.class, net.minecraft.client.renderer.state.gui.GuiRenderState.class);

    private static net.minecraft.client.renderer.state.gui.GuiRenderState stateOf(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        return (net.minecraft.client.renderer.state.gui.GuiRenderState) read(graphics);
    }
    //?} elif >=1.21.6 {
    /*private static final java.lang.reflect.Field STATE = stateOf(net.minecraft.client.gui.GuiGraphics.class, net.minecraft.client.gui.render.state.GuiRenderState.class);

    private static net.minecraft.client.gui.render.state.GuiRenderState stateOf(net.minecraft.client.gui.GuiGraphics graphics) {
        return (net.minecraft.client.gui.render.state.GuiRenderState) read(graphics);
    }
    *///?}

    //? if >=1.21.6 {
    // The game has no call for many rectangles at once, so they go into its private list. Found by its type, because names differ between loaders.
    private static java.lang.reflect.Field stateOf(Class<?> graphics, Class<?> state) {
        for (java.lang.reflect.Field field : graphics.getDeclaredFields()) {
            if (field.getType() != state) continue;
            field.setAccessible(true);
            return field;
        }
        throw new IllegalStateException("no " + state + " in " + graphics);
    }

    private static Object read(Object graphics) {
        try {
            return STATE.get(graphics);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
    //?}

    static void corners(VertexConsumer buffer, float[] at, int[] argb, int from, int to, float unit, float z, boolean textured) {
        for (int i = from; i < to; i++) {
            int o = i * NUMBERS;
            for (int corner = 0; corner < 4; corner++) {
                int x = corner < 2 ? 0 : 2, y = corner == 0 || corner == 3 ? 1 : 3;
                //? if >=1.21 {
                buffer.addVertex(at[o + x] * unit, at[o + y] * unit, z);
                if (textured) buffer.setUv(at[o + 4 + x], at[o + 4 + y]);
                buffer.setColor(argb[i]);
                //?} else {
                /*buffer.vertex(at[o + x] * unit, at[o + y] * unit, z);
                if (textured) buffer.uv(at[o + 4 + x], at[o + 4 + y]);
                buffer.color(argb[i] >> 16 & 255, argb[i] >> 8 & 255, argb[i] & 255, argb[i] >>> 24).endVertex();
                *///?}
            }
        }
    }

    @Override
    public void text(String text, boolean unifont, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom) {
        int scale = scale();
        float unit = 1f / scale, font = size * unit;
        //? if >=1.21.6 {
        // Scissors here are whole GUI units of the game, so they would also cut what ends at the edge.
        boolean isInside = x >= left && y >= top && y + 9 * size <= bottom && x + textWidth(text, unifont) * size <= right;
        if (!isInside) g.enableScissor((left + scale - 1) / scale, (top + scale - 1) / scale, right / scale, bottom / scale);
        g.pose().pushMatrix();
        g.pose().translate(x * unit, y * unit);
        g.pose().scale(font, font);
        //? if >=26.1 {
        g.text(mc.font, component(text, unifont), 0, 0, argb, shadow);
        //?} else {
        /*g.drawString(mc.font, component(text, unifont), 0, 0, argb, shadow);
        *///?}
        g.pose().popMatrix();
        if (!isInside) g.disableScissor();
        //?} else {
        /*RenderSystem.enableScissor(left, mc.getWindow().getHeight() - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
        //? if >=1.20 {
        g.pose().pushPose();
        g.pose().translate(x * unit, y * unit, 0);
        g.pose().scale(font, font, 1);
        g.drawString(mc.font, component(text, unifont), 0, 0, argb, shadow);
        g.pose().popPose();
        g.flush();
        //?} else {
        /^g.pushPose();
        g.translate(x * unit, y * unit, 0);
        g.scale(font, font, 1);
        if (shadow) mc.font.drawShadow(g, component(text, unifont), 0, 0, argb);
        else mc.font.draw(g, component(text, unifont), 0, 0, argb);
        g.popPose();
        ^///?}
        RenderSystem.disableScissor();
        *///?}
    }

    @Override
    public int textWidth(String text, boolean unifont) {
        return unifont ? mc.font.width(component(text, true)) : mc.font.width(text);
    }

    static Component component(String text, boolean unifont) {
        //? if >=1.19 {
        return Component.literal(text).withStyle(unifont ? UNIFONT : Style.EMPTY);
        //?} else {
        /*return new net.minecraft.network.chat.TextComponent(text).withStyle(unifont ? UNIFONT : Style.EMPTY);
        *///?}
    }

    //? if >=1.21.11 {
    private Identifier id(String texture) {
        return Identifier.fromNamespaceAndPath(namespace, "settingsui/" + texture);
    }
    //?} elif >=1.21 {
    /*private ResourceLocation id(String texture) {
        return ResourceLocation.fromNamespaceAndPath(namespace, "settingsui/" + texture);
    }
    *///?} else {
    /*private ResourceLocation id(String texture) {
        return new ResourceLocation(namespace, "settingsui/" + texture);
    }
    *///?}

    private static Style unifont() {
        //? if >=1.21.11 {
        return Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(Identifier.withDefaultNamespace("uniform")));
        //?} elif >=1.21.9 {
        /*return Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(ResourceLocation.withDefaultNamespace("uniform")));
        *///?} elif >=1.21 {
        /*return Style.EMPTY.withFont(ResourceLocation.withDefaultNamespace("uniform"));
        *///?} else {
        /*return Style.EMPTY.withFont(new ResourceLocation("uniform"));
        *///?}
    }
}
