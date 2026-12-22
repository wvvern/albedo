package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyLayer.Kind;
import dev.albedo.core.config.SkyLayer.Param;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.Transform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class SkyPresets {
    public static final SkyDesign DUSK = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFFF08A4B).param(Param.COLOR_2, 0xFF1A1F4D).param(Param.HEIGHT, 22)
                    .param(Param.AMOUNT, 45)
            .add(Kind.GLOW).param(Param.COLOR_1, 0xFFFF9E5E).param(Param.AMOUNT, 30).param(Param.HEIGHT, 22)
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFFFFFFFF).param(Param.COLOR_2, 0xFF000000).param(Param.HEIGHT, 45)
                    .param(Param.AMOUNT, 15)
            .output(SkyLayer.Output.MASK_ONLY)
            .add(Kind.STARS).param(Param.AMOUNT, 40).param(Param.SEED, 3)
            .blend(SkyLayer.Blend.ADD).opacity(75).mask(3, SkyMask.Mode.DARK)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE)
            .withTurning(SkyTurning.STILL);

    public static final SkyDesign NEBULA = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF1A0F33).param(Param.COLOR_2, 0xFF05060F).param(Param.HEIGHT, 35)
                    .param(Param.AMOUNT, 70)
            .add(Kind.FRACTAL).param(Param.COLOR_1, 0xFF3B1C6E).param(Param.COLOR_2, 0xFFFF6FB0).param(Param.AMOUNT, 60)
                    .param(Param.PULSE, 50).param(Param.SEED, 7)
            .blend(SkyLayer.Blend.ADD).opacity(90).place(new Transform(40, 10, 0, 130))
            .add(Kind.NOISE).param(Param.AMOUNT, 55).param(Param.SEED, 12).output(SkyLayer.Output.MASK_ONLY)
                    .place(new Transform(0, 0, 0, 80))
            .add(Kind.BLUR).param(Param.AMOUNT, 25).mask(3, SkyMask.Mode.LIGHT)
            .add(Kind.HUE_SHIFT).param(Param.AMOUNT, 12).mask(3, SkyMask.Mode.DARK)
            .add(Kind.STARS).param(Param.AMOUNT, 70).param(Param.TWINKLE, 50).param(Param.SEED, 5).blend(SkyLayer.Blend.ADD)
            .add(Kind.BLOOM).param(Param.AMOUNT, 40).param(Param.HEIGHT, 55)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE);

    public static final SkyDesign GALAXY = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF0A0D1A).param(Param.COLOR_2, 0xFF010206).param(Param.HEIGHT, 30)
                    .param(Param.AMOUNT, 60)
            .add(Kind.NOISE).param(Param.COLOR_1, 0xFF000000).param(Param.COLOR_2, 0xFF1C2238).param(Param.AMOUNT, 40).param(Param.SEED, 2)
            .blend(SkyLayer.Blend.ADD).opacity(45).place(new Transform(0, 0, 70, 200))
            .add(Kind.STARS).param(Param.AMOUNT, 60).param(Param.HEIGHT, 85).param(Param.TWINKLE, 50).param(Param.SEED, 9)
                    .blend(SkyLayer.Blend.ADD)
            .add(Kind.GALAXY).param(Param.COLOR_1, 0xFF8FB2FF).param(Param.COLOR_2, 0xFFFFD9A6).param(Param.COLOR_3, 0xFF6FC3FF)
                    .param(Param.AMOUNT, 40).param(Param.TILT, 68).param(Param.DUST, 85).param(Param.JETS, 80).param(Param.DETAIL, 70)
                    .param(Param.MOTION, 50).param(Param.SEED, 4)
            .blend(SkyLayer.Blend.ADD).place(new Transform(135, 46, 30, 140))
            .add(Kind.DEEP_FIELD).param(Param.AMOUNT, 55).param(Param.HEIGHT, 45).param(Param.SEED, 3)
            .blend(SkyLayer.Blend.ADD).place(new Transform(195, 22, 55, 100))
            .add(Kind.FRACTAL).param(Param.COLOR_1, 0xFF1A2A52).param(Param.COLOR_2, 0xFF8A4A3C).param(Param.AMOUNT, 75)
                    .param(Param.SEED, 21)
            .blend(SkyLayer.Blend.ADD).opacity(16).place(new Transform(0, 0, 0, 260))
            .add(Kind.BLOOM).param(Param.AMOUNT, 35).param(Param.HEIGHT, 55)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE);

    public static final SkyDesign METEORS = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF101A33).param(Param.COLOR_2, 0xFF02040A).param(Param.HEIGHT, 25)
                    .param(Param.AMOUNT, 60)
            .add(Kind.NOISE).param(Param.COLOR_1, 0xFF000000).param(Param.COLOR_2, 0xFF26304D).param(Param.AMOUNT, 40).param(Param.SEED, 6)
            .blend(SkyLayer.Blend.ADD).opacity(45).place(new Transform(0, 0, 60, 200))
            .add(Kind.STARS).param(Param.AMOUNT, 55).param(Param.TWINKLE, 50).param(Param.SEED, 11).blend(SkyLayer.Blend.ADD)
            .add(Kind.METEORS).param(Param.SHOWER, 70).blend(SkyLayer.Blend.ADD)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE);

    public static final SkyDesign AURORA = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF0A1424).param(Param.COLOR_2, 0xFF020409).param(Param.HEIGHT, 22)
                    .param(Param.AMOUNT, 55)
            .add(Kind.GLOW).param(Param.COLOR_1, 0xFF1C5C40).param(Param.AMOUNT, 35).param(Param.HEIGHT, 6)
            .blend(SkyLayer.Blend.ADD).opacity(6).place(new Transform(0, 0, 0, 100))
            .add(Kind.STARS).param(Param.AMOUNT, 60).param(Param.TWINKLE, 50).param(Param.SEED, 6).blend(SkyLayer.Blend.ADD).opacity(85)
            .add(Kind.AURORA).param(Param.COLOR_2, 0xFF7A4FE0).param(Param.AMOUNT, 65).param(Param.SEED, 3).blend(SkyLayer.Blend.ADD)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE)
            .withTurning(SkyTurning.STILL);

    public static final SkyDesign TRAILS = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF14203A).param(Param.COLOR_2, 0xFF020308).param(Param.HEIGHT, 20)
                    .param(Param.AMOUNT, 55)
            .add(Kind.STARS).param(Param.AMOUNT, 75).param(Param.HEIGHT, 30).param(Param.SEED, 8).blend(SkyLayer.Blend.ADD)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE)
            .withTurning(new SkyTurning(100, 1, SkyTurning.Clock.REAL, 40, SkyTurning.Direction.NORMAL, 0, 45, 60));

    public static final SkyDesign TOTALITY = new Builder()
            .add(Kind.GRADIENT).param(Param.COLOR_1, 0xFF0E141C).param(Param.COLOR_2, 0xFF04060A).param(Param.HEIGHT, 22)
                    .param(Param.AMOUNT, 40)
            .add(Kind.STARS).param(Param.COLOR_1, 0xFFE6ECF6).param(Param.AMOUNT, 38).param(Param.HEIGHT, 30).param(Param.TWINKLE, 40)
                    .param(Param.SEED, 12)
            .blend(SkyLayer.Blend.ADD).opacity(55)
            .add(Kind.ECLIPSE)
            .build(SkyDesign.Celestial.HIDE, SkyDesign.Light.FIXED, SkyDesign.Extent.SPHERE)
            .withTurning(SkyTurning.STILL);

    private static final List<Preset> ALL = Collections.unmodifiableList(Arrays.asList(
            new Preset("dusk", 270, DUSK),
            new Preset("nebula", 180, NEBULA),
            new Preset("galaxy", 135, GALAXY),
            new Preset("meteors", 45, METEORS),
            new Preset("aurora", 0, AURORA),
            new Preset("trails", 0, TRAILS),
            new Preset("totality", 180, TOTALITY)));

    private SkyPresets() {}

    public static final class Preset {
        private final String key;
        private final int facing;
        private final SkyDesign design;

        Preset(String key, int facing, SkyDesign design) {
            this.key = key;
            this.facing = facing;
            this.design = design;
        }

        public int facing() { return facing; }

        public String key() { return key; }

        public SkyDesign design() { return design; }
    }

    public static List<Preset> all() {
        return ALL;
    }

    public static SkyDesign byName(String name) {
        String key = name.trim().toLowerCase(Locale.ROOT);
        for (Preset p : ALL) if (p.key.equals(key)) return p.design;
        return null;
    }

    private static final class Builder {
        private final List<SkyLayer> layers = new ArrayList<SkyLayer>();

        Builder add(Kind kind) {
            layers.add(SkyLayer.of(layers.size() + 1, kind));
            return this;
        }

        private Builder change(SkyLayer next) {
            layers.set(layers.size() - 1, next);
            return this;
        }

        private SkyLayer last() { return layers.get(layers.size() - 1); }

        Builder param(Param p, int value) { return change(last().withParam(p, value)); }

        Builder blend(SkyLayer.Blend b) { return change(last().withBlend(b)); }

        Builder opacity(int o) { return change(last().withOpacity(o)); }

        Builder output(SkyLayer.Output o) { return change(last().withOutput(o)); }

        Builder mask(int id, SkyMask.Mode mode) { return change(last().withMask(SkyMask.of(id, mode))); }

        Builder place(Transform t) { return change(last().withTransform(t)); }

        SkyDesign build(SkyDesign.Celestial celestial, SkyDesign.Light light, SkyDesign.Extent extent) {
            return new SkyDesign(layers, celestial, light, extent);
        }
    }
}
