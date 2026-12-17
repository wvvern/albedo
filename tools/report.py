"""Shared console reporting and error types for CLI tools."""

import sys
from collections.abc import Iterable
from dataclasses import dataclass


def say(label: str, message: str) -> None:
    """Print one line atomically so concurrent threads do not interleave."""
    sys.stdout.write(f"[{label}] {message}\n")
    sys.stdout.flush()


class ToolError(Exception):
    """User-facing command failure printed without a traceback."""


@dataclass(frozen=True)
class Problem:
    where: str
    message: str
    line: int | None = None

    def __str__(self) -> str:
        place = f"{self.where}:{self.line}" if self.line else self.where
        return f"{place}: error: {self.message}"


def report(problems: Iterable[Problem]) -> int:
    count = 0
    for problem in problems:
        print(problem)
        count += 1
    return 1 if count else 0
