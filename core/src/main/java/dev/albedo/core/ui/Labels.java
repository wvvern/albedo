package dev.albedo.core.ui;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.config.Transform;

import java.util.EnumMap;
import java.util.Map;

final class Labels {
    private Labels() {}

    private static final class Words {
        final String name, members, example, description;

        Words(String name, String members, String example, String description) {
            this.name = name;
            this.members = members;
            this.example = example;
            this.description = description;
        }
    }

    private static final Map<Category, Words> WORDS = new EnumMap<Category, Words>(Category.class);

    static {
        WORDS.put(Category.BLOCKS, new Words("Blocks", "Blocks", "dirt", "Terrain blocks: stone, grass, leaves, glass..."));
        WORDS.put(Category.FLUIDS, new Words("Fluids", "Fluids", "water", "Water and lava"));
        WORDS.put(Category.BLOCK_ENTITIES, new Words("Block entities", "Textures", "chest", "Chests, beds, bells, decorated pots"));
        WORDS.put(Category.DECORATIONS, new Words("Decorations", "Textures", "banner", "Signs, banners, paintings, maps, item frames"));
        WORDS.put(Category.ITEMS, new Words("Items", "Items", "diamond_sword", "Item icons and held items"));
        WORDS.put(Category.ENTITIES, new Words("Mobs and entities", "Mobs", "creeper", "Mobs, projectiles, armor"));
        WORDS.put(Category.PLAYERS, new Words("Players", "Skins", "steve", "Player skins, capes, and elytra (including downloaded skins)"));
        WORDS.put(Category.PARTICLES, new Words("Particles", "Particles", "flame", "Smoke, flames, hits, splashes"));
        WORDS.put(Category.BLOCK_BREAKING, new Words("Mining cracks", "Stages", "destroy_stage", "Block breaking crack overlays"));
        WORDS.put(Category.SKY, new Words("Sky", "Textures", "sun", "Solid sky color or layered custom sky"));
        WORDS.put(Category.CLOUDS, new Words("Clouds", "Textures", "clouds", "Clouds"));
        WORDS.put(Category.WEATHER, new Words("Weather", "Textures", "rain", "Rain and snow"));
    }

    private static Words words(Category c) {
        return WORDS.get(c);
    }

    static String name(Category c) { return words(c).name; }

    static String members(Category c) { return words(c).members; }

    /** Why a texture in the list of the particles does not change, as a short tag and as a tip. */
    static final String IDLE_TAG = "bits are off";
    static final String IDLE_BITS = "Turn on Item and block bits on the Look tab to change this.";

    static String example(Category c) { return words(c).example; }

    static String description(Category c) { return words(c).description; }

    static String mode(Appearance.Mode m) {
        switch (m) {
            case ORIGINAL: return "Vanilla";
            case SOLID: return "Color";
            case RECOLOR: return "Recolor";
            case AVERAGE: return "Average";
            case GRAYSCALE: return "Gray";
            case LAYERS: return "Layers";
            default: return "Hide";
        }
    }

    static String modeTip(Appearance.Mode m) {
        switch (m) {
            case ORIGINAL: return "Keep vanilla textures";
            case SOLID: return "Flatten to a single solid color";
            case RECOLOR: return "Tint textures while keeping their detail";
            case AVERAGE: return "Replace each texture with its average color";
            case GRAYSCALE: return "Desaturate textures to grayscale";
            case LAYERS: return "Build a custom sky from gradients, stars, nebulae, and filters";
            default: return "Hide completely";
        }
    }

    static String kind(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: return "Gradient";
            case GLOW: return "Glow";
            case NOISE: return "Noise";
            case FRACTAL: return "Fractal";
            case GALAXY: return "Galaxy";
            case STARS: return "Stars";
            case DEEP_FIELD: return "Deep field";
            case METEORS: return "Meteors";
            case AURORA: return "Aurora";
            case BLUR: return "Blur";
            case CRYSTALLIZE: return "Crystallize";
            case PIXELATE: return "Pixelate";
            case POSTERIZE: return "Posterize";
            case HUE_SHIFT: return "Hue shift";
            case BLOOM: return "Bloom";
            case SWIRL: return "Swirl";
            default: return "Vignette";
        }
    }

    static String kindTip(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: return "Vertical color gradient from horizon to zenith";
            case GLOW: return "Soft glow band along the horizon";
            case NOISE: return "Soft two-tone clouds";
            case FRACTAL: return "Filaments and wisps of glowing gas";
            case GALAXY: return "Spiral galaxy with dust lanes and polar jets";
            case STARS: return "Starfield with realistic color temperatures";
            case DEEP_FIELD: return "Distant galaxies and dense star clouds";
            case METEORS: return "Shooting stars across the sky (Sharp render only; hidden by Blur, Pixelate, Crystallize, or Swirl above)";
            case AURORA: return "Slowly drifting curtains of northern lights";
            case BLUR: return "Soften layers underneath";
            case CRYSTALLIZE: return "Facet layers underneath into crystal cells";
            case PIXELATE: return "Quantize layers underneath into square pixels";
            case POSTERIZE: return "Reduce color bands in layers underneath";
            case HUE_SHIFT: return "Rotate hues of layers underneath";
            case BLOOM: return "Add glow to bright areas underneath";
            case SWIRL: return "Twist layers underneath around a point";
            default: return "Darken layers underneath away from a point";
        }
    }

    /** The name of a layer parameter, which depends on the kind (Amount is Radius for a blur). */
    static String param(SkyLayer.Kind k, SkyLayer.Param p) {
        switch (p) {
            case COLOR_1: return color1(k);
            case COLOR_2: return color2(k);
            case COLOR_3: return "Jet color";
            case HEIGHT: return height(k);
            case TILT: return "Tilt";
            case DUST: return "Dust";
            case JETS: return "Jets";
            case DETAIL: return "Detail";
            // Not "Motion", which is the name of the section that turns the sky.
            case MOTION: return "Animation";
            case SEED: return "Seed";
            case SPEED: return "Speed";
            case LENGTH: return "Length";
            case SHOWER: return "Shower";
            case TWINKLE: return "Twinkle";
            case PULSE: return "Pulse";
            default: return amount(k);
        }
    }

    private static String color1(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: case AURORA: return "Low";
            case NOISE: case FRACTAL: return "Dark";
            case GALAXY: return "Arms";
            case METEORS: return "Head";
            case DEEP_FIELD: return "Warm";
            default: return "Color";
        }
    }

    private static String color2(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: case AURORA: return "High";
            case GALAXY: return "Core";
            case METEORS: return "Trail";
            case DEEP_FIELD: return "Cool";
            default: return "Light";
        }
    }

    private static String height(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: return "Middle";
            case BLOOM: return "Threshold";
            case STARS: return "Spikes";
            case DEEP_FIELD: return "Star cloud";
            default: return "Height";
        }
    }

    private static String amount(SkyLayer.Kind k) {
        switch (k) {
            case GRADIENT: return "Softness";
            case GLOW: return "Width";
            case NOISE: return "Cover";
            case FRACTAL: return "Warp";
            case GALAXY: case SWIRL: return "Twist";
            case STARS: case DEEP_FIELD: return "Count";
            case METEORS: return "Amount";
            case AURORA: return "Brightness";
            case BLUR: return "Radius";
            case POSTERIZE: return "Levels";
            case HUE_SHIFT: return "Hue";
            default: return "Strength";
        }
    }

    /** The name of the card of a {@link dev.albedo.core.sky.SkyPresets.Preset} key. */
    static String presetName(String key) {
        switch (key) {
            case "dusk": return "Dusk";
            case "nebula": return "Nebula";
            case "galaxy": return "Galaxy";
            case "meteors": return "Meteors";
            case "aurora": return "Aurora";
            case "trails": return "Trails";
            default: throw new IllegalArgumentException("no preset " + key);
        }
    }

    static String presetDescription(String key) {
        switch (key) {
            case "dusk": return "Warm sunset glow with early stars";
            case "nebula": return "Slowly pulsing pink and violet clouds";
            case "galaxy": return "Spiral galaxy with blue jets over deep space";
            case "meteors": return "Meteor shower across a clear night sky";
            case "aurora": return "Green northern lights over a starry sky";
            case "trails": return "Rotating night sky with long star arcs";
            default: throw new IllegalArgumentException("no preset " + key);
        }
    }

    static String blend(SkyLayer.Blend b) {
        switch (b) {
            case ADD: return "Add";
            case SCREEN: return "Screen";
            case MULTIPLY: return "Multiply";
            default: return "Normal";
        }
    }

    static String blendTip(SkyLayer.Blend b) {
        switch (b) {
            case ADD: return "Add the light of this layer to the layers below, for stars and glow";
            case SCREEN: return "Make the layers below lighter, but not brighter than white";
            case MULTIPLY: return "Make the layers below darker with the colors of this layer";
            default: return "Put this layer over the layers below";
        }
    }

    static String alpha(Appearance.Alpha a) {
        switch (a) {
            case BINARY: return "Cut-out";
            case OPAQUE: return "Solid";
            default: return "Keep";
        }
    }

    static String alphaTip(Appearance.Alpha a) {
        switch (a) {
            case BINARY: return "Make each part fully solid or fully transparent";
            case OPAQUE: return "Fill all holes. Leaves and glass become solid cubes.";
            default: return "Keep transparent parts (glass, leaves)";
        }
    }

    static String output(SkyLayer.Output o) {
        return o == SkyLayer.Output.MASK_ONLY ? "Mask only" : "In the sky";
    }

    static String outputTip(SkyLayer.Output o) {
        return o == SkyLayer.Output.MASK_ONLY ? "The layer does not show. Higher layers can use it as their mask."
                : "The layer shows in the sky";
    }

    static String maskMode(SkyMask.Mode m) {
        return m == SkyMask.Mode.DARK ? "Dark" : "Light";
    }

    static String maskModeTip(SkyMask.Mode m) {
        return m == SkyMask.Mode.DARK ? "Show where the mask layer is dark" : "Show where the mask layer is light";
    }

    static String source(SkyPreviewSource s) {
        return s == SkyPreviewSource.THIS_LAYER ? "This layer" : "All layers";
    }

    static String sourceTip(SkyPreviewSource s) {
        return s == SkyPreviewSource.THIS_LAYER ? "Only this layer, also when it is only a mask" : "The full sky";
    }

    /** The name of a sky layer: its kind and its place from the bottom. */
    static String layer(SkyDesign design, int index) {
        return kind(design.layers().get(index).kind()) + " " + (index + 1);
    }

    /** The effects that are on, such as "Edge Chroma 60%, Bevel 20%", or "Off". */
    static String effects(Appearance a, boolean chroma, boolean bevel, boolean outline) {
        StringBuilder s = new StringBuilder();
        if (chroma) effect(s, outline && a.chroma().edge() ? "Edge Chroma" : "Chroma", a.chroma().strength());
        if (bevel) effect(s, "Bevel", a.bevel());
        if (outline) effect(s, "Outline", a.outline());
        return s.length() == 0 ? "Off" : s.toString();
    }

    private static void effect(StringBuilder s, String name, int percent) {
        if (percent <= 0) return;
        if (s.length() > 0) s.append(", ");
        s.append(name).append(' ').append(percent).append('%');
    }

    static final String CHROMA_LABEL = "Chroma";
    static final String CHROMA_TIP = "Cycle textures smoothly across rainbow hues at the configured speed.";
    static final String[] CHROMA_LABELS = {"Speed", "Vivid", "Bright"};
    static final String[] CHROMA_TIPS = {
        "Cycle speed. Set to 0 for static colors.",
        "Color saturation.",
        "Color brightness."};
    static final String EDGE_LABEL = "Edge";
    static final String EDGE_TIP = "Apply chroma only along block and item outlines.";
    static final String[] EFFECT_LABELS = {"Bevel", "Outline"};
    static final String[] EFFECT_TIPS = {
        "Subtle edge shading so solid-colored blocks stay distinct.",
        "Outline around each block or item silhouette."};
    static final String[] RECOLOR_LABELS = {"Detail", "Colors", "Light"};
    static final String[] RECOLOR_TIPS = {
        "Preserve original texture contrast (0% = flat, 100% = full detail).",
        "Preserve original hue variation (ores and accents stay distinct).",
        "0% uses the target lightness; 100% preserves each texture's lightness."};

    static final String TURNING = "Turning";
    static final String TURNING_TIP = "Rotate the sky around the celestial pole (0% stops rotation).";
    static final String TURNING_SPEED = "Speed";
    static final String TURNING_SPEED_TIP = "Full rotations per Minecraft day (20 minutes) at 100%. 1x matches sun and moon speed.";
    static final String TURNING_FOLLOW = "Follow time";
    static final String TURNING_FOLLOW_TIP = "Sync sky rotation with world time instead of running continuously in real time.";
    static final String POLE_HEIGHT = "Pole height";
    static final String POLE_HEIGHT_TIP = "Angle of the rotation pole above the horizon (0 = horizon, 90 = zenith).";
    static final String DIRECTION = "Direction";
    static final String POLE = "Pole";
    static final String POLE_TIP = "Compass heading of the rotation pole (0 = north, 90 = east).";
    static final String TRAILS = "Trails";
    static final String TRAILS_TIP = "Arc length in degrees for star trails (0 disables trails).";
    static final String TRAIL_LIGHT = "Trail light";
    static final String TRAIL_LIGHT_TIP = "Brightness of star trails.";

    /** The turning of a sky, such as "Turning 50%", or "Off". */
    static String turning(SkyTurning t) {
        return t.turns() ? "Turning " + t.amount() + "%" : "Off";
    }

    static String direction(SkyTurning.Direction d) {
        return d == SkyTurning.Direction.REVERSE ? "Reverse" : "Normal";
    }

    static String directionTip(SkyTurning.Direction d) {
        return d == SkyTurning.Direction.REVERSE ? "The sky turns the other way: up in the west and down in the east"
                : "The sky turns as the sun does: up in the east and down in the west";
    }

    static String axis(Transform.Axis a) {
        switch (a) {
            case YAW: return "Turn";
            case PITCH: return "Tilt";
            case ROLL: return "Roll";
            default: return "Size";
        }
    }

    static String axisTip(Transform.Axis a) {
        switch (a) {
            case YAW: return "Turn: the compass direction of the layer center. 0 is north, 90 is east.";
            case PITCH: return "Tilt: the height of the layer center above the horizon. 90 is the top of the sky.";
            case ROLL: return "Roll: turns the layer around its center.";
            default: return "Size: 100% is the normal size.";
        }
    }

    static String team(TeamColor c) {
        String words = c.key().replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    static String who(Teams.Who w) {
        switch (w) {
            case OTHERS: return "Not me";
            case ENEMIES: return "Enemies";
            default: return "All";
        }
    }

    static String whoTip(Teams.Who w) {
        switch (w) {
            case OTHERS: return "Every player but you";
            case ENEMIES: return "Players whose team color is not your team color";
            default: return "Every player, you too";
        }
    }

    static String part(Teams.Part p) {
        switch (p) {
            case SKIN: return "Skin";
            case ARMOR: return "Armor";
            default: return "Cape";
        }
    }

    static String partTip(Teams.Part p) {
        switch (p) {
            case SKIN: return "Team look on skins";
            case ARMOR: return "Team look on armor and elytra";
            default: return "Team look on capes, and on elytra that show the cape";
        }
    }

    /** The team filter in short, such as "Enemies, no cape". */
    static String teamFilter(Teams t) {
        StringBuilder s = new StringBuilder(who(t.who()));
        for (Teams.Part p : Teams.Part.values()) if (!t.has(p)) s.append(", no ").append(p.key());
        return s.toString();
    }

    static String toggle(Toggle t) {
        switch (t) {
            case FULLBRIGHT: return "Fullbright";
            case SHADING: return "Shading";
            case FOLIAGE: return "Foliage";
            case ARMOR: return "Player armor";
            case CAPE: return "Player cape";
            case NAME_TAGS: return "Player name tags";
            case TITLES: return "Titles";
            case ACTION_BAR: return "Action bar";
            case BOSS_BARS: return "Boss bars";
            case SCOREBOARD: return "Scoreboard";
            default: return "Entity shadows";
        }
    }

    static String explain(Toggle t) {
        switch (t) {
            case FULLBRIGHT: return "Maximum brightness everywhere, removing darkness in caves and at night.";
            case SHADING: return "Smooth lighting and directional block face shading.";
            case FOLIAGE: return "Show or hide grass, flowers, ferns, and vines.";
            case ARMOR: return "Show or hide armor, elytra, and blocks or items on players' heads.";
            case CAPE: return "Show or hide capes worn by players.";
            case NAME_TAGS: return "Show or hide the names and scores above players.";
            case TITLES: return "Show or hide the big text in the middle of the screen.";
            case ACTION_BAR: return "Show or hide the messages above the hotbar. Item names stay.";
            case BOSS_BARS: return "Show or hide the bars at the top of the screen.";
            case SCOREBOARD: return "Show or hide the list at the right edge of the screen.";
            default: return "Circular drop shadows beneath mobs and players.";
        }
    }
}
