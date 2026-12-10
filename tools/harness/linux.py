"""The Linux side of a run: the headless display and the processes.

It has no cursor watch and no window fit: a pointer grab clips only the pointer of the headless Xwayland, and the headless output is
larger than the window of a run.
"""

import os
import signal
import subprocess
import time
from contextlib import suppress
from pathlib import Path

from tools.harness import headless, processes, protocol
from tools.harness.launch import Launch


class Linux:
    """The session.System of a real run."""

    def __init__(self):
        # Here, before the targets start on threads of their own.
        headless.check()
        # A child that has ended stays a zombie until it is waited for, and psutil counts a zombie as a process that exists.
        self.started: dict[int, subprocess.Popen] = {}
        # The headless sway of each game, by the process id of the game.
        self.displays: dict[int, subprocess.Popen] = {}

    def game_uses(self, harness: Path) -> bool:
        return any(protocol.names_harness(line, harness) for line in processes.java_command_lines())

    def start(self, launch: Launch, harness: Path) -> int:
        process, display = headless.start_hidden(launch)
        self.started[process.pid] = process
        self.displays[process.pid] = display
        return process.pid

    def alive(self, pid: int) -> bool:
        process = self.started.get(pid)
        if process is None:
            return processes.alive(pid)
        if process.poll() is None:
            return True
        # Each game has its own sway, and the Wayland sockets of a user end at wayland-32, so a run of many games needs them back.
        if pid in self.displays:
            headless.stop(self.displays.pop(pid))
        return False

    def stop(self, pid: int, harness: Path) -> None:
        processes.kill_java(lambda command_line: protocol.names_harness(command_line, harness))
        # The run has a session of its own, so this ends the Gradle wrapper and anything that the game started too.
        with suppress(ProcessLookupError, PermissionError):
            os.killpg(pid, signal.SIGKILL)
        if pid in self.started:
            # A process in an uninterruptible wait, for example in the GPU driver, does not end at once, and the run must not hang on it.
            with suppress(subprocess.TimeoutExpired):
                self.started.pop(pid).wait(processes.WAIT_SECONDS)
        if pid in self.displays:
            headless.stop(self.displays.pop(pid))

    def sleep(self, seconds: float) -> None:
        time.sleep(seconds)

    def now(self) -> float:
        return time.monotonic()
