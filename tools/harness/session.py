"""Lifecycle of a single headless harness run: setup, polling, retry on GL BadAlloc, and artifact collection."""

import os
import shutil
import struct
import tempfile
from collections.abc import Callable
from dataclasses import dataclass
from pathlib import Path
from typing import Protocol

from tools import project, report
from tools.harness import files, protocol, rundir
from tools.harness.launch import Launch
from tools.harness.verdict import Evidence
from tools.report import ToolError

HARNESS_ROOT = Path(tempfile.gettempdir()) / f"albedo-harness-{os.getuid() if hasattr(os, 'getuid') else os.getpid()}" / project.ROOT.name
POLL_SECONDS = 3
DELETE_TRIES = 15
# World save on exit can exceed 10 s on 26.x. A game that needs longer counts as hung, so a loaded computer gets time too.
EXIT_SECONDS = 60
# A loader startup crash can leave its JVM alive until killed.
LOADER_FAILURE = 'Uncaught exception in thread "main"'
# Concurrent runs can exhaust GPU memory and fail GL context creation, leaving the client hung.
NO_GL_CONTEXT = "X Error of failed request:  BadAlloc"
START_TRIES = 3
START_RETRY_SECONDS = 30
PNG_HEADER_SIZE = 24


@dataclass(frozen=True)
class Finished:
    harness: Path
    launch: Launch
    images: list[Path]
    hung: bool


@dataclass(frozen=True)
class Played:
    got_context: bool = True
    # The game got to quit, but its process did not end.
    hung: bool = False


class System(Protocol):
    def game_uses(self, harness: Path) -> bool: ...

    def start(self, launch: Launch, harness: Path) -> int: ...

    def alive(self, pid: int) -> bool: ...

    def stop(self, pid: int, harness: Path) -> None: ...

    def sleep(self, seconds: float) -> None: ...

    def now(self) -> float: ...


def open_harness(name: str, commands: list[str], system: System) -> Path:
    harness = HARNESS_ROOT / name
    if system.game_uses(harness):
        raise ToolError(f"a game with the harness {harness} is already running")
    for _ in range(DELETE_TRIES):
        shutil.rmtree(harness, ignore_errors=True)
        if not harness.exists():
            break
        system.sleep(1)
    if harness.exists():
        raise ToolError(f"cannot delete {harness}; stop the process that uses it")
    files.write_lines(harness / protocol.COMMANDS, commands)
    return harness


def play(launch: Launch, harness: Path, timeout: float, system: System, say: Callable[[str], None]) -> Played:
    """Run the game until exit, fatal startup error, or timeout. A game with no GL context (BadAlloc) can start again."""
    pid = system.start(launch, harness)
    deadline = system.now() + timeout
    got_context = True
    while system.now() < deadline:
        system.sleep(POLL_SECONDS)
        if not system.alive(pid):
            break
        game_log = files.read_text(launch.log)
        if LOADER_FAILURE in game_log:
            say("the loader did not start")
            break
        if NO_GL_CONTEXT in game_log:
            say("the GPU memory is full, so the game got no GL context")
            got_context = False
            break
        if protocol.ran_quit(files.read_lines(harness / protocol.LOG)):
            exit_by = system.now() + EXIT_SECONDS
            while system.now() < exit_by and system.alive(pid):
                system.sleep(1)
            break
    running = system.alive(pid)
    if running:
        say("still running; stopping it")
        system.stop(pid, harness)
    return Played(got_context, running and protocol.ran_quit(files.read_lines(harness / protocol.LOG)))


def collect(harness: Path, out: Path) -> list[Path]:
    shutil.rmtree(out, ignore_errors=True)
    # Keep going if a viewer still holds the directory open.
    out.mkdir(parents=True, exist_ok=True)
    images = sorted(harness.glob("*.png"))
    for image in images:
        shutil.copy2(image, out)
    return images


def run(
    label: str,
    harness_name: str,
    commands: list[str],
    launch_of: Callable[[Path], Launch],
    out: Path,
    timeout: float,
    system: System,
) -> Finished:
    """Create a fresh harness dir, run the game (retrying on GL BadAlloc), and collect screenshots."""

    def say(message: str) -> None:
        report.say(label, message)

    for start in range(1, START_TRIES + 1):
        harness = open_harness(harness_name, commands, system)
        launch = launch_of(harness)
        say("launching hidden")
        played = play(launch, harness, timeout, system, say)
        if played.got_context or start == START_TRIES:
            break
        system.sleep(START_RETRY_SECONDS)
    images = collect(harness, out)
    say(f"{len(images)} screenshots -> {out}")
    return Finished(harness, launch, images, played.hung)


def png_size(file: Path) -> tuple[int, int] | None:
    """Read PNG (width, height) from the IHDR chunk starting at byte offset 16."""
    with file.open("rb") as stream:
        header = stream.read(PNG_HEADER_SIZE)
    return struct.unpack(">II", header[16:24]) if len(header) == PNG_HEADER_SIZE else None


def read_evidence(harness: Path, game_log: Path, run_dir: Path, hung: bool = False) -> Evidence:
    return Evidence(
        harness_log=files.read_lines(harness / protocol.LOG),
        game_log=files.read_text(game_log),
        taken_commands=files.read_lines(harness / protocol.TAKEN),
        image_sizes={image.name: png_size(image) for image in harness.glob("*.png")},
        has_config=rundir.mod_config(run_dir).is_file(),
        hung=hung,
    )
