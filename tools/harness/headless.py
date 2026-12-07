"""Starts a process on a headless sway with its own Xwayland, the Linux analogue of the hidden Windows desktop.

The headless backend of wlroots has no screen and no input device, so the windows of the game show nowhere and cannot take the
keyboard or the mouse of the player. The X server is the Xwayland of this sway, so a pointer grab stays in it. Xwayland still renders
with the GPU. The game gets only DISPLAY: with the WAYLAND_DISPLAY of the player, GLFW 3.4 would open its window on the player's screen.
"""

import atexit
import os
import shlex
import shutil
import stat
import subprocess
import time
from collections.abc import Mapping
from dataclasses import dataclass
from functools import cache
from pathlib import Path

from tools.harness import files
from tools.harness.launch import Launch
from tools.harness.session import HARNESS_ROOT
from tools.report import ToolError

# Larger than the window of a run, so a floating window keeps the size that the game asks for and fit.py is not needed.
OUTPUT_SIZE = (2560, 1440)
START_SECONDS = 20
# What points a process at the session of the player.
SESSION_VARIABLES = ("WAYLAND_DISPLAY", "DISPLAY", "SWAYSOCK", "I3SOCK", "HYPRLAND_INSTANCE_SIGNATURE", "WAYLAND_SOCKET")
# SDL3 takes the video driver of these variables before it looks at the session, and a player can have them set to wayland.
SDL_DRIVER_VARIABLES = ("SDL_VIDEO_DRIVER", "SDL_VIDEODRIVER")
FILE_VARIABLE = "ALBEDO_HEADLESS_FILE"
# LWJGL 2 of the legacy games reads the display modes from the xrandr program and does not start without it.
PROGRAMS = ("sway", "Xwayland", "xrandr")
PACKAGES = "sway, xorg-xwayland and xorg-xrandr"


@dataclass(frozen=True)
class Display:
    x11: str
    wayland: str


def config_text() -> str:
    """The sway config: floating windows with no border, so each window has the size of the run, and the displays in a file."""
    width, height = OUTPUT_SIZE
    return "\n".join(
        [
            "xwayland force",
            f"output HEADLESS-1 resolution {width}x{height} position 0 0",
            # No swaybg, which sway would start for the default background.
            "swaybg_command -",
            "default_border none",
            "default_floating_border none",
            "for_window [all] floating enable",
            "focus_follows_mouse no",
            # sway gives its children DISPLAY and WAYLAND_DISPLAY, and only a child can tell them.
            f"""exec sh -c 'printf "%s\\n" "$DISPLAY" "$WAYLAND_DISPLAY" > "${FILE_VARIABLE}"'""",
            "",
        ]
    )


def without_session(base: Mapping[str, str]) -> dict[str, str]:
    return {name: value for name, value in base.items() if name not in SESSION_VARIABLES}


def compositor_environment(base: Mapping[str, str], display_file: Path) -> dict[str, str]:
    """Without the displays of the player, so that wlroots takes no nested backend, and with no input devices."""
    return without_session(base) | {"WLR_BACKENDS": "headless", "WLR_LIBINPUT_NO_DEVICES": "1", FILE_VARIABLE: str(display_file)}


def game_environment(base: Mapping[str, str], display: Display, additions: tuple[tuple[str, str], ...]) -> dict[str, str]:
    """Only the X display of the headless sway, and GLFW and SDL asked for X11, which LWJGL 2 of the legacy games also needs."""
    x11 = {"DISPLAY": display.x11, "XDG_SESSION_TYPE": "x11"} | dict.fromkeys(SDL_DRIVER_VARIABLES, "x11")
    return without_session(base) | x11 | dict(additions)


def parse_display_file(text: str) -> Display | None:
    lines = text.splitlines()
    if len(lines) < 2 or not lines[0].startswith(":") or not lines[1]:
        return None
    return Display(lines[0], lines[1])


def arguments_of(command_line: str) -> list[str]:
    """The arguments of a Launch command line, which quotes paths with double quotes for cmd.exe and the POSIX shell alike."""
    return shlex.split(command_line)


def private_root() -> None:
    """Makes the harness folder, in a folder of this user only: sway runs the commands of its config, so no other user may write there."""
    top = HARNESS_ROOT.parent
    top.mkdir(mode=0o700, exist_ok=True)
    info = top.lstat()
    if not stat.S_ISDIR(info.st_mode) or info.st_uid != os.getuid() or info.st_mode & 0o077:
        raise ToolError(f"{top} must be a folder of this user that no other user can open; delete it and run again")
    HARNESS_ROOT.mkdir(exist_ok=True)


@cache
def headless_display() -> Display:
    """The sway of the harness games, started at the first call and stopped when this process ends, as the hidden desktop goes away."""
    for program in PROGRAMS:
        if shutil.which(program) is None:
            raise ToolError(f"the game harness on Linux needs {program}; install the packages {PACKAGES}")
    private_root()
    # Files of this process, because a run in another shell of the same checkout starts its own sway.
    config, display_file, log = (HARNESS_ROOT / f"sway-{os.getpid()}.{kind}" for kind in ("config", "display", "log"))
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
            # sway has read its config before it runs the exec line.
            for file in (config, display_file):
                file.unlink(missing_ok=True)
            return display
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


def start_hidden(launch: Launch) -> subprocess.Popen:
    """Runs the command line on the headless display, in a session of its own, so that a stop can end its Gradle and game together."""
    environment = game_environment(os.environ, headless_display(), launch.environment)
    launch.log.parent.mkdir(parents=True, exist_ok=True)
    with launch.log.open("wb") as output:
        return subprocess.Popen(
            arguments_of(launch.command_line),
            cwd=launch.cwd,
            env=environment,
            stdin=subprocess.DEVNULL,
            stdout=output,
            stderr=subprocess.STDOUT,
            start_new_session=True,
        )
