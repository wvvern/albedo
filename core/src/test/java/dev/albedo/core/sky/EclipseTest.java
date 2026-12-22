package dev.albedo.core.sky;

import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.Transform;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.albedo.core.sky.SkyFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class EclipseTest {
    private static final Class<?>[] PARTS = {Eclipse.class, EclipseLimb.class, EclipsePhases.class, EclipseCorona.class, EclipseAir.class};

    private static SkyLayer eclipse() {
        return SkyLayer.of(1, SkyLayer.Kind.ECLIPSE).withTransform(Transform.IDENTITY);
    }

    /** The color and alpha at a place in radii of the moon. */
    private static float[] at(SkyLayer eclipse, float x, float y, float time) {
        float r = (float) Math.sqrt(x * x + y * y), angle = r * Eclipse.RADIUS, k = r > 0 ? (float) Math.sin(angle) / r : 0;
        float[] out = new float[4];
        Eclipse.sample(program(eclipse).block(), 0, new float[] {x * k, y * k, -(float) Math.cos(angle)}, 0.001f, time, out);
        return out;
    }

    private static float light(float[] sample) {
        return Math.max(sample[0], Math.max(sample[1], sample[2])) * sample[3];
    }

    private static float sum(SkyLayer eclipse, float from, float to) {
        float sum = 0;
        for (int i = 0; i < 360; i++) {
            double a = Math.toRadians(i);
            for (float r = from; r < to; r += 0.1f) sum += light(at(eclipse, r * (float) Math.cos(a), r * (float) Math.sin(a), 0));
        }
        return sum;
    }

    @Test
    void theMoonIsDarkAndHidesWhatIsBehindItAndTheEclipseEndsAtItsReach() {
        for (float r = 0; r < 0.95f; r += 0.05f) {
            float[] moon = at(eclipse(), r * 0.6f, r * 0.8f, 0);
            assertEquals(1f, moon[3], 0.001f, "no star shines through the moon at " + r);
            assertTrue(light(moon) < 0.3f, "the moon is dark at " + r + ": " + light(moon));
        }
        assertTrue(sum(eclipse(), 1.05f, 1.3f) / 360 > 1, "the corona shines around it");
        assertArrayEquals(new float[4], at(eclipse(), 0, Eclipse.REACH + 0.01f, 0), 0f);
    }

    @Test
    void theCoronaAndTheOtherMoonsHaveTheirOwnSettings() {
        assertEquals(0, eclipse().param(SkyLayer.Param.PHASES), "only the main moon until the player asks for more");
        SkyLayer bare = eclipse().withParam(SkyLayer.Param.AMOUNT, 0).withParam(SkyLayer.Param.PHASES, 0);
        assertEquals(0f, sum(bare, 2.5f, 8f), 0.01f, "far from the moon nothing is left");
        assertTrue(sum(bare.withParam(SkyLayer.Param.AMOUNT, 60), 2.5f, 8f) > 5, "the corona and its clouds");
        assertTrue(sum(bare.withParam(SkyLayer.Param.PHASES, 100), 2.5f, 8f) > 5, "the row of crescents");
        assertEquals(sum(bare, 1.05f, 8f), sum(bare.withParam(SkyLayer.Param.AMOUNT, 60).withParam(SkyLayer.Param.BRIGHTNESS, 0), 1.05f, 8f), 0.01f);
    }

    @Test
    void theSizeOfTheCoronaStretchesItAndItsBrightnessDoesNot() {
        SkyLayer small = eclipse().withParam(SkyLayer.Param.AMOUNT, 30), large = eclipse().withParam(SkyLayer.Param.AMOUNT, 100);
        float near = sum(eclipse(), 1f, 1.1f);
        assertEquals(near, sum(small, 1f, 1.1f), 0.1f * near, "at the moon each size is as bright");
        assertEquals(near, sum(large, 1f, 1.1f), 0.1f * near, "at the moon each size is as bright");
        assertTrue(sum(small, 2.5f, 3.5f) < 0.6f * sum(eclipse(), 2.5f, 3.5f));
        assertTrue(sum(large, 2.5f, 3.5f) > 1.3f * sum(eclipse(), 2.5f, 3.5f));
        SkyLayer dim = eclipse().withParam(SkyLayer.Param.BRIGHTNESS, 20), bright = eclipse().withParam(SkyLayer.Param.BRIGHTNESS, 100);
        assertTrue(sum(dim, 1.3f, 1.4f) < 0.7f * sum(eclipse(), 1.3f, 1.4f));
        assertTrue(sum(bright, 1.3f, 1.4f) > sum(eclipse(), 1.3f, 1.4f));
    }

    @Test
    void theFullAnimationIsThreeTimesAsFastAsTheOneBeforeIt() {
        SkyLayer full = eclipse().withParam(SkyLayer.Param.MOTION, 100);
        assertEquals(3f, program(full).block()[SkyProgram.index(0, SkyProgram.MOTION)], 0f);
        assertEquals(0.6f, program(eclipse()).block()[SkyProgram.index(0, SkyProgram.MOTION)], 1e-6f);
    }

    @Test
    void anEclipseMovesOnlyWithMotionAndComesBackToItsStartInTheHourOfTheSkyClock() {
        SkyLayer still = eclipse().withParam(SkyLayer.Param.MOTION, 0), moving = eclipse().withParam(SkyLayer.Param.MOTION, 60);
        assertFalse(program(still).moves());
        assertTrue(program(moving).moves());
        float most = 0, wrap = 0;
        for (int i = 0; i < 400; i++) {
            float x = 4f * (float) Math.cos(i * 2.4f) * i / 400, y = 4f * (float) Math.sin(i * 2.4f) * i / 400;
            float start = light(at(moving, x, y, 0));
            most = Math.max(most, Math.abs(light(at(moving, x, y, 20)) - start));
            wrap = Math.max(wrap, Math.abs(light(at(moving, x, y, 3600)) - start));
            assertArrayEquals(at(still, x, y, 0), at(still, x, y, 1234), 0f, "a still eclipse at " + x + ", " + y);
        }
        assertTrue(most > 0.05f, "it moves: " + most);
        assertEquals(0f, wrap, 0.01f, "no jump when the clock starts again");
    }

    @Test
    void theShaderHasTheSameNumbers() throws Exception {
        String glsl = skyLayersSource();
        for (Class<?> part : PARTS) {
            String prefix = "ALBEDO_" + part.getSimpleName().replaceAll("(?<=[a-z])(?=[A-Z])", "_").toUpperCase(Locale.ROOT) + "_";
            for (Field f : part.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || Modifier.isPrivate(f.getModifiers()) || f.isSynthetic()) continue;
                Object value = f.get(null);
                String name = prefix + f.getName();
                if (value instanceof Integer) assertEquals(value, glslInt(glsl, name), name);
                else if (value instanceof Float) assertEquals((Float) value, glslFloat(glsl, name), 1e-7f, name);
                else if (value instanceof float[] && ((float[]) value).length == 3) assertArrayEquals((float[]) value, glslVec3(glsl, name), name);
            }
        }
    }

    private static float[] glslVec3(String glsl, String name) {
        Matcher m = Pattern.compile("const vec3 " + name + " = vec3\\(([^)]*)\\);").matcher(glsl);
        assertTrue(m.find(), name);
        String[] n = m.group(1).split(", ");
        return new float[] {Float.parseFloat(n[0]), Float.parseFloat(n[1]), Float.parseFloat(n[2])};
    }

    @Test
    void theStepOfTheShaderDrawsTheEclipseInTheFrameOfItsLayer() throws IOException {
        String steps = SkyLayerSteps.layerSteps(program(eclipse()));
        assertTrue(steps.contains(" s = albedoEclipse(0, albedoFrame(0, dir), footprint); img = albedoShow(img, s, 0, 0, -1, false);"), steps);
        assertTrue(skyLayersSource().contains("vec4 albedoEclipse(int layer, vec3 p, float footprint) {"));
    }
}
