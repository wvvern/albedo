package dev.albedo.legacy;

import dev.albedo.core.texture.TextureKey;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleExplosionLarge;
import net.minecraft.client.particle.ParticleFirework;
import net.minecraft.client.particle.ParticleSweepAttack;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.io.File;

public final class Game {
    public static final String ARMOR_LAYER = "renderArmorLayer";

    private Game() {}

    public static WorldClient world() {
        return Minecraft.getMinecraft().world;
    }

    static EntityPlayer player() {
        return Minecraft.getMinecraft().player;
    }

    static String prefix(Team team) {
        return ((ScorePlayerTeam) team).getPrefix();
    }

    public static FontRenderer font() {
        return Minecraft.getMinecraft().fontRenderer;
    }

    public static File gameDir() {
        return Minecraft.getMinecraft().gameDir;
    }

    public static int floor(double value) {
        return MathHelper.floor(value);
    }

    public static ResourceLocation blocksTexture() {
        return TextureMap.LOCATION_BLOCKS_TEXTURE;
    }

    public static void showMessage(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) mc.ingameGUI.setOverlayMessage(message, false);
    }

    static TextureKey particleKey(Object particle, int x, int y) {
        if (particle instanceof ParticleExplosionLarge) return LegacyBits.EXPLOSION;
        if (particle instanceof ParticleSweepAttack) return LegacyBits.SWEEP;
        if (particle instanceof ParticleFirework.Overlay) return LegacyBits.cell(4, 2); // the flash, which it draws from fixed cells
        return ((Particle) particle).getFXLayer() == 3 ? null : LegacyBits.cell(x, y);
    }

    public static void drawTriangles(float[] v) {
        BufferBuilder r = Tessellator.getInstance().getBuffer();
        r.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX);
        for (int i = 0; i < v.length; i += 5) r.pos(v[i], v[i + 1], v[i + 2]).tex(v[i + 3], v[i + 4]).endVertex();
        Tessellator.getInstance().draw();
    }

    public static void addQuad(BufferBuilder buffer, int[] vertexData) {
        buffer.addVertexData(LegacyHooks.quad(vertexData));
    }

    public static void discardMesh(Tessellator tessellator) {
        tessellator.getBuffer().finishDrawing();
        tessellator.getBuffer().reset();
    }

    public static void drawBackground(int w, int h) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.OPTIONS_BACKGROUND);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder wr = tessellator.getBuffer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        wr.pos(0, h, 0).tex(0, h / 32.0).color(64, 64, 64, 255).endVertex();
        wr.pos(w, h, 0).tex(w / 32.0, h / 32.0).color(64, 64, 64, 255).endVertex();
        wr.pos(w, 0, 0).tex(w / 32.0, 0).color(64, 64, 64, 255).endVertex();
        wr.pos(0, 0, 0).tex(0, 0).color(64, 64, 64, 255).endVertex();
        tessellator.draw();
    }

    public static boolean specialFog(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null || mc.world == null) return false;
        Material material = ActiveRenderInfo.getBlockStateAtEntityViewpoint(mc.world, view, partialTicks).getMaterial();
        if (material == Material.WATER || material == Material.LAVA) return true;
        return view instanceof EntityLivingBase && ((EntityLivingBase) view).isPotionActive(MobEffects.BLINDNESS);
    }
}
