// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

//? if >=1.21.6 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
//? if >=26.4 {
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.TextureHandle;
//?} else {
/*import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
*///?}
//? if >=26.1 {
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
//?} else {
/*import net.minecraft.client.gui.render.state.GuiElementRenderState;
*///?}
//? if >=26.3 && <26.4 {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
*///?} elif <26.3 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}

/** The rectangles of one draw. The game draws them after the frame, and the same again in the next one. */
final class Quads implements GuiElementRenderState {
    private final TextureSetup texture;
    /** When the texture is the picture of the game. Otherwise null. */
    private final Behind behind;
    private final float[] at;
    private final int[] argb;
    private final int count;
    private final float unit;
    private final ScreenRectangle bounds;

    //? if >=26.4 {
    static TextureSetup setup(TextureHandle from) {
        return TextureSetup.singleTexture(from.textureView(), from.sampler());
    }
    //?} else {
    /*static TextureSetup setup(AbstractTexture from) {
        //? if >=1.21.11 {
        return TextureSetup.singleTexture(from.getTextureView(), from.getSampler());
        //?} else {
        /^return TextureSetup.singleTexture(from.getTextureView());
        ^///?}
    }
    *///?}

    Quads(TextureSetup texture, Behind behind, float[] at, int[] argb, int count, float unit, int guiWidth, int guiHeight) {
        this.texture = texture;
        this.behind = behind;
        this.at = at;
        this.argb = argb;
        this.count = count;
        this.unit = unit;
        // All of the screen, so that the game keeps the order of the draws.
        this.bounds = new ScreenRectangle(0, 0, guiWidth, guiHeight);
    }

    /** The numbers behind an array never change, so it is enough to know which one it is. */
    boolean isOf(TextureSetup setup, float[] places, int quads, float gui, int guiWidth, int guiHeight) {
        return at == places && count == quads && unit == gui && bounds.width() == guiWidth && bounds.height() == guiHeight
            && texture.equals(setup);
    }

    //? if >=26.4 {
    @Override public GuiPipeline pipeline() { return GuiPipeline.TEXTURED; }
    //?} else {
    /*@Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }
    *///?}
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRectangle scissorArea() { return null; }
    @Override public ScreenRectangle bounds() { return bounds; }

    //? if >=1.21.9 {
    @Override
    public void buildVertices(VertexConsumer buffer) {
        draw(buffer, 0);
    }
    //?} else {
    /*@Override
    public void buildVertices(VertexConsumer buffer, float z) {
        draw(buffer, z);
    }
    *///?}

    /** The game calls this after it has drawn all that is behind the menu, and before it draws the menu. */
    private void draw(VertexConsumer buffer, float z) {
        if (behind != null) behind.draw();
        GameSurface.corners(buffer, at, argb, count, unit, z, behind != null);
    }
}
//?}
