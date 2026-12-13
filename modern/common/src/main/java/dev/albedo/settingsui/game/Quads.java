// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

//? if >=1.21.6 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
//? if >=26.1 {
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
//?} else {
/*import net.minecraft.client.gui.render.state.GuiElementRenderState;
*///?}
//? if >=26.3 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}

import java.util.Arrays;

/** The rectangles of one draw. The game draws them after the frame, so this keeps copies. */
final class Quads implements GuiElementRenderState {
    private final TextureSetup texture;
    private final float[] at;
    private final int[] argb;
    private final float unit;
    private final ScreenRectangle bounds;

    Quads(AbstractTexture from, float[] at, int[] argb, int count, float unit, int guiWidth, int guiHeight) {
        //? if >=1.21.11 {
        this.texture = TextureSetup.singleTexture(from.getTextureView(), from.getSampler());
        //?} else {
        /*this.texture = TextureSetup.singleTexture(from.getTextureView());
        *///?}
        this.at = Arrays.copyOf(at, count * 8);
        this.argb = Arrays.copyOf(argb, count);
        this.unit = unit;
        // All of the screen, so that the game keeps the order of the draws.
        this.bounds = new ScreenRectangle(0, 0, guiWidth, guiHeight);
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRectangle scissorArea() { return null; }
    @Override public ScreenRectangle bounds() { return bounds; }

    //? if >=1.21.9 {
    @Override
    public void buildVertices(VertexConsumer buffer) {
        GameSurface.corners(buffer, at, argb, 0, argb.length, unit, 0, true);
    }
    //?} else {
    /*@Override
    public void buildVertices(VertexConsumer buffer, float z) {
        GameSurface.corners(buffer, at, argb, 0, argb.length, unit, z, true);
    }
    *///?}
}
//?}
