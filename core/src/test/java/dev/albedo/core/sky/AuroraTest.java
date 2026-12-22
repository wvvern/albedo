package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.Transform;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import static dev.albedo.core.sky.SkyFixtures.direction;
import static dev.albedo.core.sky.SkyFixtures.glslFloat;
import static dev.albedo.core.sky.SkyFixtures.glslInt;
import static dev.albedo.core.sky.SkyFixtures.program;
import static dev.albedo.core.sky.SkyFixtures.single;
import static dev.albedo.core.sky.SkyFixtures.skyLayersSource;
import static org.junit.jupiter.api.Assertions.*;

class AuroraTest {
    private static final int BOTH = 2;

    private static SkyProgram block(SkyLayer layer) {
        return program(single(layer, SkyDesign.Extent.HORIZON));
    }

    private static float light(SkyProgram program, double azimuth, double elevation, float footprint, double time) {
        return lightAt(program.at(time, SkyTurn.STILL), azimuth, elevation, footprint, BOTH);
    }

    private static float lightAt(float[] block, double azimuth, double elevation, float footprint, int curtains) {
        float[] out = new float[4];
        Aurora.sample(block, 0, direction(Math.toRadians(azimuth), Math.toRadians(elevation)), footprint, curtains, out);
        return out[1] * out[3];
    }

    @Test
    void theClockGoesOnAcrossTheWrapWithNoJump() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA));
        float[] before = b.at(0, SkyTurn.STILL).clone(), after = b.at(0, SkyTurn.STILL).clone();
        int clock = SkyProgram.index(0, SkyProgram.CLOCK);
        before[clock] = Aurora.PERIOD - 0.001f;
        after[clock] = 0.001f;
        float worst = 0, total = 0;
        for (double el = 2; el <= 40; el += 0.5) {
            for (double az = -60; az <= 60; az += 0.25) {
                float l = lightAt(before, az, el, 0.0015f, BOTH);
                total += l;
                worst = Math.max(worst, Math.abs(lightAt(after, az, el, 0.0015f, BOTH) - l));
            }
        }
        assertTrue(total > 1 && worst < 0.02f, "the largest change across the wrap is " + worst + " of a total " + total);
        assertEquals(1f, Aurora.clock(Aurora.PERIOD + 1), 1e-3f, "the clock wraps after a period");
    }

    @Test
    void theTopSpeedIsFourTimesTheMiddleOne() {
        assertEquals(1, Aurora.rate(0.5f), "Speed 50 runs at the sky clock");
        assertEquals(4, Aurora.rate(1));
        assertEquals(0, Aurora.rate(0));
    }

    private static double[] center(SkyProgram program, double time) {
        float[] b = program.at(time, SkyTurn.STILL);
        int north = SkyProgram.index(0, SkyProgram.LOCAL) + 8;
        return new double[] {Math.toDegrees(Math.atan2(-b[north], b[north + 2])), Math.toDegrees(Math.asin(Math.min(1, -b[north + 1])))};
    }

    private static SkyLayer layer(int seed, int speed) {
        return SkyLayer.of(1, SkyLayer.Kind.AURORA).withParam(SkyLayer.Param.SEED, seed).withParam(SkyLayer.Param.SPEED, speed);
    }

    @Test
    void theCurtainsDriftAroundTheSkyWithNoJumpAndEndWhereTheyBegan() {
        for (int seed = 1; seed <= 20; seed++) {
            SkyProgram b = block(layer(seed, 100));
            double[] first = center(b, 0), last = first;
            assertEquals(0, first[0], 1e-4, "seed " + seed + " begins where the player put it");
            assertEquals(6, first[1], 1e-3);
            boolean[] seen = new boolean[8];
            double fastest = 0;
            for (double time = 0.25; time <= Aurora.PERIOD / 4 + 5; time += 0.25) {
                double[] now = center(b, time);
                double step = Math.abs(now[0] - last[0]);
                fastest = Math.max(fastest, Math.max(Math.min(step, 360 - step), Math.abs(now[1] - last[1])) * 4);
                assertTrue(now[1] > 5.9 && now[1] < 21, "seed " + seed + " is " + now[1] + " degrees high");
                seen[(int) ((now[0] + 180) / 45) % 8] = true;
                last = now;
            }
            assertTrue(fastest > 0.4 && fastest < 1.6, "the fastest drift of seed " + seed + " in degrees for each second is " + fastest);
            for (boolean part : seen) assertTrue(part, "seed " + seed + " comes to each side of the sky");
            assertArrayEquals(center(b, 5), last, 0.01, "seed " + seed + " goes on after the period");
        }
    }

    @Test
    void theSeedChoosesThePath() {
        Set<String> ends = new HashSet<String>();
        int east = 0;
        for (int seed = 1; seed <= 20; seed++) {
            double[] at = center(block(layer(seed, 50)), 120);
            ends.add(Math.round(at[0]) + " " + Math.round(at[1]));
            if (at[0] > 0) east++;
        }
        assertTrue(ends.size() > 10, "ends of the paths: " + ends);
        assertTrue(east > 4 && east < 16, east + " of 20 go east");
    }

    @Test
    void theDriftFollowsTheSpeed() {
        double slow = center(block(layer(3, 50)), 40)[0], fast = center(block(layer(3, 100)), 10)[0];
        assertEquals(slow, fast, 1e-3);
        assertArrayEquals(center(block(layer(3, 0)), 0), center(block(layer(3, 0)), 5000), "speed 0 stands still");
    }

    @Test
    void anotherSpeedGoesOnFromWhereTheCurtainsAre() {
        SkyProgram slow = block(layer(3, 40)), fast = block(layer(3, 90)), still = block(layer(3, 0));
        double[] home = center(slow, 0), before = center(slow, 5000);
        fast.goOnFrom(slow, 5000);
        assertArrayEquals(before, center(fast, 5000), 1e-3);
        assertEquals(slow.at(5000, SkyTurn.STILL)[SkyProgram.index(0, SkyProgram.CLOCK)],
                fast.at(5000, SkyTurn.STILL)[SkyProgram.index(0, SkyProgram.CLOCK)], 1e-2f);
        still.goOnFrom(fast, 5000);
        assertArrayEquals(home, center(still, 5000), 1e-4, "without a speed it stands where the player put it");
    }

    @Test
    void theAuroraIsInTheNorthAboveTheHorizon() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA).withTransform(Transform.IDENTITY));
        float north = 0;
        for (int az = -60; az <= 60; az += 3) {
            for (int el = 0; el <= 30; el += 2) north = Math.max(north, light(b, az, el, 0.001f, 0));
        }
        assertTrue(north > 0.3f, "a bright curtain in the north: " + north);
        assertEquals(0f, light(b, 180, 20, 0.001f, 0), "no aurora in the south");
        assertEquals(0f, light(b, 0, -20, 0.001f, 0), "no aurora below the horizon");
    }

    @Test
    void theSkyUnderTheCurtainsIsOpenAndTheLowerEdgeIsTheBrightest() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA).withTransform(Transform.IDENTITY));
        float peak = 0, under = 0;
        int edges = 0, columns = 0;
        for (int az = -40; az <= 40; az += 2) {
            float best = 0, bestEl = 0;
            for (double el = 0; el <= 60; el += 0.25) {
                float l = light(b, az, el, 0.0005f, 0);
                if (l > best) {
                    best = l;
                    bestEl = (float) el;
                }
                if (el <= 3) under = Math.max(under, l);
            }
            peak = Math.max(peak, best);
            if (best < 0.05f) continue;
            columns++;
            if (light(b, az, bestEl + 6, 0.0005f, 0) < 0.7f * best) edges++;
        }
        assertTrue(under < 0.05f * peak, "open night sky near the horizon: " + under + " of " + peak);
        assertTrue(columns > 10 && edges > columns * 0.7, edges + " of " + columns + " columns are brightest at a lower edge");
    }

    @Test
    void theLowerEdgeOfACurtainIsOneSmoothLineAcrossTheSky() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA).withTransform(Transform.IDENTITY));
        for (double time : new double[] {0, 40, 77}) {
            float[] at = b.at(time, SkyTurn.STILL);
            int columns = 0;
            double last = Double.NaN, worst = 0;
            float[] l = new float[120];
            for (double az = -60; az <= 60; az += 0.05) {
                float best = 0;
                for (int i = 0; i < l.length; i++) {
                    l[i] = lightAt(at, az, 1 + i * 0.5, 0.0015f, 1);
                    best = Math.max(best, l[i]);
                }
                if (best < 0.15f) {
                    last = Double.NaN;
                    continue;
                }
                int i = 0;
                while (l[i] <= 0.25f * best) i++;
                double edge = edge(at, az, 0.5 + i * 0.5, 0.25f * best);
                if (!Double.isNaN(last)) {
                    columns++;
                    worst = Math.max(worst, Math.abs(edge - last));
                }
                last = edge;
            }
            assertTrue(columns > 600 && worst < 0.3, "the largest step of the lower edge in 0.05 degrees of azimuth after " + time
                    + " s is " + worst + " degrees in " + columns + " columns");
        }
    }

    private static double edge(float[] block, double azimuth, double from, float light) {
        float under = 0, l = lightAt(block, azimuth, from, 0.0015f, 1);
        double elevation = from;
        while (l <= light) {
            under = l;
            elevation += 0.1;
            l = lightAt(block, azimuth, elevation, 0.0015f, 1);
        }
        return elevation - 0.1 * (l - light) / Math.max(1e-6f, l - under);
    }

    @Test
    void theFarCurtainIsAFainterArcUnderTheNearOne() {
        float[] b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA).withTransform(Transform.IDENTITY)).at(0, SkyTurn.STILL);
        double far = 0, farHeight = 0, near = 0, nearHeight = 0;
        for (double az = -60; az <= 60; az += 0.5) {
            for (double el = 1; el <= 70; el += 0.25) {
                float n = lightAt(b, az, el, 0.001f, 1), f = lightAt(b, az, el, 0.001f, BOTH) - n;
                near += n;
                nearHeight += n * el;
                far += f;
                farHeight += f * el;
            }
        }
        assertTrue(far > 0.01 * near && far < 0.4 * near, "the far curtain has less light: " + far + " of " + near);
        assertTrue(farHeight / far < nearHeight / near - 8, "and is lower in the sky: " + farHeight / far + " and " + nearHeight / near);
    }

    @Test
    void theLightOfACurtainRisesSmoothlyFromItsLowerEdge() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA).withTransform(Transform.IDENTITY));
        float[] l = new float[2000];
        int columns = 0, soft = 0;
        double steepest = 0;
        for (int az = -40; az <= 40; az += 2) {
            float best = 0;
            int top = 0;
            for (int i = 0; i < l.length; i++) {
                l[i] = light(b, az, i * 0.02, 0.0002f, 0);
                if (l[i] > best) {
                    best = l[i];
                    top = i;
                }
            }
            if (best < 0.1f) continue;
            columns++;
            int high = top, low;
            while (high > 0 && l[high] > 0.9f * best) high--;
            low = high;
            while (low > 0 && l[low] > 0.1f * best) low--;
            for (int i = low; i < high; i++) steepest = Math.max(steepest, (l[i + 1] - l[i]) / best);
            if ((high - low) * 0.02 > 0.5) soft++;
        }
        assertTrue(columns > 10 && soft > columns * 0.8, soft + " of " + columns + " columns come in softly at the lower edge");
        assertTrue(steepest < 0.08, "the largest rise in 0.02 degrees under the brightest light is " + steepest + " of it");
    }

    @Test
    void theShaderHasTheSameNumbers() throws IOException {
        String glsl = skyLayersSource();
        assertTrue(glsl.contains("#define ALBEDO_AURORA_STEPS " + Aurora.STEPS + "\n"));
        String[] names = {"EARTH", "BASE", "FAR_TOP", "THICK", "PERIOD", "LOOP", "MAX_AZIMUTH", "DRIFT", "SHORT", "SOFT", "SKIRT", "TOP", "BAND",
            "GAP", "EDGE_ON"};
        float[] values = {Aurora.EARTH, Aurora.BASE, Aurora.FAR_TOP, Aurora.THICK, Aurora.PERIOD, Aurora.LOOP, Aurora.MAX_AZIMUTH, Aurora.DRIFT,
            Aurora.SHORT, Aurora.SOFT, Aurora.SKIRT, Aurora.TOP, Aurora.BAND, Aurora.GAP, Aurora.EDGE_ON};
        for (int i = 0; i < names.length; i++) assertEquals(values[i], glslFloat(glsl, "ALBEDO_AURORA_" + names[i]), names[i]);
        assertEquals(Aurora.FOLD_REACH, glslFloat(glsl, "ALBEDO_AURORA_FOLD_REACH"), 1e-6f);
        assertEquals(Aurora.MAX_AZIMUTH - 0.2f, glslFloat(glsl, "ALBEDO_AURORA_FADE_AZIMUTH"), 1e-6f);
        for (int c = 0; c < 2; c++) {
            assertEquals(Aurora.DISTANCE[c], glslFloat(glsl, "ALBEDO_AURORA_DISTANCE" + (c + 1)));
            assertEquals(Aurora.SKEW[c], glslFloat(glsl, "ALBEDO_AURORA_SKEW" + (c + 1)));
            assertEquals(Aurora.GAIN[c], glslFloat(glsl, "ALBEDO_AURORA_GAIN" + (c + 1)));
            assertEquals(Aurora.NEAR_K[c], glslFloat(glsl, "ALBEDO_AURORA_NEAR_K" + (c + 1)));
            assertEquals(Aurora.NEAR_AMP[c], glslFloat(glsl, "ALBEDO_AURORA_NEAR_AMP" + (c + 1)));
            assertTrue(glsl.contains(turns("NEAR_RATE" + (c + 1), Aurora.NEAR_RATE[c])), "NEAR_RATE" + (c + 1));
        }
        for (int i = 0; i < 3; i++) {
            assertEquals(Aurora.FOLD_K[i], glslFloat(glsl, "ALBEDO_AURORA_FOLD_K" + (i + 1)));
            assertEquals(Aurora.FOLD_AMP[i], glslFloat(glsl, "ALBEDO_AURORA_FOLD_AMP" + (i + 1)));
            assertTrue(glsl.contains(turns("FOLD_RATE" + (i + 1), Aurora.FOLD_RATE[i])), "FOLD_RATE" + (i + 1));
        }
        for (int i = 0; i < Aurora.RAY_CELL.length; i++) {
            assertEquals(Aurora.RAY_CELL[i], glslFloat(glsl, "ALBEDO_AURORA_RAY_CELL" + (i + 1)));
            assertEquals(Aurora.RAY_CELLS[i], glslInt(glsl, "ALBEDO_AURORA_RAY_CELLS" + (i + 1)));
            assertEquals(Aurora.RAY_ROWS[i], glslInt(glsl, "ALBEDO_AURORA_RAY_ROWS" + (i + 1)));
        }
        assertEquals(Aurora.PART_ROWS, glslInt(glsl, "ALBEDO_AURORA_PART_ROWS"));
        assertEquals(Aurora.LIGHT_ROWS, glslInt(glsl, "ALBEDO_AURORA_LIGHT_ROWS"));
        assertEquals(30 * Aurora.TURN / Aurora.DRIFT, Aurora.EDGE_K1);
        assertEquals(76 * Aurora.TURN / Aurora.DRIFT, Aurora.EDGE_K2);
        assertTrue(glsl.contains("ALBEDO_AURORA_EDGE_K1 = 30.0 * ALBEDO_AURORA_TURN / ALBEDO_AURORA_DRIFT;"));
        assertTrue(glsl.contains("ALBEDO_AURORA_EDGE_K2 = 76.0 * ALBEDO_AURORA_TURN / ALBEDO_AURORA_DRIFT;"));
    }

    private static String turns(String name, float rate) {
        return "const float ALBEDO_AURORA_" + name + " = " + (float) Math.round(rate / Aurora.TURN) + " * ALBEDO_AURORA_TURN;\n";
    }

    @Test
    void theAuroraMovesWithTheTimeOnlyWithASpeed() {
        SkyLayer moving = SkyLayer.of(1, SkyLayer.Kind.AURORA);
        SkyProgram b = block(moving), still = block(moving.withParam(SkyLayer.Param.SPEED, 0));
        double change = 0, stillChange = 0, total = 0;
        for (int az = -40; az <= 40; az++) {
            change += Math.abs(light(b, az, 30, 0.001f, 20) - light(b, az, 30, 0.001f, 0));
            stillChange += Math.abs(light(still, az, 30, 0.001f, 20) - light(still, az, 30, 0.001f, 0));
            total += light(b, az, 30, 0.001f, 0);
        }
        assertTrue(total > 0.3 && change > 0.3 * total, "the curtains move in 20 s: " + change + " of " + total);
        assertEquals(0, stillChange, "speed 0 keeps the curtains still");
    }

    @Test
    void theCurtainsMoveWithoutJumpsWhereTheyFoldOrEnd() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA));
        for (float time : new float[] {40, 77}) {
            float[] now = b.at(time, SkyTurn.STILL).clone(), next = b.at(time + 0.0005, SkyTurn.STILL).clone();
            float worst = 0;
            for (double el = 2; el <= 40; el += 0.5) {
                for (double az = -60; az <= 60; az += 0.1) {
                    worst = Math.max(worst, Math.abs(lightAt(next, az, el, 0.0015f, BOTH) - lightAt(now, az, el, 0.0015f, BOTH)));
                }
            }
            assertTrue(worst < 0.005f, "the largest change in 0.5 ms after " + time + " s is " + worst);
        }
    }

    @Test
    void aWidePixelSeesNoFineRays() {
        SkyProgram b = block(SkyLayer.of(1, SkyLayer.Kind.AURORA));
        double sharp = 0, wide = 0;
        float lastSharp = light(b, -30, 30, 0.0005f, 0), lastWide = light(b, -30, 30, 0.02f, 0);
        for (double az = -30; az <= 30; az += 0.05) {
            float s = light(b, az, 30, 0.0005f, 0), w = light(b, az, 30, 0.02f, 0);
            sharp += Math.abs(s - lastSharp);
            wide += Math.abs(w - lastWide);
            lastSharp = s;
            lastWide = w;
        }
        assertTrue(wide < sharp * 0.6, "the rays fade out where they are narrower than a pixel: " + wide + " and " + sharp);
    }
}
