package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.shader.ShaderSource;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SkyFixtures {
    static final SkyTurning SUN = new SkyTurning(100, 1, SkyTurning.Clock.WORLD, 0, SkyTurning.Direction.NORMAL, 0);

    private SkyFixtures() {
    }

    static float[] ring() {
        return new float[SkyImage.RING * 3];
    }

    static SkyDesign design(SkyLayer... layers) {
        return new SkyDesign(Arrays.asList(layers), SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE);
    }

    static SkyDesign horizon(SkyLayer... layers) {
        return new SkyDesign(Arrays.asList(layers), SkyDesign.Celestial.SHOW, SkyDesign.Light.FIXED, SkyDesign.Extent.HORIZON,
                SkyDesign.Render.SHARP, SkyDesign.Spikes.SCREEN, SkyTurning.STILL);
    }

    static SkyDesign single(SkyLayer layer, SkyDesign.Extent extent) {
        return new SkyDesign(Collections.singletonList(layer), SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, extent);
    }

    static SkyProgram program(SkyDesign design) {
        return SkyProgram.of(design, ring());
    }

    static SkyProgram program(SkyLayer... layers) {
        return program(design(layers));
    }

    static int red(int argb) {
        return argb >> 16 & 0xFF;
    }

    static int blue(int argb) {
        return argb & 0xFF;
    }

    static float[] direction(double azimuth, double elevation) {
        return new float[] {(float) (Math.cos(elevation) * Math.sin(azimuth)), (float) Math.sin(elevation),
            (float) (-Math.cos(elevation) * Math.cos(azimuth))};
    }

    static int row(double elevation, int h) {
        return (int) Math.round((SkyImage.TOP - elevation) / (SkyImage.TOP - SkyImage.BOTTOM) * h - 0.5);
    }

    static String skyLayersSource() throws IOException {
        return ShaderSource.inline(ShaderSource.readInclude(SkyLayerSteps.LAYERS_INCLUDE), ShaderSource::readInclude);
    }

    static float glslFloat(String glsl, String name) {
        return Float.parseFloat(glslConst(glsl, "float", name));
    }

    static int glslInt(String glsl, String name) {
        return Integer.parseInt(glslConst(glsl, "int", name));
    }

    private static String glslConst(String glsl, String type, String name) {
        Matcher m = Pattern.compile("\nconst " + type + " " + name + " = (-?[0-9.]+);\n").matcher(glsl);
        if (!m.find()) throw new AssertionError("no " + type + " " + name);
        return m.group(1);
    }

    static String vec3(float[] v) {
        return "vec3(" + v[0] + ", " + v[1] + ", " + v[2] + ")";
    }
}
