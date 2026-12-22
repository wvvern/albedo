package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.sky.SkyDayTime;
import dev.albedo.core.sky.SkyDefer;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLight;
import dev.albedo.core.sky.SkyMesh;
import dev.albedo.core.sky.SkyTurn;
import dev.albedo.legacy.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

public final class LegacySky {
    private static final float RADIUS = 100f;
    private static final SkyDayTime DAY_TIME = new SkyDayTime();
    private static DynamicTexture texture;
    private static long uploaded = -1;
    private static int sphere;
    private static final FloatBuffer TURN = BufferUtils.createFloatBuffer(16);
    private static final class Waiting {
        final SkyTurn turn;
        final LegacySharpSky.Prepared sharp;
        final float brightness;

        Waiting(SkyTurn turn, LegacySharpSky.Prepared sharp, float brightness) {
            this.turn = turn;
            this.sharp = sharp;
            this.brightness = brightness;
        }
    }

    private static final SkyDefer<Waiting> DEFER = new SkyDefer<Waiting>();
    private static boolean fogHidesSky;

    private LegacySky() {}

    public static void frameStart(float partialTicks) {
        DEFER.frameStart();
        fogHidesSky = Game.specialFog(partialTicks);
        LegacySkyScale.frameStart();
        LegacySharpSky.releaseIfInactive(OptiFine.shaders() ? null : Albedo.skyImage());
    }

    public static SkyImage image() {
        SkyImage img = Albedo.skyImage();
        return img == null || fogHidesSky || !LegacySkyPatch.hooked() || !OptiFine.drawsSky() || OptiFine.isShadowPass() ? null : img;
    }

    public static boolean active() {
        return image() != null;
    }

    public static boolean hidesStars() {
        SkyImage img = image();
        return img != null && img.design().celestial() == SkyDesign.Celestial.HIDE;
    }

    static float brightness(SkyImage img) {
        World world = Game.world();
        if (world == null) return 1f;
        return SkyLight.of(img.design(), world.getWorldTime(), world.getRainStrength(1f), world.getThunderStrength(1f));
    }

    static float[] fogRgb() {
        SkyImage img = image();
        Entity view = Minecraft.getMinecraft().getRenderViewEntity();
        World world = Game.world();
        if (img == null || view == null || world == null || !world.provider.isSurfaceWorld()) return null;
        return img.fogRgb(turn(img), view.rotationYaw, brightness(img));
    }

    static void tick() {
        World world = Game.world();
        if (world != null) DAY_TIME.tick(world.getWorldTime());
    }

    private static SkyTurn turn(SkyImage img) {
        Minecraft mc = Minecraft.getMinecraft();
        float partialTick = ((MinecraftAccessor) mc).albedo$timer().renderPartialTicks;
        return SkyTurn.at(img.design().turning(), Game.world() == null ? 0 : DAY_TIME.at(partialTick));
    }

    private static boolean draw() {
        SkyImage img = image();
        if (img == null) return false;
        ensureSphere();
        float k = brightness(img);
        SkyTurn turn = turn(img);
        LegacySharpSky.Prepared sharp = LegacySharpSky.prepare(img, turn);
        if (sharp != null) {
            drawBlack();
            Waiting waiting = new Waiting(turn, sharp, k);
            if (!DEFER.defer(waiting)) drawSharp(waiting, false);
            return true;
        }
        int baked8k = LegacySharpSky.bakeStep(img);
        int texId = baked8k != 0 ? baked8k : ensureTexture(img);
        GlStateManager.pushMatrix();
        turnMatrix(turn);
        GlStateManager.enableTexture2D();
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        GlStateManager.color(k, k, k, 1f);
        GlStateManager.bindTexture(texId);
        GlStateManager.callList(sphere);
        GlStateManager.enableCull();
        GlStateManager.enableFog();
        GlStateManager.disableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
        return true;
    }

    private static void turnMatrix(SkyTurn turn) {
        if (turn.still()) return;
        TURN.clear();
        TURN.put(turn.matrix()).flip();
        GL11.glMultMatrix(TURN);
    }

    private static void drawBlack() {
        GlStateManager.disableTexture2D();
        GlStateManager.disableFog();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(false);
        GlStateManager.color(0f, 0f, 0f, 1f);
        // The game never changes the depth range, so the sphere gets the far depth here and the range goes back to the full range after it.
        GL11.glDepthRange(1.0, 1.0);
        GlStateManager.callList(sphere);
        GL11.glDepthRange(0.0, 1.0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableCull();
        GlStateManager.enableFog();
    }

    private static void drawSharp(Waiting sky, boolean afterSolid) {
        GlStateManager.pushMatrix();
        turnMatrix(sky.turn);
        if (!afterSolid || !LegacySkyScale.draw(sky.sharp, sphere, sky.brightness)) {
            LegacySharpSky.draw(sky.sharp, sphere, sky.brightness);
        }
        GlStateManager.popMatrix();
    }

    public static void afterSolid() {
        if (OptiFine.isShadowPass()) return;
        DevMode.hookRan(LegacyHooks.AFTER_SOLID);
        drawWaiting();
    }

    public static boolean beforeClouds() {
        if (OptiFine.isShadowPass()) return Albedo.currentPolicy().cloudsHidden();
        DevMode.hookRan(LegacyHooks.BEFORE_CLOUDS);
        if (Albedo.currentPolicy().cloudsHidden()) return true;
        drawWaiting();
        return false;
    }

    private static void drawWaiting() {
        Waiting waiting = DEFER.take();
        if (waiting == null) return;
        drawSharp(waiting, true);
        GlStateManager.depthMask(true);
        // The sky shader left its term texture on the unit of the block textures.
        Minecraft.getMinecraft().getTextureManager().bindTexture(Game.blocksTexture());
    }

    private static int ensureTexture(SkyImage img) {
        if (texture == null || texture.getTextureData().length != img.argb().length) {
            if (texture != null) texture.deleteGlTexture();
            texture = new DynamicTexture(img.width(), img.height());
            uploaded = -1;
        }
        if (uploaded != img.bakedSerial()) {
            System.arraycopy(img.argb(), 0, texture.getTextureData(), 0, img.argb().length);
            texture.updateDynamicTexture();
            // The upload sets nearest filtering and repeat in both directions.
            GlStateManager.bindTexture(texture.getGlTextureId());
            LegacyGl.setSkyTextureParams(false);
            uploaded = img.bakedSerial();
        }
        return texture.getGlTextureId();
    }

    private static void ensureSphere() {
        if (sphere != 0) return;
        sphere = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(sphere, GL11.GL_COMPILE);
        Game.drawTriangles(SkyMesh.sphere(RADIUS));
        GL11.glEndList();
    }

    public static void drawSky(VertexBuffer buffer, int mode) {
        // The custom sky draws from client memory, which GL refuses while the vanilla sky buffer is bound.
        buffer.unbindBuffer();
        boolean drawn = draw();
        buffer.bindBuffer();
        if (!drawn) buffer.drawArrays(mode);
    }

    public static void drawSky(int list) {
        if (!draw()) GlStateManager.callList(list);
    }

    public static void drawStars(VertexBuffer buffer, int mode) {
        if (!hidesStars()) buffer.drawArrays(mode);
    }

    public static void drawStars(int list) {
        if (!hidesStars()) GlStateManager.callList(list);
    }

    public static void drawDark(VertexBuffer buffer, int mode) {
        if (!active()) buffer.drawArrays(mode);
    }

    public static void drawDark(int list) {
        if (!active()) GlStateManager.callList(list);
    }

    public static void drawMesh(Tessellator tessellator) {
        if (!active()) {
            tessellator.draw();
            return;
        }
        Game.discardMesh(tessellator);
    }

    public static boolean customSkyLayers(boolean layers) {
        return layers && !active();
    }
}
