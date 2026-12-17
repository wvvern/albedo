package dev.albedo.core.dev;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

final class HarnessQueue {
    enum Phase { RUN, WAIT_TICKS, WAIT_WORLD, BURST }

    enum Outcome { DONE, RETRY }

    interface Runner {
        boolean inWorld();

        Outcome run(Command command);
    }

    static final class Command {
        final String line;
        final String verb;
        final String arg;
        private Integer triesLeft;
        private boolean retried;

        private Command(String line) {
            int space = line.indexOf(' ');
            this.line = line;
            this.verb = space < 0 ? line : line.substring(0, space);
            this.arg = space < 0 ? "" : line.substring(space + 1).trim();
        }

        static Command parse(String text) {
            String line = text.trim();
            return line.isEmpty() || line.startsWith("#") ? null : new Command(line);
        }

        int tries(int given) {
            if (triesLeft == null) triesLeft = given;
            return triesLeft;
        }
    }

    private final Deque<Command> commands = new ArrayDeque<Command>();
    private Phase phase = Phase.RUN;
    private int ticksLeft;
    private boolean drawn;
    private int burstLeft;
    private String burstName;
    private int burstIndex;

    void addAll(List<String> lines) {
        for (String text : lines) {
            Command command = Command.parse(text);
            if (command != null) commands.add(command);
        }
    }

    Phase phase() {
        return phase;
    }

    void waitTicks(int ticks) {
        if (ticks == 0) return;
        phase = Phase.WAIT_TICKS;
        ticksLeft = ticks;
        drawn = false;
    }

    void waitWorld() {
        phase = Phase.WAIT_WORLD;
    }

    void burst(int count, String name) {
        // A count below 1 would stop the queue for good, because only a screenshot of the burst counts it down.
        if (count < 1) throw new IllegalArgumentException("frames <count of 1 or more> <name>");
        phase = Phase.BURST;
        burstLeft = count;
        burstName = name;
        burstIndex = 0;
    }

    String nextFrame() {
        drawn = true;
        if (phase != Phase.BURST) return null;
        String name = String.format(Locale.ROOT, "%s-%02d.png", burstName, burstIndex++);
        if (--burstLeft == 0) phase = Phase.RUN;
        return name;
    }

    void advance(Runner runner) {
        switch (phase) {
            case WAIT_WORLD:
                if (!runner.inWorld()) return;
                phase = Phase.RUN;
                break;
            case WAIT_TICKS:
                if (!drawn) return;
                drawn = false;
                if (ticksLeft > 0) ticksLeft--;
                if (ticksLeft == 0) phase = Phase.RUN;
                return;
            case BURST:
                return;
            default:
                break;
        }
        while (phase == Phase.RUN && !commands.isEmpty()) {
            Command command = commands.poll();
            if (!command.retried) HarnessLog.log("> " + command.line);
            try {
                if (runner.run(command) == Outcome.RETRY) retry(command);
            } catch (RuntimeException e) {
                HarnessLog.fail(e.toString());
            }
        }
    }

    private void retry(Command command) {
        int left = command.tries(0);
        if (left <= 0) {
            HarnessLog.fail(command.verb + ": this version has no sharp sky shader, or it does not compile");
            return;
        }
        command.triesLeft = left - 1;
        command.retried = true;
        commands.addFirst(command);
        waitTicks(1);
    }
}
