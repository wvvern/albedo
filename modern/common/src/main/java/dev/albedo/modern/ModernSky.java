package dev.albedo.modern;

import dev.albedo.core.Albedo;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.sky.SkyDayTime;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLight;
import dev.albedo.core.sky.SkyTurn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
//? if >=1.21.6 {
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
//?}

import java.lang.reflect.Method;

public final class ModernSky {
    static final float RADIUS = 100f;
    private static final SkyDayTime DAY_TIME = new SkyDayTime();
    private static boolean replacedDisc;

    private ModernSky() {}

    static void frameStart() {
        replacedDisc = false;
        //? if gl_fixed {
        /*FixedSky.frameStart();
        *///?}
        //? if renderpearl {
        PearlSky.frameStart();
        //?} elif device_sky {
        /*PrecompiledSky.frameStart();
        *///?} elif gl_sky {
        /*GlSky.frameStart();
        *///?}
    }

    /** The custom sky of this frame, or null when no custom sky applies or a shader pack owns the sky. */
    static SkyImage image() {
        if (shaderPackInUse()) return null;
        //? if renderpearl {
        return PearlSky.image();
        //?} else {
        /*return Albedo.skyImage();
        *///?}
    }

    /** Records whether the custom sky drew in place of the sky disc of this sky pass; the families with a disc call this. */
    static void discDrawn(boolean replaced) {
        replacedDisc = replaced;
    }

    /** True when the custom sky drew in place of the sky disc of this sky pass, so the dark lower disc and the sunrise fan must not draw. */
    public static boolean replacedDisc() {
        return replacedDisc;
    }

    /** True when the custom sky drew in this sky pass and hides the vanilla stars. */
    public static boolean hidesStarsThisPass() {
        SkyImage img = image();
        return replacedDisc && img != null && img.design().celestial() == SkyDesign.Celestial.HIDE;
    }

    /** True when the image draws with the sky shader in this frame: the design and the setting permit it, and no shader pack draws the sky. */
    static boolean wantsSharp(SkyImage img) {
        return img.drawsSharp() && !shaderPackInUse();
    }

    /** True when Iris or OptiFine has a shader pack active, in which case the shader pack owns the sky and fog. */
    static boolean shaderPackInUse() {
        return ShaderProbe.inUse();
    }

    /** Looks up Iris and OptiFine shader APIs reflectively without latching null during early initialization. */
    private static final class ShaderProbe {
        private static final Method IRIS_INSTANCE;
        private static final Method IRIS_IN_USE;
        private static final Method OPTIFINE_SHADERS;
        private static volatile Object iris;

        static {
            Method getInstance = null;
            Method inUse = null;
            if (ModernPlatform.isModLoaded("iris") || ModernPlatform.isModLoaded("oculus")) {
                for (String name : new String[]{"net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi"}) {
                    try {
                        Class<?> api = Class.forName(name);
                        getInstance = api.getMethod("getInstance");
                        inUse = api.getMethod("isShaderPackInUse");
                        break;
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                        getInstance = null;
                        inUse = null;
                    }
                }
            }
            IRIS_INSTANCE = getInstance;
            IRIS_IN_USE = inUse;
            Method optifine = null;
            if (ModernPlatform.isModLoaded("optifabric") || ModernPlatform.isModLoaded("optifine")) {
                try {
                    optifine = Class.forName("net.optifine.Config").getMethod("isShaders");
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                    optifine = null;
                }
            }
            OPTIFINE_SHADERS = optifine;
        }

        private ShaderProbe() {}

        static boolean inUse() {
            if (IRIS_IN_USE != null) {
                try {
                    Object instance = iris;
                    if (instance == null) {
                        instance = IRIS_INSTANCE.invoke(null);
                        if (instance != null) iris = instance;
                    }
                    if (instance != null && Boolean.TRUE.equals(IRIS_IN_USE.invoke(instance))) return true;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                    // Fall through to OptiFine check or false.
                }
            }
            if (OPTIFINE_SHADERS != null) {
                try {
                    return Boolean.TRUE.equals(OPTIFINE_SHADERS.invoke(null));
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                    return false;
                }
            }
            return false;
        }
    }

    /** The factor of the sky and fog colors for the time of day and the weather, 1 for a sky that stays bright. */
    static float brightness(SkyImage img) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 1f : SkyLight.of(img.design(), dayTime(level), level.getRainLevel(1f), level.getThunderLevel(1f));
    }

    /** The day time of the world in ticks with no wrap, where 0 is sunrise. */
    private static long dayTime(ClientLevel level) {
        //? if >=26.1 {
        return level.getOverworldClockTime();
        //?} else {
        /*return level.getDayTime();
        *///?}
    }

    /** Records the day time at the end of each client tick, for the frames until the next tick. */
    static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) DAY_TIME.tick(dayTime(level));
    }

    /** The rotation of the custom sky in this frame, for the sky sphere and the fog. */
    static SkyTurn turn(SkyImage img) {
        ClientLevel level = Minecraft.getInstance().level;
        return SkyTurn.at(img.design().turning(), level == null ? 0 : DAY_TIME.at(partialTick()));
    }

    private static float partialTick() {
        //? if >=1.21.2 {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        //?} elif >=1.21 {
        /*return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        *///?} else {
        /*return Minecraft.getInstance().getFrameTime();
        *///?}
    }

    /** The camera yaw in degrees, where 0 looks south. */
    static float cameraYaw() {
        //? if >=1.21.11 {
        return mainCamera().yRot();
        //?} else {
        /*return mainCamera().getYRot();
        *///?}
    }

    static net.minecraft.client.Camera mainCamera() {
        //? if >=26.2 {
        return Minecraft.getInstance().gameRenderer.mainCamera();
        //?} else {
        /*return Minecraft.getInstance().gameRenderer.getMainCamera();
        *///?}
    }

    //? if >=1.21.6 {
    /** A copy of the model view matrix of the sky sphere, turned for a sky that turns. */
    static Matrix4f turned(Matrix4fc modelView, SkyImage img) {
        SkyTurn turn = turn(img);
        // JOML and not SkyTurn.turned, because another order of the float operations can move pixels from 1.21.6.
        Matrix4f out = new Matrix4f(modelView);
        return turn.still() ? out : out.mul(new Matrix4f().set(turn.matrix()));
    }
    //?}
}
