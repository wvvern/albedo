package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.ServerRule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.sky.SkyBaker;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.texture.BitAtlases;
import dev.albedo.core.texture.Cracks;
import dev.albedo.core.texture.Layout;
import dev.albedo.core.texture.TeamTextures;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;

import java.io.File;
import java.io.IOException;
import java.util.BitSet;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public final class Albedo {
    public static final String MOD_ID = "albedo";
    public static final String NAME = "Albedo";
    private static final String MESSAGE_PREFIX = NAME + ": ";
    private static final int SLOW_TICK_INTERVAL = 20;
    /** The ticks without a change after which the world takes what the menu shows, so that a moving slider does not paint each step. */
    private static final int SETTLE_TICKS = 3;
    private static final int SKY_WIDTH = 2048, SKY_HEIGHT = 1024;
    private static final int COLORMAP_SIZE = 256;

    private static volatile Albedo instance;

    private final Platform platform;
    private final ConfigFile file;
    private final HotKeys hotKeys = new HotKeys();
    private volatile Config config;
    private boolean unsaved;
    /** The stored profile that the menu deleted or renamed, for Undo. */
    private Profile replaced;
    private volatile Config effective;
    private volatile Policy policy = Policy.DISABLED;
    /** Whether a menu changes the settings, so that the world takes them only when they rest for {@link #SETTLE_TICKS}. */
    private boolean held;
    /** The ticks until the world takes the settings of the menu, or 0 when it has them. */
    private int settling;
    /** Whether the resources must reload when the menu is gone. */
    private boolean reloadDue;
    /** Whether the menu showed something that the file does not have. */
    private boolean unkept;
    /** Whether a screen was open at the last tick. */
    private boolean screenOpen;
    /** Whether a switch on a screen changed the settings, which the world then takes as from a menu until no screen is open. */
    private boolean heldByScreen;
    private final Store<Config> settings = Store.of(new Settings<Config>() {
        @Override public Config now() { return effective; }

        @Override public void show(Config next) { Albedo.this.show(next); }

        @Override public boolean keep() { return Albedo.this.keep(); }

        @Override public void left() { Albedo.this.left(); }
    });
    private final ServerVisit visit = new ServerVisit();
    private final TextureStore store = new TextureStore();
    private final SkyBaker skyBaker;

    private int ticks;
    // Set when a worker thread loads a texture during a policy change so the next client tick repaints it.
    private volatile boolean stale;
    private volatile boolean chromaGpuRunning = true;
    private final AtomicInteger transformedSinceSummary = new AtomicInteger();
    private long loggedDownloadedBytes;

    private Albedo(Platform platform) {
        this.platform = platform;
        this.file = new ConfigFile(platform);
        DevMode.install(this);
        this.skyBaker = new SkyBaker(SKY_WIDTH, SKY_HEIGHT, e -> platform.warn("Cannot make the custom sky", e));
    }

    public static synchronized Albedo init(Platform platform) {
        if (instance == null) {
            Albedo albedo = new Albedo(platform);
            albedo.setConfig(albedo.file.loadOrCreate());
            instance = albedo;
            platform.info(NAME + " ready on " + platform.describe() + ", " + albedo.config.state());
        }
        return instance;
    }

    public static Albedo get() {
        return instance;
    }

    public static Policy currentPolicy() {
        Albedo albedo = instance;
        return albedo == null ? Policy.DISABLED : albedo.policy;
    }

    /** Active config with any server-rule or per-visit override applied. */
    public Config config() { return effective; }

    /** Every change of the player goes through here, so that Undo takes it back. */
    public Store<Config> settings() { return settings; }

    /** Settings with other rules than now, in the state that the rule of this server gives them, as the world will show them. */
    public Config withRuledState(Config next) {
        String host = visit.host();
        if (host == null || Objects.equals(next.serverRule(host), effective.serverRule(host))) return next;
        return visit.byRule(next.withState(config.state()));
    }

    /** Pictures of the loaded textures. */
    public Thumbnails thumbnails() {
        return new Thumbnails(store, platform::texture, e -> platform.warn("Cannot read a texture for the menu", e));
    }

    /** Persisted config without per-visit server overrides. */
    public Config storedConfig() { return config; }

    /** Whether the last save failed, so that the settings last only until the game quits. */
    public boolean unsaved() { return unsaved; }

    public String server() { return visit.host(); }

    private void update() {
        effective = visit.effective(config);
        if (held) settling = SETTLE_TICKS;
        else takePolicy();
    }

    private void takePolicy() {
        policy = Policy.of(effective);
        skyBaker.request(policy.skyDesign());
    }

    public static SkyImage skyImage() {
        Albedo albedo = instance;
        return albedo == null || albedo.policy.skyStyle() != Policy.SkyStyle.LAYERS ? null : albedo.skyBaker.image();
    }

    public Platform platform() { return platform; }

    /**
     * Keeps the original of a freshly loaded texture and changes the image in place.
     *
     * @param location "minecraft:textures/block/stone.png" or a sprite name with its folder ("minecraft:block/stone")
     * @param upload how a later repaint writes into the texture, or null for a copy that only gets changed
     * @return true if the image was changed
     */
    public static boolean processTexture(String location, PixelBuffer image, TextureStore.Upload upload) {
        Albedo albedo = instance;
        if (albedo == null || albedo.store.repainting()) return false;
        try {
            Policy policy = albedo.policy;
            Layout layout = Layout.of(location);
            List<Appearance> looks = layout.looks(policy);
            boolean kept = albedo.store.record(location, layout, image, upload, looks);
            // The client thread can apply a new policy while a worker thread loads this texture with the old one.
            if (albedo.policy != policy) {
                albedo.store.invalidate(location);
                albedo.stale = true;
            }
            // The GPU pass has texels only for a kept texture, so a texture over the budget gets no Chroma.
            boolean changed = layout.paint(looks, image, kept && upload.gpuHue());
            if (changed) albedo.transformedSinceSummary.incrementAndGet();
            return changed;
        } catch (RuntimeException e) {
            albedo.platform.warn("Cannot change texture " + location, e);
            return false;
        }
    }

    /**
     * Changes a biome colormap in the ARGB array that the game reads by reference, now and on each repaint.
     *
     * @param name the name of the colormap, such as "grass" or "foliage"
     */
    public static void processColormap(String name, int[] pixels) {
        if (pixels != null && pixels.length == COLORMAP_SIZE * COLORMAP_SIZE) {
            processTexture("minecraft:textures/colormap/" + name + ".png", new PixelBuffer.Heap(COLORMAP_SIZE, COLORMAP_SIZE, pixels),
                    TextureStore.intoArray(pixels));
        }
    }

    public static void forgetTexture(String location) {
        Albedo albedo = instance;
        if (albedo != null) albedo.store.forget(location);
    }

    /** True on the thread of a running repaint, where load hooks must skip their work. */
    public static boolean repainting() {
        Albedo albedo = instance;
        return albedo != null && albedo.store.repainting();
    }

    public static int texturePaints() {
        Albedo albedo = instance;
        return albedo == null ? 0 : albedo.store.paints();
    }

    /** Writes one frame of GPU Chroma texels into {@code out}; returns false if the sprite has no GPU Chroma. */
    public static boolean chromaTexels(String location, int w, int h, int[] out) {
        Albedo albedo = instance;
        return albedo != null && albedo.store.chromaTexels(location, w, h, out);
    }

    /** Keeps the particle atlases of an adapter up to date, on the render thread before the frame draws anything. */
    public static <A> void updateBits(BitAtlases<A> bits, Supplier<? extends Map<Object, ? extends A>> atlases) {
        Albedo albedo = instance;
        if (albedo != null) bits.update(albedo.policy, albedo.store, atlases, albedo.platform::warn);
    }

    /** Moves the Chroma colors of the cracks in the world, on the render thread before the frame draws anything. */
    public static void moveCracks(Cracks cracks, BitSet stages) {
        Albedo albedo = instance;
        if (albedo == null || !albedo.chromaGpuRunning) return;
        try {
            cracks.move(albedo.store, stages);
        } catch (Exception e) {
            albedo.platform.warn("Cannot move the colors of the cracks. Chroma stands still.", e);
            albedo.chromaGpu(false);
        }
    }

    /** Keeps the team copies of an adapter up to date, on the render thread before the frame draws anything. */
    public static void updateTeams(TeamTextures<?> copies) {
        Albedo albedo = instance;
        if (albedo != null) copies.update(albedo.policy.teams(), System.currentTimeMillis(), albedo.platform::warn);
    }

    /**
     * The texture to draw in place of one that a player wears, only for this draw, or null to draw the texture of the game.
     *
     * @param location the name that {@link #processTexture} got for the texture, where any other texture gives null
     * @param team the result of {@link Teams#shown} for the player
     */
    public static <T> T teamTexture(TeamTextures<T> copies, String location, TeamColor team) {
        Albedo albedo = instance;
        return team == null || albedo == null ? null : copies.get(albedo.store, location, team);
    }

    public void chromaGpu(boolean running) {
        if (running == chromaGpuRunning) return;
        chromaGpuRunning = running;
        store.invalidateGpuHue();
        stale = true;
    }

    public boolean chromaGpuRunning() {
        return chromaGpuRunning;
    }

    public boolean chromaCanMove(Category category) {
        // All versions can move it on signs, and old ones load a sign only when they draw the first one.
        return category.hasChroma() && (!chromaGpuRunning || category == Category.DECORATIONS || store.movingChroma(category));
    }

    public void frameDrawn(double seconds) {
        DevMode.hooks().frame(seconds);
    }

    public Map<String, Integer> catalog(Category category) {
        return store.catalog(category);
    }

    /** The textures of a catalog that its look does not reach: the items and blocks of the particles without {@link CategorySettings#itemBits}. */
    public Set<String> idle(Category category, CategorySettings settings) {
        return category == Category.PARTICLES && !settings.itemBits() ? store.itemBits().keySet() : Collections.<String>emptySet();
    }

    public void clientTick(boolean screenOpen) {
        this.screenOpen = screenOpen;
        if (heldByScreen && !screenOpen) {
            heldByScreen = false;
            left();
        }
        watchServer();
        if (!held && config.keys().hasOwnMenuKey()) moveMenuKey();
        for (Config.KeyBinds.Action a : hotKeys.pressed(config.keys(), key -> !screenOpen && platform.isKeyDown(key))) {
            if (a == Config.KeyBinds.Action.TOGGLE) toggle();
            else cycleProfile();
        }

        if (++ticks % SLOW_TICK_INTERVAL == 0) {
            logSummary();
            if (file.changedOnDisk()) {
                Policy before = policy;
                if (reload()) {
                    int problems = file.problems();
                    showMessage("config reloaded" + (problems == 0 ? "" : ", settings not understood: " + problems + " (see the log)"));
                    refresh(before);
                }
            }
        }
        if (settling > 0 && --settling == 0) {
            if (waitsForSky()) settling = 1;
            else settle();
        }
        if (stale) refresh(policy);
        DevMode.hooks().tick();
    }

    /** Until version 1.0.1 the menu had a key of its own in the settings file. */
    private void moveMenuKey() {
        String key = Keys.idOf(config.keys().settings);
        if (key == null) return;
        platform.takeMenuKey(key);
        apply(config.withKeys(config.keys().withoutOwnMenuKey()));
    }

    private void logSummary() {
        int transformed = transformedSinceSummary.getAndSet(0);
        if (transformed > 0) {
            platform.info("Changed " + transformed + " textures with profile '" + config().activeProfileName() + "'");
        }
        long downloaded = store.downloadedBytes();
        if (downloaded != loggedDownloadedBytes) {
            loggedDownloadedBytes = downloaded;
            platform.info("Keeps " + (downloaded + 1023) / 1024 + " KiB of downloaded skins, capes and elytra");
        }
    }

    private void showMessage(String text) {
        platform.showMessage(MESSAGE_PREFIX + text);
    }

    /** Whether Albedo wrote the line above the hotbar, which shows even while the profile hides the action bar, because it answers the player. */
    public static boolean isOwnMessage(String text) {
        return text != null && text.startsWith(MESSAGE_PREFIX); // other mods clear the line with null
    }

    public void toggle() { turn(!effective.enabled()); }

    public void turn(boolean on) { choose(new Config.State(on, effective.activeProfileName())); }

    private void cycleProfile() { choose(new Config.State(true, effective.profileNameAt(1))); }

    /** One step for Undo, which the world takes at once unless the menu is open. */
    private void choose(Config.State next) {
        boolean open = held;
        Config.State before = effective.state();
        settings.edit(now -> now.withState(next));
        if (unsaved) showMessage("settings not saved (see the log)");
        else if (!effective.state().equals(before)) showMessage(effective.state().toString());
        if (open) return;
        // A switch in a menu of another mod does not tell when its menu is gone, and a reload now would take the mouse from it.
        if (screenOpen && held) {
            keep();
            heldByScreen = true;
        } else {
            left();
        }
    }

    public RefreshResult apply(Config next) {
        return apply(next, null);
    }

    /** Applies {@code next} (and an optional per-visit {@code chosen} state on ruled servers) and refreshes the world. */
    public RefreshResult apply(Config next, Config.State chosen) {
        Config before = effective, previous = config;
        Config saved = chosen == null ? next : visit.choose(next, chosen);
        // The same settings can come without what the file keeps for a newer version.
        if (saved.equals(previous)) saved = previous;
        Policy old = policy;
        setConfig(saved);
        if (!unsaved && !unkept && effective.equals(before) && saved.equals(previous)) return RefreshResult.painted(0, false, 0);
        if (!save()) showMessage("settings not saved (see the log)");
        else if (!effective.state().equals(before.state())) showMessage(effective.state().toString());
        return refresh(old);
    }

    private boolean save() {
        unsaved = !file.save(config);
        unkept = false;
        if (!unsaved) setConfig(ConfigCodec.settled(config));
        return !unsaved;
    }

    /**
     * Takes settings that a menu made from {@link #config}, as often as a slider moves: nothing is saved before {@link #keep}, and the
     * world takes them a moment after the last move.
     */
    public void show(Config next) {
        if (next.equals(effective)) return;
        held = true;
        unkept = true;
        Config.State stored = config.state(), shown = next.state();
        // A rename of the shown profile also renames the stored one when they are the same profile.
        if (!next.profiles().containsKey(stored.profile) && stored.profile.equals(effective.activeProfileName())) {
            replaced = config.activeProfile();
            stored = new Config.State(stored.enabled, next.activeProfileName());
        } else if (replaced != null && !config.profiles().containsKey(replaced.name()) && replaced.equals(next.profiles().get(replaced.name()))) {
            // Undo brought the stored profile back.
            stored = new Config.State(stored.enabled, replaced.name());
            replaced = null;
        }
        // The on or off state and the profile go into the file only if the player changed them, because a server can have its own.
        Config saved = next.withState(stored);
        setConfig(visit.effective(saved).state().equals(shown) ? saved : visit.choose(saved, shown));
    }

    /** Saves what the menu shows, and returns whether the file has it now. */
    public boolean keep() {
        return !unkept && !unsaved || save();
    }

    /** The menu is gone, for whatever reason: the world takes what it does not have yet. */
    public RefreshResult left() {
        if (unkept) save();
        if (!held) return RefreshResult.painted(0, false, 0);
        held = false;
        RefreshResult result = settling > 0 ? settle() : RefreshResult.painted(0, false, 0);
        if (reloadDue && result.outcome != RefreshResult.Outcome.RELOADED) platform.reloadResources();
        reloadDue = false;
        return result;
    }

    /** Whether the first bake of a custom sky still runs, so that the sky of before stays until then and not the one of the game. */
    private boolean waitsForSky() {
        SkyDesign next = Policy.of(effective).skyDesign();
        if (next == null) return false;
        skyBaker.request(next);
        return skyBaker.waits();
    }

    private RefreshResult settle() {
        settling = 0;
        Policy old = policy;
        takePolicy();
        return refresh(old);
    }

    private void watchServer() {
        String host = ServerRule.host(platform.currentServer());
        String now = host.isEmpty() ? null : host;
        Config.State before = effective.state();
        Policy old = policy;
        if (!visit.join(now)) return;
        update();
        Config.State after = effective.state();
        if (after.equals(before)) return;
        // On leave there is no player to show a message to.
        if (now != null) showMessage(after + " on " + now);
        else platform.info("Left the server, " + after);
        refresh(old);
    }

    private RefreshResult refresh(Policy old) {
        if (old == policy && !stale) return RefreshResult.painted(0, false, 0);
        // Clear before reading policy so any texture recorded concurrently sets stale again.
        stale = false;
        Policy now = policy;
        RefreshResult result = paint(old, now);
        String line = result.describe();
        if (result.outcome == RefreshResult.Outcome.RELOADED) {
            platform.warn(line, null);
            // A reload takes the mouse from the menu, so there is one for all changes when the menu is gone.
            if (held) reloadDue = true;
            else platform.reloadResources();
        } else if (line != null) {
            platform.info(line);
        }
        return result;
    }

    private RefreshResult paint(Policy old, Policy now) {
        if (!store.complete() && !old.sameTextures(now)) {
            return RefreshResult.reloaded("the resource packs have more textures than the mod keeps");
        }
        long start = System.nanoTime();
        TextureStore.Result r;
        boolean flushed;
        try {
            r = store.repaint(now);
        } finally {
            flushed = platform.finishRepaint();
        }
        if (r.needReload > 0) return RefreshResult.reloaded(r.needReload + " textures cannot be repainted");
        if (r.seeThrough > 0) return RefreshResult.reloaded(r.seeThrough + " signs become see-through");
        if (!flushed) return RefreshResult.reloaded("the repainted textures cannot be sent to the GPU");
        boolean meshes = !old.sameMeshes(now);
        if (meshes) platform.rebuildChunks();
        return RefreshResult.painted(r.repainted, meshes, (System.nanoTime() - start) / 1000000);
    }

    private void setConfig(Config c) {
        config = c;
        update();
    }

    private boolean reload() {
        try {
            setConfig(file.load());
            unsaved = unkept = false;
            return true;
        } catch (IOException | RuntimeException e) {
            file.warnInvalid(e);
            showMessage("config error - " + e.getMessage());
            return false;
        }
    }

    /** The profile in the text of a profile file, where the log names what this version does not understand. */
    public Profile importProfile(String json) {
        Set<String> problems = new LinkedHashSet<String>();
        Profile p = ConfigCodec.decodeProfileFile(json, problems::add);
        file.warnNotUnderstood("the imported profile", problems);
        return p;
    }

    public File exportProfile(Profile p) throws IOException {
        String json = ConfigCodec.encodeProfileFile(p);
        File out = file.exportProfile(p.name(), json);
        platform.setClipboard(json);
        return out;
    }
}
