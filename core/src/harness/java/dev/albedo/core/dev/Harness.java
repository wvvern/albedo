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
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.settingsui.harness.MenuCommands;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

public final class Harness implements DevHooks {
    public interface FramePixels {
        void accept(int width, int height, int[] argb);
    }

    public static final class SkyDraw {
        public static final String CLASSIC_SHADER = "core/sky_equirect_classic";

        public final SkyImage sky;
        public final float[] block;
        public final int width;
        public final int height;
        public final int repeat;
        public final float[] view;

        public SkyDraw(SkyImage sky, float[] block, int width, int height, int repeat, float[] view) {
            this.sky = sky;
            this.block = block;
            this.width = width;
            this.height = height;
            this.repeat = repeat;
            this.view = view;
        }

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

    private interface Action {
        void run(Harness harness, String arg);
    }

    private static final String MOUSE_GRAB = "mouseGrab";
    private static final String[] HOSTS = {"dev.albedo.modern.ModernHarnessHost", "dev.albedo.legacy.LegacyHarnessHost"};
    private static final int CHROMA_FRAMES = 300;

    static final double FRAME_CHANGE_LIMIT = 8.0;
    private static final int COLOR_STEP = 12, COLOR_PIXELS = 100;
    private static final Keys.Key LEFT_CONTROL = Keys.byName("LEFT_CONTROL"), RIGHT_CONTROL = Keys.byName("RIGHT_CONTROL");

    private static final Map<String, Verb> VERBS = verbs();
    private static final long QUIT_WAIT_NANOS = 30_000_000_000L;

    private final File dir;
    private final Albedo albedo;
    private final Platform platform;
    private final HarnessHost host;
    private final HarnessQueue queue = new HarnessQueue();
    private final HarnessQueue.Runner runner;
    private final MenuCommands menu;
    private final HarnessSkyChecks sky;
    private final SkyClockHold clock = new SkyClockHold();
    private final ChromaTiming chroma;
    private final ExecutorService shots = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "albedo-screenshot");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicInteger shotsPending = new AtomicInteger();
    private long quitDeadline;
    private String lastStatus = "";
    private final Set<Keys.Key> held = new HashSet<Keys.Key>();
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

    public static Harness start(Albedo albedo, File folder) {
        File dir = folder.getAbsoluteFile();
        dir.mkdirs();
        HarnessLog.open(dir);
        albedo.platform().info("Test harness enabled in " + dir);
        return new Harness(dir, albedo);
    }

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
        put(v, "crack", (h, arg) -> {
            int[] n = Arrays.stream(arg.split("\\s+")).mapToInt(Integer::parseInt).toArray();
            h.host.crack(n[0], n[1], n[2], n[3]);
        });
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
        put(v, "clouds", (h, arg) -> HarnessLog.log(cloudsLine(
                h.host.cloudsDrawn(), h.platform.shaderPackInUse(), Albedo.currentPolicy().cloudsHidden(), arg)));
        put(v, "color", (h, arg) -> h.color(arg.split("\\s+")));
        put(v, "keepframe", (h, arg) -> h.keepFrame());
        put(v, "framechanged", Harness::frameChanged);
        put(v, "framestill", Harness::frameStill);
        put(v, "settings", Harness::settings);
        v.put("menu", (h, command) -> {
            command.tries(Integer.MAX_VALUE);
            return h.menu.run(command.arg) ? Outcome.DONE : Outcome.RETRY;
        });
        put(v, "mousedown", (h, arg) -> h.mouse(arg, true));
        put(v, "mouseup", (h, arg) -> h.mouse(arg, false));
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

    static String cloudsLine(boolean drawn, String expected) {
        return cloudsLine(drawn, false, false, expected);
    }

    static String cloudsLine(boolean drawn, boolean shaderPack, boolean hiddenByAlbedo, String expected) {
        if (!expected.equals("shown") && !expected.equals("hidden")) throw new IllegalArgumentException("clouds shown|hidden");
        if (expected.equals("shown") && !drawn && shaderPack) {
            return hiddenByAlbedo ? HarnessLog.FAIL_PREFIX + "clouds hidden by Albedo, expected shown" : "clouds hidden (shader pack)";
        }
        String now = drawn ? "shown" : "hidden";
        return now.equals(expected) ? "clouds " + now : HarnessLog.FAIL_PREFIX + "clouds " + now + ", expected " + expected;
    }

    private void color(String[] args) {
        if (args.length < 2 || args.length > 3 || !args[0].matches("shown|hidden") || !args[1].matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException("color shown|hidden #RRGGBB [step]");
        }
        int step = args.length == 3 ? Integer.parseInt(args[2]) : COLOR_STEP;
        int rgb = Integer.parseInt(args[1].substring(1), 16);
        host.framePixels((w, h, argb) -> HarnessLog.log(colorLine(args[1], HarnessImages.near(argb, rgb, step), args[0])));
    }

    static String colorLine(String color, int pixels, String expected) {
        String now = pixels >= COLOR_PIXELS ? "shown" : "hidden";
        String line = "color " + color + " " + now + " (" + pixels + " pixels)";
        return now.equals(expected) ? line : HarnessLog.FAIL_PREFIX + line + ", expected " + expected;
    }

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
        if (arg.equals("open")) host.menu().open();
        else host.closeScreen();
    }

    private void keepFrame() {
        host.framePixels((w, h, argb) -> keptFrame = HarnessImages.middle(argb, w, h));
    }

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

    static String frameChangedLine(String name, double mean) {
        boolean changed = mean > FRAME_CHANGE_LIMIT;
        return String.format(Locale.ROOT, "%sframechanged %s: mean %.1f steps (limit %.1f)%s", changed ? "" : HarnessLog.FAIL_PREFIX, name,
                mean, FRAME_CHANGE_LIMIT, changed ? "" : ": the frame did not change");
    }

    private void frameStill(String name) {
        int[] kept = keptFrame;
        if (kept == null) {
            HarnessLog.fail("framestill " + name + ": no keepframe before it");
            return;
        }
        host.framePixels((w, h, argb) ->
                HarnessLog.log(frameStillLine(name, HarnessImages.frameDifference(kept, HarnessImages.middle(argb, w, h), 1)[1])));
    }

    static String frameStillLine(String name, double moved) {
        return String.format(Locale.ROOT, "%sframestill %s: %.2f %% of the pixels moved", moved > 0 ? HarnessLog.FAIL_PREFIX : "", name,
                100 * moved);
    }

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

    private void key(String name, boolean down) {
        Keys.Key key = Keys.byName(name);
        if (key == null) throw new IllegalArgumentException("unknown key: " + name);
        if (down) held.add(key);
        else held.remove(key);
        if (!host.key(key, down, ctrlHeld())) HarnessLog.fail("key input is not available on this version");
    }

    private void mouse(String at, boolean down) {
        String[] xy = at.split(" ");
        if (xy.length != 2) throw new IllegalArgumentException("mousedown|mouseup <gui x> <gui y>");
        if (!host.mouseButton(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]), down)) {
            HarnessLog.fail("mouse input is not available on this version");
        }
    }

    private boolean ctrlHeld() {
        return held.contains(LEFT_CONTROL) || held.contains(RIGHT_CONTROL);
    }

    private void expectScreen(String state) {
        if (!state.equals("open") && !state.equals("closed")) throw new IllegalArgumentException("expect open|closed");
        boolean open = host.settingsOpen();
        if (open == state.equals("open")) HarnessLog.log("PASS the menu is " + state);
        else HarnessLog.fail("the menu is " + (open ? "open" : "closed") + ", expected " + state);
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
    public void chromaFrameEnd(Map<Object, ? extends ChromaFrames.Target<?>> targets) {
        chroma.frameEnd(targets);
    }

    private static void logChromaTimes(List<long[]> frames, long bytes, String atlases) {
        int n = frames.size();
        long[] cpu = new long[n], gpu = new long[n];
        for (int i = 0; i < n; i++) {
            long[] f = frames.get(i);
            cpu[i] = f[0];
            gpu[i] = f[1];
        }
        HarnessLog.log(String.format(Locale.ROOT, "chromatime: %d frames, GPU p50 %.3f ms, p95 %.3f ms, max %.3f ms,"
                        + " CPU p50 %.3f ms, p95 %.3f ms, GPU memory %.1f MiB for %s",
                gpu.length, ms(gpu, 50), ms(gpu, 95), ms(gpu, 100), ms(cpu, 50), ms(cpu, 95),
                bytes / 1048576.0, atlases));
    }

    private static double ms(long[] nanos, int p) {
        return HarnessImages.percentileMs(nanos, p);
    }

    private void frames(String[] args) {
        boolean given = args.length == 2;
        queue.burst(given ? Integer.parseInt(args[0]) : 0, given ? args[1] : null);
    }

    @Override
    public void frame(double seconds) {
        String name = queue.nextFrame();
        if (name == null) return;
        HarnessLog.log(String.format(Locale.ROOT, "frame %s at %.5f s", name, seconds));
        screenshot(name);
    }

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
