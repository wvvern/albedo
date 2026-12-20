package dev.albedo.core.texture;

import java.util.regex.Pattern;

public final class Foliage {
    private static final String GRASS_AND_FERNS =
            "short_grass|tall_grass_.*|tallgrass|grass|.*fern.*|double_plant_.*|.*dry_grass.*"
                    + "|crimson_roots|warped_roots|nether_sprouts|small_dripleaf_.*";
    private static final String FLOWERS =
            "dandelion|golden_dandelion|poppy|blue_orchid|allium|azure_bluet|.*_tulip|oxeye_daisy"
                    + "|cornflower|lily_of_the_valley|wither_rose|torchflower|flower_(?!pot).*"
                    + "|sunflower_.*|lilac_.*|rose_bush_.*|peony_.*|pink_petals.*|wildflowers.*"
                    + "|(?:open|closed)_eyeblossom.*|spore_blossom.*|pitcher_crop_(?:top|bottom)_stage_4|cactus_flower";
    private static final String SAPLINGS_AND_BUSHES =
            ".*_sapling|sapling_.*|mangrove_propagule.*|dead_?bush|bush|firefly_bush.*|sweet_berry_bush.*|leaf_litter.*";
    private static final String VINES_AND_AQUATIC =
            "vine|(?:cave|weeping|twisting)_vines.*|pale_hanging_moss.*|hanging_roots|glow_lichen"
                    + "|sugar_cane|reeds|.*seagrass.*|kelp(?:_plant)?|lily_pad|waterlily";

    private static final Pattern PLANTS = Pattern.compile("[^:]*:(?:"
            + GRASS_AND_FERNS + "|" + FLOWERS + "|" + SAPLINGS_AND_BUSHES + "|" + VINES_AND_AQUATIC + ")");

    private Foliage() {}

    public static boolean matches(String id) {
        return PLANTS.matcher(id).matches();
    }
}
