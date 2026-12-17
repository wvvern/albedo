"""Launch specification for a headless game process."""

from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Launch:
    command: tuple[str, ...]
    cwd: Path
    log: Path
    environment: tuple[tuple[str, str], ...] = ()
