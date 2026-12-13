package dev.albedo.core.texture;

import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static dev.albedo.core.config.ConfigFixtures.recolor;
import static dev.albedo.core.texture.TextureFixtures.lightness;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecolorTest {
    /** A 16x16 stone-like texture: grays from dark to light in a fixed pattern. */
    private static PixelBuffer.Heap stone() {
        int[] px = new int[256];
        for (int i = 0; i < px.length; i++) {
            int v = 80 + (i * 37 % 97);
            px[i] = Colors.argb(255, v, v, v);
        }
        return new PixelBuffer.Heap(16, 16, px);
    }

    private static PixelBuffer.Heap apply(Appearance a, PixelBuffer.Heap img) {
        PixelBuffer.Heap copy = img.copy();
        PixelTransformer.apply(a, copy);
        return copy;
    }

    @Test
    void theTargetIsTheMeanAndTheDetailStays() {
        PixelBuffer.Heap out = apply(recolor(0xFF3A6EA5, 100, 0, 0), stone());
        double[] mean = new double[3];
        for (int i = 0; i < 256; i++) {
            double[] q = Recolor.lab(out.getArgb(i % 16, i / 16));
            for (int k = 0; k < 3; k++) mean[k] += q[k] / 256;
        }
        double[] target = Recolor.lab(0xFF3A6EA5);
        for (int k = 0; k < 3; k++) assertEquals(target[k], mean[k], 0.02, "OKLab channel " + k);
        // Lighter source pixels stay lighter or equal.
        PixelBuffer.Heap src = stone();
        for (int i = 0; i < 256; i++) {
            for (int j = 0; j < 256; j++) {
                if (lightness(src.getArgb(i % 16, i / 16)) > lightness(src.getArgb(j % 16, j / 16)) + 1e-9) {
                    assertTrue(lightness(out.getArgb(i % 16, i / 16)) >= lightness(out.getArgb(j % 16, j / 16)) - 1e-9);
                }
            }
        }
    }

    @Test
    void theSameColorAndFullDetailGiveTheSameImage() {
        PixelBuffer.Heap src = stone();
        int mean = Recolor.srgb(meanLightness(src), 0, 0);
        PixelBuffer.Heap out = apply(recolor(mean, 100, 100, 0), src);
        for (int i = 0; i < 256; i++) {
            int a = src.getArgb(i % 16, i / 16), b = out.getArgb(i % 16, i / 16);
            assertEquals(Colors.red(a), Colors.red(b), 3);
            assertEquals(Colors.green(a), Colors.green(b), 3);
            assertEquals(Colors.blue(a), Colors.blue(b), 3);
        }
    }

    private static double meanLightness(PixelBuffer img) {
        double sum = 0;
        for (int i = 0; i < 256; i++) sum += lightness(img.getArgb(i % 16, i / 16));
        return sum / 256;
    }

    @Test
    void noDetailIsOneFlatColor() {
        PixelBuffer.Heap out = apply(recolor(0xFFAA3322, 0, 0, 0), stone());
        for (int i = 0; i < 256; i++) assertEquals(0xFFAA3322, out.getArgb(i % 16, i / 16));
    }

    @Test
    void aWhiteOrBlackColorKeepsVisibleDetail() {
        for (int color : new int[]{0xFFFFFFFF, 0xFF000000}) {
            Set<Integer> values = new HashSet<Integer>();
            PixelBuffer.Heap out = apply(recolor(color, 100, 0, 0), stone());
            for (int i = 0; i < 256; i++) values.add(out.getArgb(i % 16, i / 16));
            assertTrue(values.size() > 10, "detail stays for " + Colors.format(color) + ": " + values.size() + " colors");
        }
    }

    @Test
    void lightKeepsTheTextureLightness() {
        PixelBuffer.Heap src = stone();
        PixelBuffer.Heap out = apply(recolor(0xFF202060, 100, 0, 100), src);
        assertEquals(meanLightness(src), meanLightness(out), 0.03);
    }

    @Test
    void holesGetTheColorWithTheSolidShape() {
        PixelBuffer.Heap leaves = stone();
        for (int i = 0; i < 256; i += 3) leaves.setArgb(i % 16, i / 16, 0x00000000);
        Appearance a = recolor(0xFF40A040, 100, 0, 0).withAlpha(Appearance.Alpha.OPAQUE);
        PixelBuffer.Heap out = apply(a, leaves);
        double hole = lightness(out.getArgb(0, 0)), target = lightness(0xFF40A040);
        assertEquals(255, Colors.alpha(out.getArgb(0, 0)));
        assertEquals(target, hole, 0.06, "a hole has the color, not dark noise");
    }

    @Test
    void aTransparentImageIsFilledLikeTheColorStyle() {
        PixelBuffer.Heap empty = new PixelBuffer.Heap(4, 4, new int[16]);
        Appearance a = recolor(0xFF123456, 100, 0, 0).withAlpha(Appearance.Alpha.OPAQUE);
        PixelBuffer.Heap out = apply(a, empty);
        for (int i = 0; i < 16; i++) assertEquals(0xFF123456, out.getArgb(i % 4, i / 4));
    }

    @Test
    void framesOfAStripStayAlike() {
        PixelBuffer.Heap frame = stone();
        int[] strip = new int[16 * 32];
        for (int y = 0; y < 32; y++) for (int x = 0; x < 16; x++) strip[y * 16 + x] = frame.getArgb(x, y % 16);
        PixelBuffer.Heap out = apply(recolor(0xFF905020, 80, 20, 0), new PixelBuffer.Heap(16, 32, strip));
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) assertEquals(out.getArgb(x, y), out.getArgb(x, y + 16));
    }

    @Test
    void oreSpecksKeepTheirColor() {
        PixelBuffer.Heap ore = stone();
        ore.setArgb(5, 5, 0xFF2040FF);
        PixelBuffer.Heap out = apply(recolor(0xFFC03030, 100, 0, 0), ore);
        int speck = out.getArgb(5, 5);
        assertTrue(Colors.blue(speck) > Colors.red(speck), "the blue speck stays blue: " + Colors.format(speck));
    }

    @Test
    void aGraySpeckInAColoredTextureStaysGray() {
        int[] px = new int[256];
        for (int i = 0; i < px.length; i++) px[i] = i % 32 == 0 ? 0xFFE6E6E6 : 0xFF6F3535; // quartz in netherrack
        double[] speck = Recolor.lab(apply(recolor(0xFF5C5B5A, 100, 0, 0), new PixelBuffer.Heap(16, 16, px)).getArgb(0, 0));
        assertEquals(0, Math.hypot(speck[1], speck[2]), 0.01);
    }

    /** The shirt, the legs, and two skin tones of Steve. */
    private static final int[] STEVE = {0xFF00AFAF, 0xFF463AA5, 0xFF6A4030, 0xFFAA7D66};

    private static PixelBuffer.Heap skin(int... colors) {
        int[] px = new int[256];
        for (int i = 0; i < px.length; i++) px[i] = colors[i * colors.length / px.length];
        return new PixelBuffer.Heap(16, 16, px);
    }

    @Test
    void aSkinThatShowsNoTeamKeepsTheDistancesOfItsColors() {
        PixelBuffer.Heap out = apply(recolor(0xFFFF5555, 100, 0, 0), skin(STEVE));
        int[] want = {0xFFFFB189, 0xFFCC1F91, 0xFFD12D01, 0xFFFF9378};
        for (int i = 0; i < 4; i++) assertEquals(Colors.format(want[i]), Colors.format(out.getArgb(0, i * 4)));
    }

    private static final TeamColor[] BED_WARS = {TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN, TeamColor.YELLOW,
        TeamColor.AQUA, TeamColor.WHITE, TeamColor.LIGHT_PURPLE, TeamColor.GRAY};

    private static PixelBuffer.Heap team(int color, int keepColors, PixelBuffer.Heap img) {
        PixelBuffer.Heap copy = img.copy();
        Recolor.applyTeam(recolor(color, 100, keepColors, 0), copy);
        return copy;
    }

    @Test
    void everyPartOfASkinHasTheColorOfItsTeam() {
        PixelBuffer.Heap specks = skin(0xFF303030, 0xFF404048, 0xFF505050);
        for (int i = 0; i < 256; i += 16) specks.setArgb(0, i / 16, 0xFF20FFE0); // few pixels, such as glowing eyes
        PixelBuffer.Heap[] skins = {
            skin(STEVE), specks,
            skin(0xFFFFFFFF, 0xFFF0F0F0, 0xFF101010, 0xFFE0B090), // a black and white suit
            skin(0xFF00FF00, 0xFFFF0000, 0xFF0000FF, 0xFFFFFF00), // neon
            skin(0xFF101014, 0xFF1C1820, 0xFF30D0F0), // a dark hood
            skin(0xFFF0F0FF, 0xFFFFD0E0, 0xFFFFF0C0), // pastel
        };
        for (int s = 0; s < skins.length; s++) {
            for (TeamColor team : TeamColor.values()) {
                PixelBuffer.Heap out = team(team.argb, 0, skins[s]);
                String what = "skin " + s + " in " + team;
                double[] target = Recolor.lab(team.argb), mean = new double[3];
                double chroma = Math.hypot(target[1], target[2]);
                Set<Integer> colors = new HashSet<Integer>();
                for (int p : out.argb()) {
                    double[] q = Recolor.lab(p);
                    for (int k = 0; k < 3; k++) mean[k] += q[k] / 256;
                    double own = Math.hypot(q[1], q[2]), turn = Math.abs(target[1] * q[2] - target[2] * q[1]);
                    String pixel = what + ": " + Colors.format(p);
                    if (chroma < 0.02) assertEquals(0, own, 0.01, pixel);
                    else assertTrue(turn <= Math.sin(Math.toRadians(15)) * own * chroma && own >= 0.4 * chroma, pixel);
                    colors.add(p);
                }
                assertTrue(colors.size() >= 2, what + ": the parts stay distinct"); // two pastels can be equally light
                if (Arrays.asList(BED_WARS).contains(team)) assertEquals(team, nearest(mean), what);
            }
        }
    }

    private static TeamColor nearest(double[] lab) {
        TeamColor best = null;
        double least = Double.MAX_VALUE;
        for (TeamColor team : BED_WARS) {
            double[] t = Recolor.lab(team.argb);
            double d = Math.hypot(Math.hypot(t[0] - lab[0], t[1] - lab[1]), t[2] - lab[2]);
            if (d < least) best = team;
            least = Math.min(least, d);
        }
        return best;
    }

    @Test
    void theColorsSettingBringsTheColorsOfASkinBackInATeam() {
        double[] shirt = Recolor.lab(team(0xFFAAAAAA, 100, skin(STEVE)).getArgb(0, 0));
        assertTrue(Math.hypot(shirt[1], shirt[2]) > 0.05, "the shirt has a hue");
    }

    @Test
    void aFullColorCacheGivesTheSpareResult() {
        // Two pixels give 8 slots, of which the cache keeps at most 4.
        ColorCache cache = new ColorCache(2);
        for (int color = 1; color <= 4; color++) cache.store(cache.slot(color), color, color * 10);
        int slot = cache.slot(5);
        assertFalse(cache.has(slot));
        cache.store(slot, 5, 50);
        assertFalse(cache.has(cache.slot(5)), "a color over the limit is not kept");
        assertEquals(50, cache.value(cache.slot(5), 5));
        for (int color = 1; color <= 4; color++) assertEquals(color * 10, cache.value(cache.slot(color), color));
        cache.store(cache.slot(6), 6, 60);
        assertEquals(60, cache.value(cache.slot(6), 6), "the last color over the limit replaces the spare");
    }
}
