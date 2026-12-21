"""Shared filenames and log conventions for the game-side test harness."""

import re
from collections.abc import Iterable
from pathlib import Path

COMMANDS = "commands.txt"
TAKEN = "commands.taken"
LOG = "log.txt"
JVM_PROPERTY = "-Dalbedo.harness="
WINDOW_SIZE = (1600, 900)
WINDOW_PROPERTY = f"{WINDOW_SIZE[0]}x{WINDOW_SIZE[1]}"

HOOKS = "hooks"
QUIT = "quit"
SCREENSHOT = "screenshot"
FRAMES = "frames"
RESULTS = (
    ("skycompare", re.compile(r"^skycompare .*: same$"), "results with 'same'"),
    ("framechanged", re.compile(r"^framechanged "), "results"),
    ("color", re.compile(r"^color "), "results"),
)


def names_harness(command_line: str, harness: str | Path) -> bool:
    return re.search(re.escape(str(harness)) + r"(?![\w.-])", command_line) is not None


def ran_quit(log: Iterable[str]) -> bool:
    return any(line.startswith(f"> {QUIT}") for line in log)


def errors(log: Iterable[str]) -> list[str]:
    return [line for line in log if line.startswith("!")]


def failed_compares(log: Iterable[str]) -> list[str]:
    return [line for line in log if "DIFFERENT" in line]


def hook_lines(log: Iterable[str]) -> list[str]:
    return [line for line in log if line.startswith(f"{HOOKS}:")]


def hook_ran(hook_line: str, hook: str) -> bool:
    return re.search(rf"\b{re.escape(hook)}=[1-9]", hook_line) is not None


def verb(command: str) -> str:
    return command.split(maxsplit=1)[0] if command.strip() else ""


def images_of(command: str, present: Iterable[str]) -> tuple[list[str], bool]:
    name, *arguments = command.split() or [""]
    if name == SCREENSHOT and arguments:
        image = arguments[0].removesuffix(".png") + ".png"
        found = [image] if image in present else []
        return found, bool(found)
    if name == FRAMES and len(arguments) >= 2:
        pattern = re.compile(rf"^{re.escape(arguments[1])}-\d+\.png$")
        found = sorted(image for image in present if pattern.match(image))
        return found, len(found) >= int(arguments[0])
    return [], True
