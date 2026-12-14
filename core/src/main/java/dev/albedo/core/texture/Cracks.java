package dev.albedo.core.texture;

import dev.albedo.core.config.Chroma;
import dev.albedo.core.sky.SkyClock;

import java.util.BitSet;

/**
 * The cracks of a block that breaks, which the game draws from stand-alone textures since 1.15, where the GPU pass of Chroma
 * does not reach them. Their pixels are few, so the CPU moves the colors of the stages that are in the world.
 */
public final class Cracks {
    private static final String PREFIX = "minecraft:textures/block/destroy_";
    /** From 26.3, see-through blocks have cracks of their own. */
    private static final String[] KINDS = {"stage_", "oit_stage_"};

    private final float[] turns = new float[Chroma.MAX_SPEED + 1];

    public static boolean is(String location) {
        return location.startsWith(PREFIX);
    }

    /** @param stages the stages of all blocks that break now */
    public void move(TextureStore store, BitSet stages) throws Exception {
        if (stages.isEmpty()) return;
        Chroma.turns(SkyClock.longSeconds(), turns);
        for (int s = stages.nextSetBit(0); s >= 0; s = stages.nextSetBit(s + 1)) {
            for (String kind : KINDS) store.move(PREFIX + kind + s + ".png", turns);
        }
    }
}
