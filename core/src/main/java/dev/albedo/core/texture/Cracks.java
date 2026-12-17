package dev.albedo.core.texture;

import dev.albedo.core.config.Chroma;
import dev.albedo.core.sky.SkyClock;

import java.util.BitSet;

public final class Cracks {
    private static final String PREFIX = "minecraft:textures/block/destroy_";
    private static final String[] KINDS = {"stage_", "oit_stage_"};

    private final float[] turns = new float[Chroma.MAX_SPEED + 1];

    public static boolean is(String location) {
        return location.startsWith(PREFIX);
    }

    public void move(TextureStore store, BitSet stages) throws Exception {
        if (stages.isEmpty()) return;
        Chroma.turns(SkyClock.longSeconds(), turns);
        for (int s = stages.nextSetBit(0); s >= 0; s = stages.nextSetBit(s + 1)) {
            for (String kind : KINDS) store.move(PREFIX + kind + s + ".png", turns);
        }
    }
}
