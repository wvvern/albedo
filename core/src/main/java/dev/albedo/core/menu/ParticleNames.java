package dev.albedo.core.menu;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The particles that draw a texture with a different name, so that a search for "smoke" finds "generic_0": the particle
 * definitions of 1.16.5 to 26.3 (assets/minecraft/particles), which the sheet names of 1.8.9 share. Two experiments are
 * left out, because other versions draw these particles with other textures: the cherry leaves of 1.19.4 with
 * "drip_*", and the gust dust of 1.20.4 with "big_smoke_*".
 */
public final class ParticleNames {
    /** Pattern to the names of the particles, where a regular expression keeps bits such as splash_potion out. */
    private static final Map<String, List<String>> USERS = new LinkedHashMap<String, List<String>>();

    static {
        put("generic_*", "smoke large_smoke white_smoke dust redstone dust_color_transition dust_plume falling_dust cloud poof explode ash white_ash "
                + "portal reverse_portal dragon_breath mycelium snowflake snow_shovel spit sneeze squid_ink glow_squid_ink dolphin trail underwater "
                + "crimson_spore warped_spore");
        put("big_smoke_*", "campfire_cosy_smoke campfire_signal_smoke");
        put("effect_*", "entity_effect ambient_entity_effect potion");
        put("spell_*", "instant_effect witch");
        put("spark_*", "firework");
        put("flash", "firework");
        put("flame", "small_flame");
        put("bubble_white", "sulfur_bubbles");
        put("/^splash_[0-9]+$/", "rain fishing");
        put("sweep_*", "sweep_attack");
        put("glitter_*", "end_rod totem_of_undying");
        put("glint", "happy_villager composter egg_crack pause_mob_growth reset_mob_growth");
        put("glow", "electric_spark scrape wax_on wax_off");
        put("angry", "angry_villager");
        put("damage", "damage_indicator");
        put("sga_*", "enchant");
        put("bubble", "bubble_column_up current_down");
        put("drip_*", "dripping_water dripping_lava dripping_honey dripping_obsidian_tear falling_water falling_lava falling_honey falling_nectar "
                + "falling_obsidian_tear falling_spore_blossom landing_lava landing_honey landing_obsidian_tear spore_blossom_air "
                + "dripping_dripstone_water falling_dripstone_water dripping_dripstone_lava falling_dripstone_lava");
        put("/^leaf_[0-9]+$/", "tinted_leaves");
        put("/^cherry_[0-9]+$/", "cherry_leaves");
        put("/^pale_oak_[0-9]+$/", "pale_oak_leaves");
        put("/^(red|orange|yellow)_poplar_[0-9]+$/", "red_poplar_leaves orange_poplar_leaves yellow_poplar_leaves");
    }

    private ParticleNames() {}

    private static void put(String pattern, String names) {
        USERS.put(pattern, Arrays.asList(names.split(" ")));
    }

    /** The patterns of the textures of each particle whose name has {@code text}, from three letters, with the name that fits best. */
    public static Map<String, String> find(String text) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        if (text.length() < 3) return out;
        for (Map.Entry<String, List<String>> e : USERS.entrySet()) {
            for (String name : e.getValue()) {
                String old = out.get(e.getKey());
                if (name.contains(text) && (old == null || fit(name, text) > fit(old, text))) out.put(e.getKey(), name);
            }
        }
        return out;
    }

    /** How well a text names a particle: as its whole name, as its last word, or as another part. */
    private static int fit(String name, String text) {
        return name.equals(text) ? 2 : name.endsWith("_" + text) ? 1 : 0;
    }
}
