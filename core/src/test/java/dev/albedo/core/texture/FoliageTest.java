package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoliageTest {
    @Test
    void matchesLegacyAndModernGrassFlowersAndFoliage() {
        for (String id : new String[]{
            "minecraft:tallgrass", "minecraft:flower_rose", "minecraft:flower_dandelion",
            "minecraft:double_plant_grass_top", "minecraft:sapling_oak", "minecraft:deadbush",
            "minecraft:reeds", "minecraft:waterlily",
            "minecraft:short_grass", "minecraft:tall_grass_top", "minecraft:poppy", "minecraft:dandelion",
            "minecraft:golden_dandelion", "minecraft:open_eyeblossom", "minecraft:open_eyeblossom_emissive",
            "minecraft:closed_eyeblossom", "minecraft:spore_blossom", "minecraft:spore_blossom_base",
            "minecraft:pitcher_crop_top_stage_4", "minecraft:pitcher_crop_bottom_stage_4",
            "minecraft:crimson_roots", "minecraft:warped_roots", "minecraft:nether_sprouts",
            "minecraft:mangrove_propagule", "minecraft:mangrove_propagule_hanging",
            "minecraft:pale_hanging_moss", "minecraft:pale_hanging_moss_tip",
            "minecraft:cave_vines", "minecraft:cave_vines_lit", "minecraft:cave_vines_plant",
            "minecraft:weeping_vines", "minecraft:weeping_vines_plant",
            "minecraft:twisting_vines", "minecraft:twisting_vines_plant",
            "minecraft:kelp", "minecraft:kelp_plant",
            "minecraft:small_dripleaf_top", "minecraft:small_dripleaf_stem_bottom",
            "minecraft:pink_petals", "minecraft:wildflowers", "minecraft:firefly_bush",
            "minecraft:short_dry_grass", "minecraft:tall_dry_grass", "minecraft:cactus_flower",
        }) {
            assertTrue(Foliage.matches(id), id);
        }
    }

    @Test
    void excludesFlowerPotSolidBlocksCropsAndPlatforms() {
        for (String id : new String[]{
            "minecraft:flower_pot", "minecraft:grass_block_top", "minecraft:grass_block_side",
            "minecraft:grass_side", "minecraft:oak_leaves", "minecraft:stone",
            "minecraft:dried_kelp_top", "minecraft:dried_kelp_side", "minecraft:dried_kelp_bottom",
            "minecraft:azalea_top", "minecraft:azalea_side", "minecraft:azalea_plant",
            "minecraft:big_dripleaf_top", "minecraft:big_dripleaf_stem",
            "minecraft:pitcher_crop_bottom_stage_1", "minecraft:pitcher_crop_top", "minecraft:pitcher_crop_side",
            "minecraft:torchflower_crop_stage0", "minecraft:crimson_roots_pot", "minecraft:warped_roots_pot",
            "minecraft:cactus_side", "minecraft:moss_block",
        }) {
            assertFalse(Foliage.matches(id), id);
        }
    }

    @Test
    void builtInThemeFlowerGroupsStayInSyncWithFoliage() {
        List<String> flowerIds = Arrays.asList(
                "minecraft:dandelion", "minecraft:golden_dandelion", "minecraft:poppy", "minecraft:blue_orchid",
                "minecraft:allium", "minecraft:azure_bluet", "minecraft:red_tulip", "minecraft:oxeye_daisy",
                "minecraft:cornflower", "minecraft:lily_of_the_valley", "minecraft:wither_rose",
                "minecraft:torchflower", "minecraft:sunflower_front", "minecraft:lilac_top",
                "minecraft:rose_bush_top", "minecraft:peony_top", "minecraft:pink_petals", "minecraft:wildflowers",
                "minecraft:open_eyeblossom", "minecraft:closed_eyeblossom", "minecraft:spore_blossom",
                "minecraft:pitcher_crop_top_stage_4", "minecraft:cactus_flower", "minecraft:flower_rose"
        );
        for (Profile preset : Presets.all().values()) {
            for (Rule rule : preset.get(Category.BLOCKS).rules()) {
                if (!rule.name().toLowerCase().contains("flower")) continue;
                for (String id : flowerIds) {
                    if (rule.matches(id)) {
                        assertTrue(Foliage.matches(id), preset.name() + "/" + rule.name() + " matches " + id);
                    }
                }
            }
        }
    }
}
