package dev.albedo.core.dev;

import dev.albedo.core.Albedo;
import dev.albedo.core.DevHooks;
import dev.albedo.core.DevMode;
import dev.albedo.core.Keys;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Platform;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.dev.HarnessQueue.Command;
import dev.albedo.core.dev.HarnessQueue.Outcome;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.ui.ScreenInput;
import dev.albedo.core.ui.ScriptPort;
import dev.albedo.core.ui.ScriptedInput;
import dev.albedo.settingsui.harness.MenuCommands;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

/**
 * Development harness, created only with {@code -Dalbedo.harness=<directory>}, that runs the lines of
 * {@code <dir>/commands.txt} so screenshots can be taken on a hidden desktop with no keyboard, mouse or sound.
 */
public final class Harness implements DevHooks {
    /** Receives the pixels of {@link HarnessHost#framePixels}. */
    public interface FramePixels {
        /** @param argb the ARGB pixels in rows from the top */
        void accept(int width, int height, int[] argb);
    }

    /** The draws of {@link HarnessHost#drawSharpSky}: the program and the term images of a sky, {@code repeat} times into an image of this size. */
    public static final class SkyDraw {
        /** The vertex and fragment shaders that draw the sky into the image for the classic GL programs. */
        public static final String CLASSIC_SHADER = "core/sky_equirect_classic";

        public final SkyImage sky;
        /** The block of the program for the draw, from {@link SkyProgram#block} or {@link SkyProgram#at}. */
        public final float[] block;
        public final int width;
        public final int height;
        public final int repeat;
        /** The sky directions of the corners of a camera view ({@code HarnessImages.viewCorners}), or null for the equirectangular image. */
        public final float[] view;

        public SkyDraw(SkyImage sky, float[] block, int width, int height, int repeat, float[] view) {
            this.sky = sky;
            this.block = block;
            this.width = width;
            this.height = height;
            this.repeat = repeat;
            this.view = view;
        }

        /**
         * Two triangles over the whole image as x, y, z, u and v for each vertex, with texture coordinates from the top left
         * corner, at the position 0 or at the sky direction of each corner of the {@link #view}.
         */
        public float[] quad() {
            float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}};
            int[] corner = {0, 1, 2, 0, 2, 3};
            float[] out = new float[uv.length * 5];
            for (int i = 0; i < uv.length; i++) {
                if (view != null) System.arraycopy(view, corner[i] * 3, out, i * 5, 3);
                out[i * 5 + 3] = uv[i][0];
                out[i * 5 + 4] = uv[i][1];
            }
            return out;
        }
    }

    private interface Verb {
        Outcome run(Harness harness, Command command);
    }

    /** A harness command that is done when it returns, which gets the text after its verb. */
    private interface Action {
        void run(Harness harness, String arg);
    }

    private static final String MOUSE_GRAB = "mouseGrab";
    private static final String[] HOSTS = {"dev.albedo.modern.ModernHarnessHost", "dev.albedo.legacy.LegacyHarnessHost"};
    /** The number of frames that {@code chromatime} measures. */
    private static final int CHROMA_FRAMES = 300;

    /** The smallest mean difference of a channel in 8-bit steps at which {@code framechanged} says that the frame changed. */
    static final double FRAME_CHANGE_LIMIT = 8.0;
    /** {@code color} counts the pixels this near to the color in 8-bit steps, and the color shows from this many pixels. */
    private static final int COLOR_STEP = 12, COLOR_PIXELS = 100;
    private static final Keys.Key LEFT_CONTROL = Keys.byName("LEFT_CONTROL"), RIGHT_CONTROL = Keys.byName("RIGHT_CONTROL");

    /** The commands by verb; a toggle key that is not a verb sets that toggle of the active profile. */
    private static final Map<String, Verb> VERBS = verbs();
    /** How long quit waits for screenshots that are still being written. */
    private static final long QUIT_WAIT_NANOS = 30_000_000_000L;

    private final File dir;
    private final Albedo albedo;
    private final Platform platform;
    private final HarnessHost host;
    private final HarnessQueue queue = new HarnessQueue();
    private final HarnessQueue.Runner runner;
    private final RealClick realClick = new RealClick();
    private final MenuCommands menu;
    private final UiScript ui = new UiScript(realClick);
    private final HarnessSkyChecks sky;
    private final SkyClockHold clock = new SkyClockHold();
    private final ChromaTiming chroma;
    /** Writes screenshots off the render thread, one at a time, so that frames in a row stay one frame apart. */
    private final ExecutorService shots = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "albedo-screenshot");
        thread.setDaemon(true);
        return thread;
    });
    /** Screenshots asked for and not yet written; quit waits for them, so that no screenshot of a suite is lost. */
    private final AtomicInteger shotsPending = new AtomicInteger();
    private long quitDeadline;
    private String lastStatus = "";
    /** The keys that {@code keydown} holds until {@code keyup}. */
    private final Set<Keys.Key> held = new HashSet<Keys.Key>();
    /** The middle of the frame of the last {@code keepframe}, which another thread gives. */
    private volatile int[] keptFrame;
    private final TeamPaints teamPaints = new TeamPaints();
    private int armoredPlayers;

    private Harness(File dir, Albedo albedo) {
        this.dir = dir;
        this.albedo = albedo;
        this.platform = albedo.platform();
        this.host = newHost();
        this.sky = new HarnessSkyChecks(host, dir);
        this.menu = new MenuCommands(host.menu(), host::mouseButton, HarnessLog::log, name -> screenshot(name + ".png"));
        this.chroma = new ChromaTiming(host::chromaTimer, Harness::logChromaTimes);
        this.runner = new HarnessQueue.Runner() {
            @Override
            public boolean inWorld() {
                return host.inWorld();
            }

            @Override
            public Outcome run(Command command) {
                return execute(command);
            }
        };
    }

    /** The {@code ui} commands for the settings screen, and the {@code realclick} that they ask for. */
    private static final class UiScript implements ScriptPort {
        final Queue<String> commands = new ConcurrentLinkedQueue<String>();
        private final RealClick click;

        UiScript(RealClick click) {
            this.click = click;
        }

        @Override public boolean waiting() { return !commands.isEmpty(); }

        @Override public String poll() { return commands.poll(); }

        @Override public void log(String line) { HarnessLog.log(line); }

        @Override public void fail(String reason) { HarnessLog.fail(reason); }

        @Override public void realClick(int[] at) { click.request(at); }
    }

    @Override
    public ScreenInput screenInput() {
        return new ScriptedInput(ui);
    }

    /**
     * Counts one skipped mouse grab and returns true in a harness game, which must never grab the mouse: a grab clips the
     * cursor of the whole desktop.
     */
    public static boolean skipMouseGrab() {
        if (!DevMode.enabled()) return false;
        DevMode.hookRan(MOUSE_GRAB);
        return true;
    }

    @Override
    public void hookRan(String hook) {
        HookRuns.count(hook);
    }

    @Override
    public double skySeconds(double running) {
        return clock.seconds(running);
    }

    /** Called reflectively by {@link DevMode} when {@code -Dalbedo.harness=<dir>} is set. */
    public static Harness start(Albedo albedo, File folder) {
        File dir = folder.getAbsoluteFile();
        dir.mkdirs();
        HarnessLog.open(dir);
        albedo.platform().info("Test harness enabled in " + dir);
        return new Harness(dir, albedo);
    }

    /** The host of whichever game this build runs in. */
    private static HarnessHost newHost() {
        for (String name : HOSTS) {
            try {
                return (HarnessHost) Class.forName(name).getConstructor().newInstance();
            } catch (ClassNotFoundException e) {
                // the other game family
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("cannot create " + name, e);
            }
        }
        throw new IllegalStateException("no harness host in this build");
    }

    @Override
    public void tick() {
        host.quiet();
        writeStatus(host.inWorld() ? "world" : "menu");
        takeCommandFile();
        if (host.loading()) return;
        realClick.tick(host);
        queue.advance(runner);
    }

    private Outcome execute(Command command) {
        Verb verb = VERBS.get(command.verb);
        Toggle toggle = verb == null ? Toggle.byKey(command.verb) : null;
        if (toggle != null) verb = done(profileVerb((profile, on) -> profile.with(toggle, on.equals("on"))));
        if (verb != null) return verb.run(this, command);
        HarnessLog.fail("unknown command: " + command.verb);
        return Outcome.DONE;
    }

    private static Map<String, Verb> verbs() {
        Map<String, Verb> v = new HashMap<String, Verb>();
        put(v, "world", (h, arg) -> h.host.openWorld(arg));
        put(v, "waitworld", (h, arg) -> h.queue.waitWorld());
        put(v, "run", (h, arg) -> h.host.runCommand(arg));
        put(v, "player", (h, arg) -> h.addPlayer(arg.split("\\s+")));
        put(v, "teamtint", (h, arg) -> h.teamTint(arg.split("\\s+")));
        put(v, "wait", (h, arg) -> h.queue.waitTicks(Integer.parseInt(arg)));
        put(v, "mod", configVerb((config, arg) -> config.withEnabled(arg.equals("on"))));
        put(v, "profile", configVerb((config, arg) -> config.withActiveProfile(arg).withEnabled(true)));
        put(v, "profilejson", configVerb(HarnessConfigCommands::withProfileJson));
        put(v, "effects", profileVerb((profile, arg) -> HarnessConfigCommands.withEffects(profile, arg.split("\\s+"))));
        put(v, "look", profileVerb((profile, arg) -> HarnessConfigCommands.withLook(profile, arg.split("\\s+"))));
        put(v, "itembits", profileVerb(HarnessConfigCommands::withItemBits));
        put(v, "sky", profileVerb(HarnessConfigCommands::withSky));
        put(v, "skyadd", profileVerb(HarnessConfigCommands::withSkyLayer));
        put(v, "skyrender", profileVerb(HarnessConfigCommands::withSkyRender));
        put(v, "skyturn", profileVerb((profile, arg) -> HarnessConfigCommands.withSkyTurning(profile, arg.split("\\s+"))));
        v.put("skycompare", (h, command) -> h.sky.compare(command));
        v.put("skytime", (h, command) -> h.sky.time(command));
        v.put("waitsky", (h, command) -> h.sky.waitBaked(command));
        put(v, "skyclock", (h, arg) -> h.skyClock(arg));
        put(v, "frames", (h, arg) -> h.frames(arg.split("\\s+")));
        put(v, "chromagpu", (h, arg) -> h.albedo.chromaGpu(arg.equals("on")));
        put(v, "chromatime", (h, arg) -> h.chromaTime(arg.isEmpty() ? CHROMA_FRAMES : Integer.parseInt(arg)));
        put(v, "hooks", (h, arg) -> HarnessLog.log(HookRuns.line(h.hookNames())));
        put(v, "fov", (h, arg) -> h.host.setFov(Integer.parseInt(arg)));
        put(v, "clouds", (h, arg) -> HarnessLog.log(cloudsLine(h.host.cloudsDrawn(), arg)));
        put(v, "color", (h, arg) -> h.color(arg.split("\\s+")));
        put(v, "keepframe", (h, arg) -> h.keepFrame());
        put(v, "framechanged", Harness::frameChanged);
        put(v, "settings", Harness::settings);
        v.put("menu", (h, command) -> {
            command.tries(Integer.MAX_VALUE);
            return h.menu.run(command.arg) ? Outcome.DONE : Outcome.RETRY;
        });
        put(v, "ui", (h, arg) -> h.ui.commands.add(arg));
        put(v, "type", Harness::type);
        put(v, "key", (h, arg) -> {
            h.key(arg, true);
            h.key(arg, false);
        });
        put(v, "keydown", (h, arg) -> h.key(arg, true));
        put(v, "keyup", (h, arg) -> h.key(arg, false));
        put(v, "expect", Harness::expectScreen);
        put(v, "hud", (h, arg) -> h.host.setHudVisible(arg.equals("on")));
        put(v, "overlay", (h, arg) -> h.host.overlay(arg));
        put(v, "reload", (h, arg) -> h.platform.reloadResources());
        put(v, "screenshot", (h, arg) -> h.screenshot(arg.endsWith(".png") ? arg : arg + ".png"));
        v.put("quit", (h, command) -> {
            command.tries(Integer.MAX_VALUE);
            return h.quit();
        });
        return Collections.unmodifiableMap(v);
    }

    private static void put(Map<String, Verb> verbs, String name, Action action) {
        verbs.put(name, done(action));
    }

    private static Verb done(Action action) {
        return (h, command) -> {
            action.run(h, command.arg);
            return Outcome.DONE;
        };
    }

    private static Action configVerb(BiFunction<Config, String, Config> change) {
        return (h, arg) -> h.albedo.apply(change.apply(h.albedo.storedConfig(), arg));
    }

    private static Action profileVerb(BiFunction<Profile, String, Profile> change) {
        return configVerb((config, arg) -> config.withProfile(change.apply(config.activeProfile(), arg)));
    }

    private List<String> hookNames() {
        List<String> names = new ArrayList<String>(host.hookNames());
        names.add(MOUSE_GRAB);
        return names;
    }

    /**
     * The log line of {@code clouds shown|hidden}, which starts with "!" when the game does not draw the clouds as the
     * command expects.
     */
    static String cloudsLine(boolean drawn, String expected) {
        if (!expected.equals("shown") && !expected.equals("hidden")) throw new IllegalArgumentException("clouds shown|hidden");
        String now = drawn ? "shown" : "hidden";
        return now.equals(expected) ? "clouds " + now : HarnessLog.FAIL_PREFIX + "clouds " + now + ", expected " + expected;
    }

    /** Logs whether the next frame has pixels of a color: {@code color shown|hidden #RRGGBB}. */
    private void color(String[] args) {
        if (args.length < 2 || args.length > 3 || !args[0].matches("shown|hidden") || !args[1].matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException("color shown|hidden #RRGGBB [step]");
        }
        int step = args.length == 3 ? Integer.parseInt(args[2]) : COLOR_STEP;
        int rgb = Integer.parseInt(args[1].substring(1), 16);
        host.framePixels((w, h, argb) -> HarnessLog.log(colorLine(args[1], HarnessImages.near(argb, rgb, step), args[0])));
    }

    /** The log line of {@code color}, which starts with "!" when the frame does not have the color as the command expects. */
    static String colorLine(String color, int pixels, String expected) {
        String now = pixels >= COLOR_PIXELS ? "shown" : "hidden";
        String line = "color " + color + " " + now + " (" + pixels + " pixels)";
        return now.equals(expected) ? line : HarnessLog.FAIL_PREFIX + line + ", expected " + expected;
    }

    /** {@code player <name> [sneaking]} in the middle, or {@code player <name> armored <x>} for a player in an iron chestplate. */
    private void addPlayer(String[] args) {
        String kind = args.length > 1 ? args[1] : "";
        if (kind.equals("armored")) {
            host.addPlayer(HarnessHost.ARMORED_PLAYER_ID + armoredPlayers++, args[0], Double.parseDouble(args[2]), false, true);
        } else if (kind.equals("sneaking")) {
            host.addPlayer(HarnessHost.SNEAKING_PLAYER_ID, args[0], 2, true, false);
        } else {
            host.addPlayer(HarnessHost.PLAYER_ID, args[0], 0.5, false, false);
        }
    }

    /** Logs how much of the skin and of the armor of a team is in its color: {@code teamtint <team> #RRGGBB}. */
    private void teamTint(String[] args) {
        TeamColor team = TeamColor.valueOf(args[0].toUpperCase(Locale.ROOT));
        int rgb = Integer.parseInt(args[1].substring(1), 16);
        for (String line : teamPaints.check(team, Albedo.currentPolicy().teams().lookOf(team), rgb)) HarnessLog.log(line);
    }

    @Override
    public void teamPainted(TeamColor team, Teams.Part part, String texture, Appearance look, PixelBuffer.Heap pixels) {
        teamPaints.painted(team, part, texture, look, pixels.argb());
    }

    private void settings(String arg) {
        if (arg.equals("open")) platform.openSettings();
        else host.closeScreen();
    }

    private void keepFrame() {
        host.framePixels((w, h, argb) -> keptFrame = HarnessImages.middle(argb, w, h));
    }

    /** Logs whether the middle of the next frame differs from the frame of the last {@code keepframe}, for example after a block goes. */
    private void frameChanged(String name) {
        int[] kept = keptFrame;
        if (kept == null) {
            HarnessLog.fail("framechanged " + name + ": no keepframe before it");
            return;
        }
        host.framePixels((w, h, argb) -> {
            double mean = HarnessImages.frameDifference(kept, HarnessImages.middle(argb, w, h), HarnessImages.FAR_STEP)[0];
            HarnessLog.log(frameChangedLine(name, mean));
        });
    }

    /** The log line of {@code framechanged}, which starts with "!" when the mean difference is not above its limit. */
    static String frameChangedLine(String name, double mean) {
        boolean changed = mean > FRAME_CHANGE_LIMIT;
        return String.format(Locale.ROOT, "%sframechanged %s: mean %.1f steps (limit %.1f)%s", changed ? "" : HarnessLog.FAIL_PREFIX, name,
                mean, FRAME_CHANGE_LIMIT, changed ? "" : ": the frame did not change");
    }

    /** Types as a real keyboard does: the key of a letter or digit goes down, its character follows, and the key goes up. */
    private void type(String text) {
        int dropped = 0;
        for (char c : text.toCharArray()) {
            Keys.Key key = c < 128 && Character.isLetterOrDigit(c) ? Keys.byName(String.valueOf(c)) : null;
            if (key != null) host.key(key, true, ctrlHeld());
            if (!host.character(c, key != null)) dropped++;
            if (key != null) host.key(key, false, ctrlHeld());
        }
        if (dropped > 0) HarnessLog.fail("the window dropped " + dropped + " of " + text.length() + " typed characters");
    }

    /** Presses or releases a key by its config name, where a key that goes down stays held until it goes up. */
    private void key(String name, boolean down) {
        Keys.Key key = Keys.byName(name);
        if (key == null) throw new IllegalArgumentException("unknown key: " + name);
        if (down) held.add(key);
        else held.remove(key);
        if (!host.key(key, down, ctrlHeld())) HarnessLog.fail("key input is not available on this version");
    }

    private boolean ctrlHeld() {
        return held.contains(LEFT_CONTROL) || held.contains(RIGHT_CONTROL);
    }

    /** Logs PASS when the settings screen is {@code open} or {@code closed} as the argument says, else a line that starts with "!". */
    private void expectScreen(String state) {
        if (!state.equals("open") && !state.equals("closed")) throw new IllegalArgumentException("expect open|closed");
        boolean open = host.settingsOpen();
        if (open == state.equals("open")) HarnessLog.log("PASS the settings screen is " + state);
        else HarnessLog.fail("the settings screen is " + (open ? "open" : "closed") + ", expected " + state);
    }

    private void chromaTime(int frames) {
        if (!chroma.start(frames)) HarnessLog.fail("chromatime: this version has no GPU pass of Chroma, or the pass does not run");
    }

    @Override
    public void chromaRecolorBegin() {
        chroma.recolorBegin();
    }

    @Override
    public void chromaRecolorEnd() {
        chroma.recolorEnd();
    }

    @Override
    public void chromaRecolorCpu(long nanos) {
        chroma.recolorCpu(nanos);
    }

    @Override
    public void chromaRestoreBegin() {
        chroma.restoreBegin();
    }

    @Override
    public void chromaRestoreEnd(long cpuNanos, Map<Object, ? extends ChromaFrames.Target<?>> targets) {
        chroma.restoreEnd(cpuNanos, targets);
    }

    /**
     * Logs the times of the GPU pass of Chroma that {@code chromatime} measured.
     *
     * @param frames for each frame in nanoseconds: the CPU time of the pass, the GPU time of the copy and the draws at the
     *     start of the frame, and the GPU time of the copy back at its end
     * @param bytes the GPU memory of the pass
     * @param atlases the names of the atlases that the pass turns
     */
    private static void logChromaTimes(List<long[]> frames, long bytes, String atlases) {
        int n = frames.size();
        long[] cpu = new long[n], gpuStart = new long[n], gpuEnd = new long[n], gpu = new long[n];
        for (int i = 0; i < n; i++) {
            long[] f = frames.get(i);
            cpu[i] = f[0];
            gpuStart[i] = f[1];
            gpuEnd[i] = f[2];
            gpu[i] = f[1] + f[2];
        }
        HarnessLog.log(String.format(Locale.ROOT, "chromatime: %d frames, GPU p50 %.3f ms, p95 %.3f ms, max %.3f ms (start p50 %.3f ms,"
                        + " end p50 %.3f ms), CPU p50 %.3f ms, p95 %.3f ms, GPU memory %.1f MiB for %s",
                gpu.length, ms(gpu, 50), ms(gpu, 95), ms(gpu, 100), ms(gpuStart, 50), ms(gpuEnd, 50), ms(cpu, 50), ms(cpu, 95),
                bytes / 1048576.0, atlases));
    }

    private static double ms(long[] nanos, int p) {
        return HarnessImages.percentileMs(nanos, p);
    }

    /** Starts {@code frames <count> <name>}: a screenshot at the end of each of the next frames, with the clock time of each. */
    private void frames(String[] args) {
        boolean given = args.length == 2;
        queue.burst(given ? Integer.parseInt(args[0]) : 0, given ? args[1] : null);
    }

    /**
     * Takes the next screenshot of a {@code frames} command; the adapter calls it on the render thread at the end of each
     * frame, after the frame is drawn.
     *
     * @param seconds the clock time that the Chroma colors of this frame have
     */
    @Override
    public void frame(double seconds) {
        String name = queue.nextFrame();
        if (name == null) return;
        HarnessLog.log(String.format(Locale.ROOT, "frame %s at %.5f s", name, seconds));
        screenshot(name);
    }

    /** Reads the frame now and writes it to {@code <dir>/<name>} on the screenshot thread. */
    private void screenshot(String name) {
        File png = new File(dir, name);
        shotsPending.incrementAndGet();
        host.framePixels((w, h, argb) -> shots.execute(() -> {
            try {
                if (Png.save(argb, w, h, false, png)) HarnessLog.log("saved " + name);
            } finally {
                shotsPending.decrementAndGet();
            }
        }));
    }

    /** Quits once every screenshot is written; it tries again each tick and gives up after {@link #QUIT_WAIT_NANOS}. */
    private Outcome quit() {
        long now = System.nanoTime();
        if (quitDeadline == 0) quitDeadline = now + QUIT_WAIT_NANOS;
        if (shotsPending.get() > 0) {
            if (now - quitDeadline < 0) return Outcome.RETRY;
            HarnessLog.fail(shotsPending.get() + " screenshots still writing at quit");
        }
        host.quit();
        return Outcome.DONE;
    }

    /** Holds the clock of the moving sky layers still at a time in seconds ({@code skyclock 12.5}), or lets it run ({@code skyclock run}). */
    private void skyClock(String arg) {
        if (arg.equals("run")) clock.run(System.nanoTime() / 1e9);
        else clock.hold(Float.parseFloat(arg));
    }

    private void takeCommandFile() {
        File commands = new File(dir, "commands.txt");
        if (!commands.isFile()) return;
        File taken = new File(dir, "commands.taken");
        taken.delete();
        if (!commands.renameTo(taken)) return; // the writer may still hold it; try next tick
        try {
            queue.addAll(Files.readAllLines(taken.toPath(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            HarnessLog.fail("cannot read commands: " + e);
        }
    }

    private void writeStatus(String status) {
        if (status.equals(lastStatus)) return;
        lastStatus = status;
        HarnessLog.write(new File(dir, "status.txt"), status, false);
    }
}
