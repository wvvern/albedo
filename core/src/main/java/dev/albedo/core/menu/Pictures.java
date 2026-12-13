package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.texture.Thumbnails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

/** The pictures at the top of the pages, from the loaded textures of the game in the look of a profile. */
public final class Pictures {
    /** Which textures stand for a category, with the names of all versions; a name that the game does not have is left out. */
    private static final Map<Category, List<String>> SHOWN = new EnumMap<Category, List<String>>(Category.class);
    private static final List<String> SKINS = names("player/wide/steve player/slim/alex player/wide/zuri player/slim/makena player/wide/efe "
            + "player/slim/noor player/wide/kai player/slim/sunny player/wide/ari steve alex");
    /** A moving sky has 20 steps in a second, as the turning of the sky is slow. */
    private static final double STEPS = 20;

    static {
        SHOWN.put(Category.FLUIDS, names("water_still lava_still water_flow lava_flow"));
        SHOWN.put(Category.BLOCK_ENTITIES, names("chest/normal chest/ender bed/red chest/trapped bed/blue shulker/shulker bed/white"
                + " decorated_pot/decorated_pot_side"));
        SHOWN.put(Category.DECORATIONS, names("signs/oak oak_sign sign painting/kebab kebab item_frame itemframe_background map_background "
                + "wanderer signs/spruce spruce_sign alban bomb plant"));
        SHOWN.put(Category.BLOCK_BREAKING, names("destroy_stage_0 destroy_stage_1 destroy_stage_2 destroy_stage_3 destroy_stage_4 "
                + "destroy_stage_5 destroy_stage_6 destroy_stage_7 destroy_stage_8 destroy_stage_9"));
        SHOWN.put(Category.ITEMS, names("diamond_sword bow bow_standby arrow golden_apple apple_golden ender_pearl diamond emerald gold_ingot "
                + "iron_ingot stick shears iron_sword iron_pickaxe diamond_pickaxe blaze_powder fire_charge fireball snowball egg "
                + "compass_00 clock_00 bread apple redstone coal book"));
        SHOWN.put(Category.PARTICLES, names("flame heart critical_hit generic_5 note lava splash_3 enchanted_hit bubble angry glint effect_4 spark_7 "
                + "generic_7 explosion_4 sweep_2"));
        SHOWN.put(Category.ENTITIES, names("creeper/creeper zombie/zombie skeleton/skeleton spider/spider enderman/enderman villager/villager "
                + "iron_golem/iron_golem iron_golem pig/pig pig/temperate_pig pig/pig_temperate cow/cow cow/temperate_cow cow/cow_temperate blaze "
                + "blaze/blaze witch witch/witch"));
    }

    private final Thumbnails textures;
    private final Scenes scenes;
    private final Executor worker;
    private final Consumer<Throwable> errors;
    private final Skyline skies = new Skyline();
    private final Photos photos;
    private final Map<Category, Picture> walls = new EnumMap<Category, Picture>(Category.class);
    private final Picture scene, world, teams, sky, skyColor;

    /** @param errors receives what goes wrong on the thread of the pictures */
    public Pictures(Thumbnails textures, Photos.Reader reader, Consumer<Throwable> errors) {
        this(textures, reader, worker(), errors);
    }

    Pictures(Thumbnails textures, Photos.Reader reader, Executor worker, Consumer<Throwable> errors) {
        this.textures = textures;
        this.worker = worker;
        this.errors = errors;
        this.scenes = new Scenes(textures, skies);
        this.photos = new Photos(reader, worker, errors);
        scene = new Picture(this, worker, (p, size, t) -> scenes.blocks(p, size));
        world = new Picture(this, worker, (p, size, t) -> scenes.world(p, size));
        teams = new Picture(this, worker, (p, size, t) -> wall(size.w, size.h, teamPlayers(p)));
        sky = new Picture(this, worker, (p, size, t) -> skies.around(textures, p, size.w, size.h));
        skyColor = new Picture(this, worker, (p, size, t) -> skies.average(p.get(Category.SKY).sky()));
        for (Category c : Places.ALL) walls.put(c, picture(p -> shown(p, c)));
    }

    int stamp() { return textures.stamp(); }

    void failed(Throwable e) { errors.accept(e); }

    public Photos photos() { return photos; }

    /** A cut through a small world under the sky, where a block is 16 units wide. */
    public Picture blocks() { return scene; }

    /** A cave, plants and two players, with what the switches of the page World leave of them. */
    public Picture world() { return world; }

    /** Players side by side in the colors of their teams, 16 by 32 pixels each. */
    public Picture teams() { return teams; }

    /** The textures that stand for a category in rows, 16 by 16 pixels each, or the players with 16 by 32. */
    public Picture wall(Category c) { return walls.get(c); }

    /** Some textures in rows, for the page of an exception, which asks for a new picture when the list changes. */
    public Picture wall(Category c, Collection<String> ids) {
        List<String> all = new ArrayList<String>(ids);
        return picture(p -> tiles(p, c, all));
    }

    /** The whole sky from north to north, down to the horizon or to the ground below; it moves when the sky turns. */
    public PixelBuffer.Heap sky(Profile p, int w, int h) {
        boolean moves = p.get(Category.SKY).style() == Appearance.Mode.LAYERS && p.get(Category.SKY).sky().turning().turns();
        return sky.of(p, w, h, 1, moves ? (long) (SkyClock.longSeconds() * STEPS) : 0);
    }

    /** The average color of the layers of the sky as one pixel, or null until it is ready. */
    PixelBuffer.Heap skyColor(Profile p) { return skyColor.of(p, 1, 1); }

    /** A still picture of a sky in the size of a card, for a list of skies; null until it is ready. */
    public PixelBuffer.Heap card(SkyDesign design) { return skies.card(design, worker, errors); }

    private Picture picture(Function<Profile, List<PixelBuffer.Heap>> tiles) {
        return new Picture(this, worker, (p, size, t) -> wall(size.w, size.h, tiles.apply(p)));
    }

    private List<PixelBuffer.Heap> shown(Profile p, Category c) {
        List<String> names = c == Category.PLAYERS ? SKINS : SHOWN.get(c);
        if (names == null) return Collections.emptyList();
        List<String> free = new ArrayList<String>();
        for (String id : names) if (Exceptions.owner(p, c, id) == null) free.add(id);
        List<PixelBuffer.Heap> out = tiles(p, c, free);
        return out.isEmpty() ? tiles(p, c, names) : out;
    }

    private List<PixelBuffer.Heap> tiles(Profile p, Category c, List<String> ids) {
        Policy policy = Policy.of(p);
        PixelBuffer.Heap stone = c == Category.BLOCK_BREAKING ? textures.picture(policy, Category.BLOCKS, "minecraft:stone") : null;
        List<PixelBuffer.Heap> out = new ArrayList<PixelBuffer.Heap>();
        for (String id : ids) {
            PixelBuffer.Heap img = textures.picture(policy, c, id);
            if (img == null) continue;
            out.add(stone == null ? img : Scenes.put(img, stone.copy(), 0, 0, 1));
        }
        return out;
    }

    private List<PixelBuffer.Heap> teamPlayers(Profile p) {
        Teams teams = p.get(Category.PLAYERS).teams();
        Policy policy = Policy.of(p);
        List<String> skins = new ArrayList<String>();
        for (String id : SKINS) if (textures.picture(policy, Category.PLAYERS, id) != null) skins.add(id);
        List<PixelBuffer.Heap> out = new ArrayList<PixelBuffer.Heap>();
        for (TeamColor c : TeamColor.values()) {
            if (skins.isEmpty()) break;
            boolean painted = teams.isOn() && teams.has(c) && teams.has(Teams.Part.SKIN);
            out.add(textures.player(policy, skins.get(c.ordinal() % skins.size()), painted ? teams.lookOf(c) : null));
        }
        return out;
    }

    /** Each row starts with another picture, so that no column has the same ones. */
    static PixelBuffer.Heap wall(int w, int h, List<PixelBuffer.Heap> tiles) {
        PixelBuffer.Heap out = new PixelBuffer.Heap(w, h);
        if (tiles.isEmpty()) return out;
        int tw = tiles.get(0).width(), th = tiles.get(0).height(), n = (w + tw - 1) / tw, next = n % tiles.size() == 0 ? n + 3 : n;
        for (int r = 0; r * th < h; r++) {
            for (int i = 0; i < n; i++) Scenes.put(tiles.get((r * next + i) % tiles.size()), out, i * tw, r * th, 1);
        }
        return out;
    }

    private static List<String> names(String words) {
        List<String> out = new ArrayList<String>();
        for (String s : words.split(" ")) out.add("minecraft:" + s);
        return Collections.unmodifiableList(out);
    }

    private static Executor worker() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), r -> {
            Thread t = new Thread(r, "albedo-pictures");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}
