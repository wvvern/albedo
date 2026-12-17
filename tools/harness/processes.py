"""Process discovery and cleanup helpers for harness runs (requires psutil)."""

import time
from collections.abc import Callable, Iterator
from contextlib import suppress
from pathlib import Path

import psutil

WAIT_SECONDS = 5


def tool_runs(root: Path, tool: str) -> bool:
    """Return whether `python -m tools <tool>` is currently running in `root`."""
    for process in psutil.process_iter(["cmdline", "cwd"]):
        command = process.info["cmdline"] or []
        if command[1:4] == ["-m", "tools", tool] and process.info["cwd"] and Path(process.info["cwd"]) == root:
            return True
    return False


def wait_for_tool(root: Path, tool: str) -> None:
    """Block while another `python -m tools <tool>` runs in `root` to avoid Loom cache races."""
    if not tool_runs(root, tool):
        return
    print(f"waiting for 'python -m tools {tool}' in {root} to end", flush=True)
    while tool_runs(root, tool):
        time.sleep(WAIT_SECONDS)


def java_processes() -> Iterator[tuple[int, str]]:
    for process in psutil.process_iter(["name", "cmdline"]):
        if (process.info["name"] or "").lower() == "java" and process.info["cmdline"]:
            yield process.pid, " ".join(process.info["cmdline"])


def java_command_lines() -> list[str]:
    return [command_line for _, command_line in java_processes()]


def alive(pid: int) -> bool:
    return psutil.pid_exists(pid)


def kill(pid: int) -> None:
    with suppress(psutil.NoSuchProcess):
        psutil.Process(pid).kill()


def kill_java(wanted: Callable[[str], bool]) -> None:
    for pid, command_line in java_processes():
        if wanted(command_line):
            kill(pid)
