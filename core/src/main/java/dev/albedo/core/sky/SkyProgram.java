package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.Transform;

import java.util.List;

/**
 * The numbers of a {@link SkyDesign} in one block of floats that the CPU bake and the sky shader both read, laid out as a
 * std140 uniform block of vec4 values: a header, {@link SkyDesign#MAX_LAYERS} layers of {@link #LAYER_VEC4S} each, and
 * the {@link SkyImage#RING} horizon colors.
 */
public final class SkyProgram {
    /** Where the GPU gets the pixels of a layer. */
    enum Path {
        /** The sky shader computes the layer for each screen pixel. */
        PIXEL,
        /** The CPU bake makes a soft term image of the layer, which the sky shader mixes in for each screen pixel. */
        TERM,
        /** Only the CPU bake makes the layer, because the design has no free term slot, so the sky draws from the baked image. */
        BAKED
    }

    public static final int MAX_TERMS = 4;
    /** Maximum combined filter term images and pre-baked cloud/fractal field images. */
    public static final int MAX_SLOTS = 6;
    public static final int LAYER_VEC4S = 10;
    static final int LAYER_COUNT = 0;
    static final int SPHERE = 1;
    static final int TERM_COUNT = 2;
    public static final int TIME = 3;
    public static final int WORLD = 4;
    public static final int LAYERS = WORLD + 3 * 4;
    public static final int RING = LAYERS + SkyDesign.MAX_LAYERS * LAYER_VEC4S * 4;
    public static final int FLOATS = RING + SkyImage.RING * 4;
    public static final float STILL = -1f;

    public enum Uniform {
        HEADER("SkyHeader", 0, SkyProgram.WORLD),
        WORLD("SkyWorld", SkyProgram.WORLD, SkyProgram.LAYERS),
        LAYERS("SkyLayers", SkyProgram.LAYERS, SkyProgram.RING),
        RING("SkyRing", SkyProgram.RING, SkyProgram.FLOATS);

        private final String glslName;
        private final int from;
        private final int to;

        Uniform(String glslName, int from, int to) {
            this.glslName = glslName;
            this.from = from;
            this.to = to;
        }

        public String glslName() {
            return glslName;
        }

        public int from() {
            return from;
        }

        public int length() {
            return to - from;
        }
    }

    static final int KIND_GRADIENT = 1, KIND_GLOW = 2, KIND_STARS = 3, KIND_NOISE = 4, KIND_FRACTAL = 5, KIND_GALAXY = 6;
    static final int KIND_BLOOM = 7;
    static final int KIND_BLUR = 8, KIND_PIXELATE = 9, KIND_CRYSTALLIZE = 10, KIND_SWIRL = 11;
    static final int KIND_POSTERIZE = 12, KIND_HUE_SHIFT = 13, KIND_VIGNETTE = 14;
    static final int KIND_METEORS = 15;
    static final int KIND_AURORA = 16;
    static final int KIND_DEEP_FIELD = 17;
    static final int BLEND_NORMAL = 0, BLEND_ADD = 1, BLEND_SCREEN = 2, BLEND_MULTIPLY = 3;
    static final int USE_NONE = 0, USE_MASK = 1, USE_SHOW = 2;

    // Per-layer std140 float offsets; unused trailing vec4 slots are aliased per layer kind.
    static final int KIND = 0, BLEND = 1, USE = 2, MASK_INDEX = 3, MASK_DARK = 4, OPACITY = 5, AMOUNT = 6, HEIGHT = 7;
    static final int SCALE = 8, SEED = 9, ALPHA_1 = 10, ALPHA_2 = 11, COLOR_1 = 12, TERM_SLOT = 15;
    static final int COLOR_2 = 16, LAB_1 = 20, LAB_2 = 24;
    static final int TILT = 19, DUST = 23, JETS = 27;
    static final int DETAIL = HEIGHT, MOTION = LAB_1;
    static final int SPEED = 19, LENGTH = 23, SHOWER = 27;
    static final int TWINKLE = 19, PULSE = 19;
    static final int LOCAL = 28;
    static final int COLOR_3 = LOCAL + 3;
    static final int TRAIL = 23, TRAIL_LIGHT = 27;
    static final int TRAIL_AXIS = COLOR_3;
    static final int CLOCK = LENGTH;

    private final float[] block = new float[FLOATS];
    private final float[] frame = new float[FLOATS];
    private final Path[] paths;
    private final int terms;
    private final boolean moves;
    /** The ids of the layers, and where the clock of each aurora is at second 0. */
    private final int[] ids;
    private final double[] starts;
    private String steps;

    private SkyProgram(SkyDesign design, float[] ring) {
        List<SkyLayer> layers = design.layers();
        writeHeader(design);
        boolean[] maskSource = maskSources(design);
        paths = new Path[layers.size()];
        ids = new int[paths.length];
        starts = new double[paths.length];
        int slots = 0;
        boolean anyMoves = false;
        for (int i = 0; i < layers.size(); i++) {
            ids[i] = layers.get(i).id();
            slots = writeLayer(i, design, maskSource[i], slots);
            anyMoves |= movesWithTime(layers.get(i)) && block[index(i, USE)] != USE_NONE;
        }
        terms = assignFieldSlots(layers, slots);
        moves = anyMoves;
        block[TERM_COUNT] = terms;
        writeRing(ring);
    }

    static SkyProgram of(SkyDesign design, float[] ring) {
        return new SkyProgram(design, ring);
    }

    private void writeHeader(SkyDesign design) {
        block[LAYER_COUNT] = design.layers().size();
        block[SPHERE] = design.drawnExtent() == SkyDesign.Extent.SPHERE ? 1 : 0;
        block[TIME] = STILL;
        for (int row = 0; row < 3; row++) block[WORLD + row * 5] = 1;
    }

    private static boolean[] maskSources(SkyDesign design) {
        List<SkyLayer> layers = design.layers();
        boolean[] maskSource = new boolean[layers.size()];
        for (int i = 0; i < layers.size(); i++) {
            int source = maskIndex(design, i);
            if (source >= 0 && source < i) maskSource[source] = true;
        }
        return maskSource;
    }

    private static int maskIndex(SkyDesign design, int layer) {
        SkyMask m = design.layers().get(layer).mask();
        return m.isNone() ? -1 : design.indexOf(m.layer());
    }

    private int writeLayer(int i, SkyDesign design, boolean maskSource, int slots) {
        SkyLayer l = design.layers().get(i);
        ShaderKind kind = ShaderKind.of(l.kind());
        paths[i] = kind.path;
        if (paths[i] == Path.TERM && slots == MAX_TERMS) paths[i] = Path.BAKED;
        int base = index(i, 0);
        block[base + TERM_SLOT] = paths[i] == Path.TERM ? slots++ : -1;
        block[base + KIND] = kind.code;
        block[base + BLEND] = blendCode(l.blend());
        block[base + USE] = l.output() == SkyLayer.Output.SHOW ? USE_SHOW : maskSource ? USE_MASK : USE_NONE;
        int source = maskIndex(design, i);
        block[base + MASK_INDEX] = source < i ? source : -1;
        block[base + MASK_DARK] = l.mask().mode() == SkyMask.Mode.DARK ? 1 : 0;
        block[base + OPACITY] = l.opacity() / 100f;
        block[base + AMOUNT] = l.param(SkyLayer.Param.AMOUNT) / 100f;
        block[base + HEIGHT] = l.param(SkyLayer.Param.HEIGHT) / 100f;
        block[base + SCALE] = l.transform().scale() / 100f;
        block[base + SEED] = l.param(SkyLayer.Param.SEED);
        color(l.param(SkyLayer.Param.COLOR_1), base + ALPHA_1, base + COLOR_1, base + LAB_1);
        color(l.param(SkyLayer.Param.COLOR_2), base + ALPHA_2, base + COLOR_2, base + LAB_2);
        writeKindValues(l, design, base);
        double[] r = l.transform().rotation();
        for (int row = 0; row < 3; row++) {
            for (int c = 0; c < 3; c++) block[base + LOCAL + row * 4 + c] = (float) r[c * 3 + row];
        }
        return slots;
    }

    /** Writes the values that only one kind reads, after the common values, because the galaxy detail and motion use their floats. */
    private void writeKindValues(SkyLayer l, SkyDesign design, int base) {
        if (l.kind() == SkyLayer.Kind.GALAXY) {
            block[base + TILT] = l.param(SkyLayer.Param.TILT) / 90f;
            block[base + DUST] = l.param(SkyLayer.Param.DUST) / 100f;
            block[base + JETS] = l.param(SkyLayer.Param.JETS) / 100f;
            block[base + DETAIL] = l.param(SkyLayer.Param.DETAIL) / 100f;
            block[base + MOTION] = l.param(SkyLayer.Param.MOTION) / 100f;
            float[] jet = Oklab.linear(l.param(SkyLayer.Param.COLOR_3));
            for (int c = 0; c < 3; c++) block[base + COLOR_3 + c * 4] = jet[c];
        } else if (l.kind() == SkyLayer.Kind.METEORS) {
            block[base + SPEED] = l.param(SkyLayer.Param.SPEED) / 100f;
            block[base + LENGTH] = l.param(SkyLayer.Param.LENGTH) / 100f;
            block[base + SHOWER] = l.param(SkyLayer.Param.SHOWER) / 100f;
        } else if (l.kind() == SkyLayer.Kind.AURORA) {
            block[base + SPEED] = l.param(SkyLayer.Param.SPEED) / 100f;
        } else if (l.kind() == SkyLayer.Kind.STARS) {
            block[base + TWINKLE] = l.param(SkyLayer.Param.TWINKLE) / 100f;
            if (design.turning().showsTrails()) trails(design.turning(), l.transform(), base);
        } else if (l.kind() == SkyLayer.Kind.NOISE || l.kind() == SkyLayer.Kind.FRACTAL) {
            block[base + PULSE] = l.param(SkyLayer.Param.PULSE) / 100f;
        }
    }

    /**
     * Gives the cloud and fractal layers that show or mask the free slots up to {@link #MAX_SLOTS} for their field images, in
     * their order, only when the shader can draw the sky; call it after all paths are set, because it reads {@link #drawsSharp}.
     *
     * @param slots the term slots of the filters
     * @return the term and field slots
     */
    private int assignFieldSlots(List<SkyLayer> layers, int slots) {
        for (int i = 0; i < layers.size() && drawsSharp(); i++) {
            SkyLayer.Kind kind = layers.get(i).kind();
            int base = index(i, 0);
            if ((kind == SkyLayer.Kind.NOISE || kind == SkyLayer.Kind.FRACTAL) && block[base + USE] != USE_NONE && slots < MAX_SLOTS) {
                block[base + TERM_SLOT] = slots++;
            }
        }
        return slots;
    }

    private void writeRing(float[] ring) {
        for (int s = 0; s < SkyImage.RING; s++) System.arraycopy(ring, s * 3, block, RING + s * 4, 3);
    }

    public float[] block() { return block; }

    /** Fills and returns the reusable frame buffer with the current time, aurora clocks, and sky rotation. */
    public float[] at(double seconds, SkyTurn turn) {
        System.arraycopy(block, 0, frame, 0, FLOATS);
        turn.rows(frame, WORLD);
        if (!moves) return frame;
        frame[TIME] = (float) SkyClock.wrap(seconds);
        for (int i = 0; i < paths.length; i++) {
            if (!isAurora(i)) continue;
            float clock = Aurora.clock(auroraSeconds(i, seconds));
            frame[index(i, CLOCK)] = clock;
            Aurora.drift(frame, i, clock);
        }
        return frame;
    }

    private boolean isAurora(int layer) { return (int) block[index(layer, KIND)] == KIND_AURORA; }

    private double auroraSeconds(int layer, double seconds) { return starts[layer] + seconds * Aurora.rate(block[index(layer, SPEED)]); }

    /**
     * Lets each aurora go on from where it is in the sky before this one, so that it does not jump while the player moves its speed.
     * Without a speed it stands where the player put it.
     */
    void goOnFrom(SkyProgram before, double seconds) {
        for (int i = 0; i < ids.length; i++) {
            for (int j = 0; j < before.ids.length; j++) {
                if (ids[i] != before.ids[j] || !isAurora(i) || !before.isAurora(j) || block[index(i, SPEED)] == 0) continue;
                starts[i] += before.auroraSeconds(j, seconds) - auroraSeconds(i, seconds);
            }
        }
    }

    Path path(int layer) { return paths[layer]; }

    public boolean drawsSharp() {
        for (Path p : paths) if (p == Path.BAKED) return false;
        return true;
    }

    public boolean moves() { return moves; }

    public String shaderSteps() {
        if (steps == null) steps = SkyLayerSteps.layerSteps(this);
        return steps;
    }

    public int terms() { return terms; }

    int termSlot(int layer) {
        return (int) block[index(layer, TERM_SLOT)];
    }

    static int index(int layer, int offset) {
        return LAYERS + layer * LAYER_VEC4S * 4 + offset;
    }

    /**
     * Writes the trails of a stars layer: the arc, the light and the trail axis turned into the layer frame, where the arc
     * of a layer smaller than 100 is at most the largest Trails times its size, because a pixel reads the cells along the
     * whole arc and a smaller layer has more cells.
     */
    private void trails(SkyTurning turning, Transform transform, int base) {
        double arc = Math.toRadians(turning.trails()), longest = Math.toRadians(SkyTurning.MAX_TRAILS) * transform.scale() / 100.0;
        block[base + TRAIL] = (float) Math.min(arc, longest);
        double[] rotation = transform.rotation();
        block[base + TRAIL_LIGHT] = turning.trailLight() / 100f;
        double[] axis = SkyTurn.trailAxis(turning);
        for (int row = 0; row < 3; row++) {
            double v = 0;
            for (int c = 0; c < 3; c++) v += rotation[c * 3 + row] * axis[c];
            block[base + TRAIL_AXIS + row * 4] = (float) v;
        }
    }

    private void color(int argb, int alpha, int linear, int lab) {
        block[alpha] = (argb >>> 24) / 255f;
        float[] rgb = Oklab.linear(argb);
        System.arraycopy(rgb, 0, block, linear, 3);
        float[] out = new float[3];
        Oklab.fromLinear(rgb[0], rgb[1], rgb[2], out);
        System.arraycopy(out, 0, block, lab, 3);
    }

    /** True for a layer that changes with the time of the header. */
    private static boolean movesWithTime(SkyLayer layer) {
        switch (layer.kind()) {
            case METEORS:
            case AURORA:
                return true;
            case STARS:
                return layer.param(SkyLayer.Param.TWINKLE) > 0;
            case NOISE:
            case FRACTAL:
                return layer.param(SkyLayer.Param.PULSE) > 0;
            case GALAXY:
                return layer.param(SkyLayer.Param.MOTION) > 0;
            default:
                return false;
        }
    }

    private static int blendCode(SkyLayer.Blend blend) {
        switch (blend) {
            case ADD: return BLEND_ADD;
            case SCREEN: return BLEND_SCREEN;
            case MULTIPLY: return BLEND_MULTIPLY;
            default: return BLEND_NORMAL;
        }
    }
}
