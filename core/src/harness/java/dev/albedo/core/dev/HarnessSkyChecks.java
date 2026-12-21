package dev.albedo.core.dev;

import dev.albedo.core.Albedo;
import dev.albedo.core.Policy;
import dev.albedo.core.dev.HarnessQueue.Command;
import dev.albedo.core.dev.HarnessQueue.Outcome;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyGenerator;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyTurn;

import java.io.File;
import java.util.Locale;

final class HarnessSkyChecks {
    private static final int COMPARE_W = 512, COMPARE_H = 256;
    private static final int TIME_W = 1600, TIME_H = 900, TIME_REPEAT = 20;
    private static final float TIME_YAW = 180, TIME_PITCH = -20, TIME_FOV = 70;
    private static final int SKY_TRIES = 200;
    private static final int BAKE_TRIES = 1200;
    static final double COMPARE_LIMIT = 0.02;

    private final HarnessHost host;
    private final File dir;
    private SkyImage compareCpu;

    HarnessSkyChecks(HarnessHost host, File dir) {
        this.host = host;
        this.dir = dir;
    }

    Outcome compare(Command command) {
        command.tries(command.arg.isEmpty() ? SKY_TRIES : Integer.parseInt(command.arg));
        SkyImage world = Albedo.skyImage();
        if (!drawsSharp(world)) return waitForSky(command);
        if (compareCpu == null || !compareCpu.design().equals(world.design())) compareCpu = SkyGenerator.bake(world.design(), COMPARE_W, COMPARE_H);
        SkyImage cpu = compareCpu;
        Harness.SkyDraw draw = new Harness.SkyDraw(cpu, cpu.program().block(), COMPARE_W, COMPARE_H, 1, null);
        return started(host.drawSharpSky(draw, reporting((gpu, nanos) -> {
            Png.save(gpu, COMPARE_W, COMPARE_H, true, new File(dir, "sky-gpu.png"));
            double[] d = HarnessImages.oklabDifference(cpu.argb(), gpu);
            HarnessLog.log(String.format(Locale.ROOT, "skycompare %dx%d: mean %.4f, 99%% %.4f, max %.4f: %s", COMPARE_W, COMPARE_H,
                    d[0], d[1], d[2], d[0] < COMPARE_LIMIT ? "same" : "DIFFERENT"));
        })));
    }

    Outcome time(Command command) {
        String[] args = command.arg.isEmpty() ? new String[0] : command.arg.split("\\s+");
        int given = args.length >= 5 ? 5 : args.length >= 2 ? 2 : 0;
        command.tries(args.length > given ? Integer.parseInt(args[given]) : SKY_TRIES);
        SkyImage world = Albedo.skyImage();
        if (!drawsSharp(world)) return waitForSky(command);
        int width = given > 0 ? Integer.parseInt(args[0]) : TIME_W, height = given > 0 ? Integer.parseInt(args[1]) : TIME_H;
        float yaw = given == 5 ? Float.parseFloat(args[2]) : TIME_YAW, pitch = given == 5 ? Float.parseFloat(args[3]) : TIME_PITCH;
        float fov = given == 5 ? Float.parseFloat(args[4]) : TIME_FOV;
        float[] view = HarnessImages.viewCorners(yaw, pitch, fov, (float) width / height);
        float[] block = world.program().at(SkyClock.longSeconds(), SkyTurn.STILL);
        Harness.SkyDraw draw = new Harness.SkyDraw(world, block, width, height, TIME_REPEAT, view);
        return started(host.drawSharpSky(draw, reporting((gpu, nanos) -> {
            if (nanos < 0) HarnessLog.fail("skytime: the GPU gave no time");
            else HarnessLog.log(String.format(Locale.ROOT, "skytime %dx%d: %.3f ms on the GPU for each draw", width, height, nanos / 1e6));
        })));
    }

    Outcome waitBaked(Command command) {
        command.tries(command.arg.isEmpty() ? BAKE_TRIES : Integer.parseInt(command.arg));
        Policy policy = Albedo.currentPolicy();
        if (policy.skyStyle() != Policy.SkyStyle.LAYERS) return Outcome.DONE;
        SkyImage world = Albedo.skyImage();
        if (world != null && world.design().equals(policy.skyDesign()) && world.render() == policy.skyRender() && !host.skyBakePending()) {
            return Outcome.DONE;
        }
        if (command.tries(0) > 0) return Outcome.RETRY;
        HarnessLog.fail(command.verb + ": the sky of the profile did not bake");
        return Outcome.DONE;
    }

    private static boolean drawsSharp(SkyImage world) {
        return world != null && world.program().drawsSharp();
    }

    private static Outcome waitForSky(Command command) {
        if (command.tries(0) > 0) return Outcome.RETRY;
        HarnessLog.fail(command.verb + ": the sky is not a custom sky that the shader can draw");
        return Outcome.DONE;
    }

    private interface Pixels {
        void accept(int[] argb, long gpuNanos);
    }

    private static SkyDone reporting(Pixels pixels) {
        return new SkyDone() {
            @Override public void accept(int[] argb, long gpuNanos) { pixels.accept(argb, gpuNanos); }

            @Override public void fail(String reason) { HarnessLog.fail(reason); }
        };
    }

    private static Outcome started(boolean started) {
        return started ? Outcome.DONE : Outcome.RETRY;
    }
}
