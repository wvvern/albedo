"""Run game processes on isolated headless sway + Xwayland instances.

The wlroots headless backend has no screen or input devices, so game windows never appear
on the user's desktop and pointer grabs stay confined to the private Xwayland server while
still rendering on the GPU. Games receive only DISPLAY so GLFW 3.4 cannot attach to the
user's Wayland session.
"""

import atexit
import os
import shutil
import stat
import subprocess
import threading
import time
from collections.abc import Mapping
from dataclasses import dataclass
from itertools import count
from pathlib import Path

from tools.harness import files
from tools.harness.launch import Launch
from tools.harness.session import HARNESS_ROOT
from tools.report import ToolError

# Larger than protocol.WINDOW_SIZE so floating game windows keep their requested dimensions.
OUTPUT_SIZE = (2560, 1440)
START_SECONDS = 20
SESSION_VARIABLES = ("WAYLAND_DISPLAY", "DISPLAY", "SWAYSOCK", "I3SOCK", "HYPRLAND_INSTANCE_SIGNATURE", "WAYLAND_SOCKET")
# SDL3 checks these before session variables; override them so SDL never targets Wayland.
SDL_DRIVER_VARIABLES = ("SDL_VIDEO_DRIVER", "SDL_VIDEODRIVER")
FILE_VARIABLE = "ALBEDO_HEADLESS_FILE"
# LWJGL 2 (legacy 1.8.9/1.12.2) queries display modes via xrandr and fails to start without it.
PROGRAMS = ("sway", "Xwayland", "xrandr")
PACKAGES = "sway, xorg-xwayland and xorg-xrandr"
_COUNT = count()
_COUNT_LOCK = threading.Lock()


@dataclass(frozen=True)
class Display:
    x11: str
    wayland: str


def config_text() -> str:
    width, height = OUTPUT_SIZE
    return "\n".join(
        [
            "xwayland force",
            f"output HEADLESS-1 resolution {width}x{height} position 0 0",
            # Disable swaybg so headless sway does not spawn a background process.
            "swaybg_command -",
            "default_border none",
            "default_floating_border none",
            "for_window [all] floating enable",
            "focus_follows_mouse no",
            # sway only exposes its allocated DISPLAY/WAYLAND_DISPLAY to child processes.
            f"""exec sh -c 'printf "%s\\n" "$DISPLAY" "$WAYLAND_DISPLAY" > "${FILE_VARIABLE}"'""",
            "",
        ]
    )


def without_session(base: Mapping[str, str]) -> dict[str, str]:
    return {name: value for name, value in base.items() if name not in SESSION_VARIABLES}


def compositor_environment(base: Mapping[str, str], display_file: Path) -> dict[str, str]:
    # Strip user session displays so wlroots does not pick a nested backend.
    return without_session(base) | {"WLR_BACKENDS": "headless", "WLR_LIBINPUT_NO_DEVICES": "1", FILE_VARIABLE: str(display_file)}


def game_environment(base: Mapping[str, str], display: Display, additions: tuple[tuple[str, str], ...]) -> dict[str, str]:
    x11 = {"DISPLAY": display.x11, "XDG_SESSION_TYPE": "x11"} | dict.fromkeys(SDL_DRIVER_VARIABLES, "x11")
    return without_session({**base, **dict(additions)}) | x11


def parse_display_file(text: str) -> Display | None:
    lines = text.splitlines()
    if len(lines) < 2 or not lines[0].startswith(":") or not lines[1]:
        return None
    return Display(lines[0], lines[1])


def private_root() -> None:
    """Ensure HARNESS_ROOT lives under a 0700 user-owned directory because sway executes its config."""
    top = HARNESS_ROOT.parent
    top.mkdir(mode=0o700, exist_ok=True)
    info = top.lstat()
    if not stat.S_ISDIR(info.st_mode) or info.st_uid != os.getuid() or info.st_mode & 0o077:
        raise ToolError(f"{top} must be a folder of this user that no other user can open; delete it and run again")
    HARNESS_ROOT.mkdir(exist_ok=True)


def check() -> None:
    for program in PROGRAMS:
        if shutil.which(program) is None:
            raise ToolError(f"the game harness on Linux needs {program}; install the packages {PACKAGES}")
    private_root()


def start_display() -> tuple[Display, subprocess.Popen]:
    """Start one headless sway per game so each game window keeps input focus independently."""
    with _COUNT_LOCK:
        number = next(_COUNT)
    config, display_file, log = (HARNESS_ROOT / f"sway-{os.getpid()}-{number}.{kind}" for kind in ("config", "display", "log"))
    config.write_text(config_text(), encoding="utf-8")
    display_file.unlink(missing_ok=True)
    with log.open("w", encoding="utf-8") as output:
        sway = subprocess.Popen(
            ["sway", "--config", str(config)],
            env=compositor_environment(os.environ, display_file),
            stdin=subprocess.DEVNULL,
            stdout=output,
            stderr=subprocess.STDOUT,
            start_new_session=True,
        )
    atexit.register(stop, sway)
    deadline = time.monotonic() + START_SECONDS
    while time.monotonic() < deadline and sway.poll() is None:
        display = parse_display_file(files.read_text(display_file))
        if display:
            for file in (config, display_file):
                file.unlink(missing_ok=True)
            return display, sway
        time.sleep(0.2)
    stop(sway)
    raise ToolError(f"the headless sway did not start; its log is {log}")


def stop(process: subprocess.Popen) -> None:
    if process.poll() is None:
        process.terminate()
        try:
            process.wait(5)
        except subprocess.TimeoutExpired:
            process.kill()


def start_hidden(launch: Launch) -> tuple[subprocess.Popen, subprocess.Popen]:
    """Launch a game in its own process session on a dedicated headless sway."""
    display, sway = start_display()
    try:
        launch.log.parent.mkdir(parents=True, exist_ok=True)
        with launch.log.open("wb") as output:
            game = subprocess.Popen(
                list(launch.command),
                cwd=launch.cwd,
                env=game_environment(os.environ, display, launch.environment),
                stdin=subprocess.DEVNULL,
                stdout=output,
                stderr=subprocess.STDOUT,
                start_new_session=True,
            )
    except BaseException:
        stop(sway)
        raise
    return game, sway
