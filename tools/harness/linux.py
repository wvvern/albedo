"""Linux harness system adapter backed by headless sway and psutil."""

import os
import signal
import subprocess
import time
from contextlib import suppress
from pathlib import Path

from tools.harness import headless, processes, protocol
from tools.harness.launch import Launch


class Linux:
    def __init__(self):
        # Validate environment upfront before worker threads start spawning games.
        headless.check()
        # Keep Popen handles to reap exited children; psutil still treats zombies as alive.
        self.started: dict[int, subprocess.Popen] = {}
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
        # Reclaim Wayland sockets immediately; wlroots caps per-user sockets at wayland-32.
        if display := self.displays.pop(pid, None):
            headless.stop(display)
        return False

    def stop(self, pid: int, harness: Path) -> None:
        processes.kill_java(lambda command_line: protocol.names_harness(command_line, harness))
        # Each launch has its own session, so killing the process group cleans up child processes.
        with suppress(ProcessLookupError, PermissionError):
            os.killpg(pid, signal.SIGKILL)
        if process := self.started.pop(pid, None):
            # Bound wait so a process stuck in an uninterruptible GPU driver call cannot hang the run.
            with suppress(subprocess.TimeoutExpired):
                process.wait(processes.WAIT_SECONDS)
        if display := self.displays.pop(pid, None):
            headless.stop(display)

    def sleep(self, seconds: float) -> None:
        time.sleep(seconds)

    def now(self) -> float:
        return time.monotonic()
