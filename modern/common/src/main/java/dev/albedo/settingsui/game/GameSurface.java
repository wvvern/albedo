// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
*///?}
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.albedo.settingsui.internal.port.Surface;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/^import net.minecraft.resources.ResourceLocation;
^///?}
*///?}

import java.util.HashMap;
import java.util.Map;

/** Draws the menu. The picture does not depend on the version, only the calls do. */
public final class GameSurface implements Surface {
    private static final int NUMBERS = 8;
    /** For tests: the part of the window that the menu gets, in real pixels. 0: all of it. */
    public static int width, height;
    //? if >=1.21 && <1.21.2 {
    /*private static final VertexFormat FORMAT = VertexFormat.builder().add("Position", com.mojang.blaze3d.vertex.VertexFormatElement.POSITION)
        .add("Color", com.mojang.blaze3d.vertex.VertexFormatElement.COLOR).add("UV0", com.mojang.blaze3d.vertex.VertexFormatElement.UV0).build();
    *///?} elif <1.21 {
    /*private static final VertexFormat FORMAT = DefaultVertexFormat.POSITION_COLOR_TEX;
    *///?}

    // Own textures for each mod, because each brings its own copy of this class.
    private final String namespace;
    private final Minecraft mc = Minecraft.getInstance();
    //? if >=26.4 {
    private final Map<String, TextureResources> textures = new HashMap<>();
    //?} else {
    /*private final Map<String, DynamicTexture> textures = new HashMap<>();
    *///?}
    private final Behind behind;
    //? if >=1.21.6 {
    /** What the last frame drew, which most often is the same again. */
    private final java.util.List<Quads> drawn = new java.util.ArrayList<>();
    private int next;
    //?}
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
        behind = new Behind(namespace);
    }

    //? if >=26.1 {
    public GameSurface on(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
    //?} elif >=1.20 {
    /*public GameSurface on(net.minecraft.client.gui.GuiGraphics graphics) {
    *///?} else {
    /*public GameSurface on(com.mojang.blaze3d.vertex.PoseStack graphics) {
    *///?}
        g = graphics;
        //? if >=1.21.6
        next = 0;
        return this;
    }

    @Override public int width() { return width == 0 ? mc.getWindow().getWidth() : width; }
    @Override public int height() { return height == 0 ? mc.getWindow().getHeight() : height; }
    @Override public int scale() { return (int) mc.getWindow().getGuiScale(); }

    // The mouse in GUI units, with the part that the game's own whole numbers lose.
    public float mouseX() {
        Window window = mc.getWindow();
        //? if >=26.4 {
        return (float) (mc.mouseHandler.getScaledXPos(window) * window.getWidth() / (window.getGuiScaledWidth() * (double) scale()));
        //?} else {
        /*return (float) (mc.mouseHandler.xpos() * window.getWidth() / window.getScreenWidth() / scale());
        *///?}
    }

    public float mouseY() {
        Window window = mc.getWindow();
        //? if >=26.4 {
        return (float) (mc.mouseHandler.getScaledYPos(window) * window.getHeight() / (window.getGuiScaledHeight() * (double) scale()));
        //?} else {
        /*return (float) (mc.mouseHandler.ypos() * window.getHeight() / window.getScreenHeight() / scale());
        *///?}
    }

    @Override
    public void upload(String texture, int width, int height, int[] argb, int left, int top, int right, int bottom) {
        //? if >=26.4 {
        TextureResources known = textures.get(texture);
        if (known == null || known.texture().getWidth(0) != width || known.texture().getHeight(0) != height) known = make(texture, width, height);
        //?} else {
        /*DynamicTexture known = textures.get(texture);
        if (known == null || known.getPixels().getWidth() != width || known.getPixels().getHeight() != height) known = make(texture, width, height);
        *///?}
        int w = right - left, h = bottom - top;
        try (NativeImage part = new NativeImage(w, h, false)) {
            for (int i = 0; i < w * h; i++) {
                int color = argb[(top + i / w) * width + left + i % w];
                //? if >=1.21.2 {
                part.setPixel(i % w, i / w, color);
                //?} else {
                /*part.setPixelRGBA(i % w, i / w, color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16);
                *///?}
            }
            //? if >=26.4 {
            part.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), known.texture(), 0, 0, left, top);
            //?} elif >=26.2 {
            /*RenderSystem.getDevice().createCommandEncoder().writeToTexture(known.getTexture(), part, 0, 0, left, top);
            *///?} elif >=1.21.6 {
            /*RenderSystem.getDevice().createCommandEncoder().writeToTexture(known.getTexture(), part, 0, 0, left, top, w, h, 0, 0);
            *///?} elif >=1.21.5 {
            /*RenderSystem.getDevice().createCommandEncoder().writeToTexture(known.getTexture(), part, 0, left, top, w, h, 0, 0);
            *///?} else {
            /*known.bind();
            part.upload(0, left, top, false);
            *///?}
        }
    }

    //? if >=26.4 {
    private TextureResources make(String texture, int width, int height) {
        TextureResources made;
        try (NativeImage image = new NativeImage(width, height, true)) {
            made = TextureResources.from2dImage(() -> namespace + " " + texture, image,
                RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.NEAREST));
        }
        TextureResources previous = textures.put(texture, made);
        if (previous != null) previous.close();
        return made;
    }
    //?} else {
    /*private DynamicTexture make(String texture, int width, int height) {
        NativeImage image = new NativeImage(width, height, true);
        //? if >=1.21.5 {
        DynamicTexture made = new DynamicTexture(() -> namespace + " " + texture, image);
        //?} else {
        /^DynamicTexture made = new DynamicTexture(image);
        ^///?}
        textures.put(texture, made);
        // This also closes the one that had the name.
        mc.getTextureManager().register(id(texture), made);
        return made;
    }
    *///?}

    @Override
    public boolean blur(float deviation, boolean isSharp) {
        if (!behind.prepare(width(), height(), deviation, isSharp)) return false;
        //? if <1.21.6 {
        /*// Here the game has drawn all that is behind the menu, and later versions do it after this.
        behind.draw();
        show(GAME);
        show(SHARP);
        *///?}
        return true;
    }

    //? if <1.21.6 {
    /*private void show(String name) {
        net.minecraft.client.renderer.texture.AbstractTexture texture = behind.newTexture(name);
        if (texture != null) mc.getTextureManager().register(id(name), texture);
    }
    *///?}

    private static boolean isOfGame(String texture) { return texture.equals(GAME) || texture.equals(SHARP); }

    @Override
    public void free(String texture) {
        if (texture.equals(GAME)) {
            //? if <1.21.6 {
            /*mc.getTextureManager().release(id(GAME));
            mc.getTextureManager().release(id(SHARP));
            *///?}
            behind.free();
            return;
        }
        //? if >=26.4 {
        TextureResources known = textures.remove(texture);
        if (known != null) known.close();
        //?} else {
        /*DynamicTexture known = textures.remove(texture);
        mc.getTextureManager().release(id(texture));
        // Older versions only free it on the graphics card.
        //? if <1.20
        /^known.close();^/
        *///?}
    }

    @Override
    public void quads(String texture, float[] at, int[] argb, int count) {
        float unit = 1f / scale();
        //? if <1.21.6 {
        /*// The pictures of the game begin at the bottom.
        boolean isUpsideDown = isOfGame(texture);
        *///?}
        //? if >=1.21.6 {
        Behind game = isOfGame(texture) ? behind : null;
        net.minecraft.client.gui.render.TextureSetup setup = game != null ? game.texture(texture) : Quads.setup(textures.get(texture));
        Quads known = next < drawn.size() ? drawn.get(next) : null, quads = known;
        if (known == null || !known.isOf(setup, at, count, unit, g.guiWidth(), g.guiHeight())) {
            quads = new Quads(setup, game, at, argb, count, unit, g.guiWidth(), g.guiHeight());
            while (drawn.size() > next) drawn.remove(drawn.size() - 1);
            drawn.add(quads);
        }
        next++;
        //? if >=26.1 {
        stateOf(g).addGuiElement(quads);
        //?} else {
        /*stateOf(g).submitGuiElement(quads);
        *///?}
        //?} elif >=1.21.2 {
        /*g.drawSpecial(source -> corners(source.getBuffer(net.minecraft.client.renderer.RenderType.guiTextured(id(texture))), at, argb, count,
            unit, 0, isUpsideDown));
        *///?} elif >=1.17 {
        /*//? if >=1.20
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, id(texture));
        // Avoid the default cutout shader which discards low-alpha shadow fragments.
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getRendertypeEyesShader);
        float fog = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        //? if >=1.21 {
        com.mojang.blaze3d.vertex.BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, FORMAT);
        corners(buffer, at, argb, count, unit, 0, isUpsideDown);
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.buildOrThrow());
        //?} else {
        /^Tesselator.getInstance().getBuilder().begin(VertexFormat.Mode.QUADS, FORMAT);
        corners(Tesselator.getInstance().getBuilder(), at, argb, count, unit, 0, isUpsideDown);
        Tesselator.getInstance().end();
        ^///?}
        RenderSystem.setShaderFogStart(fog);
        *///?} else {
        /*mc.getTextureManager().bind(id(texture));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // The alpha test throws away what is less than a tenth opaque.
        RenderSystem.disableAlphaTest();
        Tesselator.getInstance().getBuilder().begin(org.lwjgl.opengl.GL11.GL_QUADS, FORMAT);
        corners(Tesselator.getInstance().getBuilder(), at, argb, count, unit, 0, isUpsideDown);
        Tesselator.getInstance().end();
        RenderSystem.enableAlphaTest();
        *///?}
    }

    //? if >=26.1 {
    private static java.util.function.Function<net.minecraft.client.gui.GuiGraphicsExtractor,
        net.minecraft.client.renderer.state.gui.GuiRenderState> renderState;

    public static void renderState(java.util.function.Function<net.minecraft.client.gui.GuiGraphicsExtractor,
            net.minecraft.client.renderer.state.gui.GuiRenderState> reader) {
        renderState = reader;
    }

    private static net.minecraft.client.renderer.state.gui.GuiRenderState stateOf(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        if (renderState == null) throw new IllegalStateException("GameSurface.renderState was not installed");
        return renderState.apply(graphics);
    }
    //?} elif >=1.21.6 {
    /*private static java.util.function.Function<net.minecraft.client.gui.GuiGraphics,
        net.minecraft.client.gui.render.state.GuiRenderState> renderState;

    public static void renderState(java.util.function.Function<net.minecraft.client.gui.GuiGraphics,
            net.minecraft.client.gui.render.state.GuiRenderState> reader) {
        renderState = reader;
    }

    private static net.minecraft.client.gui.render.state.GuiRenderState stateOf(net.minecraft.client.gui.GuiGraphics graphics) {
        if (renderState == null) throw new IllegalStateException("GameSurface.renderState was not installed");
        return renderState.apply(graphics);
    }
    *///?}

    static void corners(VertexConsumer buffer, float[] at, int[] argb, int count, float unit, float z, boolean isUpsideDown) {
        for (int i = 0; i < count; i++) {
            int o = i * NUMBERS, color = argb[i];
            for (int corner = 0; corner < 4; corner++) {
                int x = corner < 2 ? 0 : 2, y = corner == 0 || corner == 3 ? 1 : 3;
                float u = at[o + 4 + x], v = isUpsideDown ? 1 - at[o + 4 + y] : at[o + 4 + y];
                //? if >=1.21 {
                buffer.addVertex(at[o + x] * unit, at[o + y] * unit, z).setColor(color).setUv(u, v);
                //?} else {
                /*buffer.vertex(at[o + x] * unit, at[o + y] * unit, z).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                    .uv(u, v).endVertex();
                *///?}
            }
        }
    }

    @Override
    public void text(String text, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom) {
        int scale = scale();
        float unit = 1f / scale, font = size * unit;
        //? if >=1.21.6 {
        // Scissors here are whole GUI units of the game, so they would also cut what ends at the edge.
        boolean isInside = x >= left && y >= top && y + 9 * size <= bottom && x + textWidth(text) * size <= right;
        if (!isInside) g.enableScissor((left + scale - 1) / scale, (top + scale - 1) / scale, right / scale, bottom / scale);
        g.pose().pushMatrix();
        g.pose().translate(x * unit, y * unit);
        g.pose().scale(font, font);
        //? if >=26.1 {
        g.text(mc.font, text, 0, 0, argb, shadow);
        //?} else {
        /*g.drawString(mc.font, text, 0, 0, argb, shadow);
        *///?}
        g.pose().popMatrix();
        if (!isInside) g.disableScissor();
        //?} else {
        /*RenderSystem.enableScissor(left, mc.getWindow().getHeight() - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
        //? if >=1.20 {
        g.pose().pushPose();
        g.pose().translate(x * unit, y * unit, 0);
        g.pose().scale(font, font, 1);
        g.drawString(mc.font, text, 0, 0, argb, shadow);
        g.pose().popPose();
        g.flush();
        //?} else {
        /^g.pushPose();
        g.translate(x * unit, y * unit, 0);
        g.scale(font, font, 1);
        if (shadow) mc.font.drawShadow(g, text, 0, 0, argb);
        else mc.font.draw(g, text, 0, 0, argb);
        g.popPose();
        ^///?}
        RenderSystem.disableScissor();
        *///?}
    }

    @Override public int textWidth(String text) { return mc.font.width(text); }

    //? if <26.4 {
    /*//? if >=1.21.11 {
    private Identifier id(String texture) {
        return Identifier.fromNamespaceAndPath(namespace, "settingsui/" + texture);
    }
    //?} elif >=1.21 {
    /^private ResourceLocation id(String texture) {
        return ResourceLocation.fromNamespaceAndPath(namespace, "settingsui/" + texture);
    }
    ^///?} else {
    /^private ResourceLocation id(String texture) {
        return new ResourceLocation(namespace, "settingsui/" + texture);
    }
    ^///?}
    *///?}
}
