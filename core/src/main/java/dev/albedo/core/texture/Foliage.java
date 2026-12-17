package dev.albedo.core.texture;

import java.util.regex.Pattern;

public final class Foliage {
    private static final Pattern PLANTS = Pattern.compile("[^:]*:(?:"
            + "short_grass|tall_grass_.*|tallgrass|grass|.*fern.*|double_plant_.*|.*_sapling|sapling_.*|dead_?bush"
            + "|vine|sugar_cane|reeds|.*seagrass.*|dandelion|poppy|blue_orchid|allium|azure_bluet|.*_tulip|oxeye_daisy"
            + "|cornflower|lily_of_the_valley|wither_rose|torchflower|flower_.*|sunflower_.*|lilac_.*|rose_bush_.*|peony_.*"
            + "|pink_petals.*|wildflowers.*|leaf_litter.*|bush|firefly_bush.*|.*dry_grass.*|sweet_berry_bush.*"
            + "|glow_lichen|hanging_roots|lily_pad|waterlily|cactus_flower)");

    private Foliage() {}

    public static boolean matches(String id) {
        return PLANTS.matcher(id).matches();
    }
}
