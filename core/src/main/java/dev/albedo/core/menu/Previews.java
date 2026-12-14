package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.texture.Thumbnail;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** All pictures of the menu, from the loaded textures of the game in the look of the profile. They stay between two visits. */
final class Previews {
    /** Which textures stand for a category, with the names of all versions; a name that the game does not have is left out. */
    private static final Map<Category, List<String>> SHOWN = new EnumMap<Category, List<String>>(Category.class);

    static {
        show(Category.BLOCKS, "grass_block_side grass_side stone dirt oak_planks planks_oak oak_log log_oak oak_leaves leaves_oak spruce_leaves "
                + "leaves_spruce birch_leaves leaves_birch white_wool wool_colored_white blue_wool wool_colored_blue red_wool wool_colored_red "
                + "gray_wool wool_colored_gray bricks brick cobblestone sand end_stone diamond_ore obsidian bookshelf tnt_side glass poppy "
                + "flower_rose dandelion flower_dandelion gold_block iron_block");
        show(Category.FLUIDS, "water_still lava_still");
        show(Category.BLOCK_ENTITIES, "chest/normal chest/trapped chest/ender chest/christmas bed/red bed/blue");
        show(Category.DECORATIONS, "signs/oak oak_sign sign signs/spruce spruce_sign signs/birch birch_sign item_frame itemframe_background "
                + "painting/kebab kebab painting/alban alban painting/bomb bomb painting/plant plant");
        show(Category.BLOCK_BREAKING, "destroy_stage_1 destroy_stage_3 destroy_stage_5 destroy_stage_7 destroy_stage_9");
        show(Category.ITEMS, "diamond_sword iron_sword bow bow_standby arrow golden_apple apple_golden apple ender_pearl diamond emerald "
                + "iron_ingot gold_ingot stick fishing_rod fishing_rod_uncast diamond_pickaxe iron_pickaxe blaze_powder bread cookie book "
                + "book_normal compass_00 compass cooked_beef beef_cooked fire_charge fireball snowball egg shears");
        show(Category.PARTICLES, "flame soul_fire_flame critical_hit enchanted_hit heart angry glint note bubble lava effect_5 big_smoke_3 "
                + "goldheart_0 damage");
        show(Category.ENTITIES, "zombie/zombie zombie/husk zombie/drowned skeleton/skeleton skeleton/stray skeleton/wither_skeleton "
                + "creeper/creeper");
        show(Category.PLAYERS, "player/wide/steve steve player/slim/alex alex player/wide/kai player/slim/noor player/wide/zuri "
                + "player/slim/makena player/slim/sunny player/wide/efe player/wide/ari");
    }

    /** An exception can have thousands of textures, and no picture has room for more. */
    private static final int MOST = 200;

    private final Thumbnails textures;
    private final Supplier<Profile> now;
    /** The thread of the previews, for which the menu can wait, and the one of all that takes longer. */
    private final Executor quick, worker;
    private final Consumer<Throwable> errors;
    private final Map<Category, TextureView> places = new EnumMap<Category, TextureView>(Category.class);
    private final TextureView teams;
    private final SkyView sky;
    private final Icons icons;
    private TextureView some;
    private Category someOf;
    private List<String> someIds;

    Previews(Thumbnails textures, Supplier<Profile> now, Consumer<Throwable> errors) {
        this(textures, now, worker("albedo-previews", Thread.NORM_PRIORITY), worker("albedo-pictures", Thread.MIN_PRIORITY),
                worker("albedo-skies", Thread.MIN_PRIORITY), errors);
    }

    private Previews(Thumbnails textures, Supplier<Profile> now, Executor quick, Executor worker, ScheduledExecutorService ahead,
            Consumer<Throwable> errors) {
        this(textures, now, quick, worker, ahead, r -> ahead.schedule(r, 1, TimeUnit.SECONDS), errors);
    }

    /**
     * @param ahead the thread that prepares skies
     * @param later the same thread, about a second later
     * @param errors receives what goes wrong on the threads of the pictures
     */
    Previews(Thumbnails textures, Supplier<Profile> now, Executor quick, Executor worker, Executor ahead, Executor later,
            Consumer<Throwable> errors) {
        this.textures = textures;
        this.now = now;
        this.quick = quick;
        this.worker = worker;
        this.errors = errors;
        for (Category c : SHOWN.keySet()) places.put(c, view(p -> pictures(p, c, SHOWN.get(c))));
        teams = view(this::players);
        sky = new SkyView(now, textures, quick, worker, ahead, later, errors);
        icons = new Icons(now, textures, worker, errors);
    }

    private static void show(Category c, String words) {
        List<String> out = new ArrayList<String>();
        for (String s : words.split(" ")) out.add("minecraft:" + s);
        SHOWN.put(c, Collections.unmodifiableList(out));
    }

    private TextureView view(Function<Profile, List<Thumbnail>> of) { return new TextureView(now, textures::stamp, of, quick, errors); }

    /** The textures that stand for a category. */
    Block place(Category c) { return places.get(c).block(); }

    /** The textures of an exception. */
    Block exception(Category c, List<String> ids) {
        if (c != someOf || !ids.equals(someIds)) {
            List<String> first = new ArrayList<String>(ids.subList(0, Math.min(MOST, ids.size())));
            some = view(p -> pictures(p, c, first));
            someOf = c;
            someIds = ids;
        }
        return some.block();
    }

    /** A player for each team that has a color. */
    Block teams() { return teams.block(); }

    Block sky() { return sky.block(); }

    Icons icons() { return icons; }

    private List<Thumbnail> pictures(Profile p, Category c, List<String> ids) {
        Policy policy = Policy.of(p);
        List<Thumbnail> out = new ArrayList<Thumbnail>();
        for (String id : ids) {
            Thumbnail t = c == Category.BLOCK_BREAKING ? textures.cracked(policy, id) : textures.picture(policy, c, id);
            if (t != null && t.filled() > 0) out.add(t);
        }
        return out;
    }

    private List<Thumbnail> players(Profile p) {
        Teams now = p.get(Category.PLAYERS).teams();
        Policy policy = Policy.of(p);
        List<String> skins = new ArrayList<String>();
        for (String id : SHOWN.get(Category.PLAYERS)) if (textures.picture(policy, Category.PLAYERS, id) != null) skins.add(id);
        List<Thumbnail> out = new ArrayList<Thumbnail>();
        for (TeamColor c : TeamColor.values()) {
            if (skins.isEmpty() || !now.has(c)) continue;
            String skin = skins.get(out.size() % skins.size());
            out.add(now.has(Teams.Part.SKIN) ? textures.player(skin, now.lookOf(c)) : textures.picture(policy, Category.PLAYERS, skin));
        }
        return out;
    }

    private static ScheduledExecutorService worker(String name, int priority) {
        ScheduledThreadPoolExecutor pool = new ScheduledThreadPoolExecutor(1, r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            t.setPriority(priority);
            return t;
        });
        pool.setKeepAliveTime(30, TimeUnit.SECONDS);
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}
