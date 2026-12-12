"""Compose harness command scripts from suite files with per-version rewrites.

Suites are authored for the newest Minecraft version; RULES adapts commands for older
versions, and lines prefixed with `modern:` or `legacy:` run only on that build.
"""

import re
from collections.abc import Callable, Iterable
from dataclasses import dataclass
from pathlib import Path

from tools.harness import protocol
from tools.project import Target
from tools.report import ToolError

SUITES = Path(__file__).with_name("suites")
BUILD_PREFIX = re.compile(r"^(modern|legacy):\s*")
HEIGHT_WORDS = {"fill": (3, 6), "setblock": (3,), "tp": (4,), "summon": (4,), "particle": (4,)}
OLD_GROUND_OFFSET = 64


@dataclass(frozen=True)
class Rule:
    applies: Callable[[Target], bool]
    rewrite: Callable[[str], str | None]


def suite_file(name: str) -> Path:
    file = SUITES / f"{name.removesuffix('.txt')}.txt"
    if not file.is_file():
        raise ToolError(f"no suite {name}; the suites are: {' '.join(sorted(suite.stem for suite in SUITES.glob('*.txt')))}")
    return file


def scene_of(target: Target) -> str:
    return "scene-legacy" if target.legacy else "scene-modern"


def for_build(line: str, target: Target) -> str | None:
    prefix = BUILD_PREFIX.match(line)
    if not prefix:
        return line
    return line[prefix.end() :] if (prefix.group(1) == "legacy") == target.legacy else None


def legacy_click(line: str) -> str:
    return re.sub(r"^ui realclick\b", "ui click", line)


def entity_ids_of_1_12(line: str) -> str | None:
    """1.12.2 uses snake_case entity IDs and removed `/achievement`."""
    if line.startswith("run achievement "):
        return None
    line = re.sub(r"\b(type=!?)([A-Z]\w*)", lambda match: match.group(1) + entity_id(match.group(2)), line)
    return re.sub(r"^(run summon )([A-Z]\w*)", lambda match: f"{match.group(1)}minecraft:{entity_id(match.group(2))}", line)


def entity_id(name: str) -> str:
    return re.sub(r"(?<!^)(?=[A-Z])", "_", name).lower()


def wither_of_1_12(line: str) -> str:
    """1.12.2 renamed the wither and draws its boss bar in purple."""
    return line.replace("WitherBoss", "Wither").replace("#EC00B8", "#7B00EC")


def without_elytra(line: str) -> str | None:
    return None if "elytra" in line else line


def old_grass_name(line: str) -> str:
    return re.sub(r"\bshort_grass\b", "grass", line)


def move_scene_up(line: str) -> str:
    """Shift superflat Y coordinates in [-64, 0) up by 64 for pre-1.18 world height."""
    words = line.split(" ")
    if words[0] != "run" or len(words) < 5:
        return line
    for index in HEIGHT_WORDS.get(words[1], ()):
        try:
            height = float(words[index])
        except (IndexError, ValueError):
            continue
        if -OLD_GROUND_OFFSET <= height < 0:
            words[index] = f"{height + OLD_GROUND_OFFSET:g}"
    return " ".join(words)


def tp_from_player(line: str) -> str:
    """Pre-1.18 flat worlds put spawn away from 0,0, so anchor relative `/tp` to `@p`."""
    return re.sub(r"^run tp @p ~ ~ ~ ", "run execute as @p at @p run tp @p ~ ~ ~ ", line)


def old_replaceitem(line: str) -> str:
    """Pre-1.17 uses `/replaceitem` instead of `/item replace`."""
    return re.sub(r"^run item replace entity (\S+) (\S+) with ", r"run replaceitem entity \1 \2 ", line)


def old_particle_options(line: str) -> str:
    """Pre-1.20.5 takes the item or block of a particle as a word after its name."""
    return re.sub(r"^(run particle \w+)\{\w+:\"([^\"]+)\"\}", r"\1 \2", line)


def particle_arguments_of_1_12(line: str) -> str:
    """1.12.2 takes the item or block id of a particle last, after the mode and the players."""
    return re.sub(r"^(run particle [a-z]+)_(\d+) (.*)$", r"\1 \3 normal @a \2", line)


def old_below_name_slot(line: str) -> str:
    """Pre-1.20.2 names the display slot belowName."""
    return line.replace("setdisplay below_name", "setdisplay belowName")


def old_custom_name(line: str) -> str:
    """Pre-1.21.5 takes the custom name of an entity as JSON in a string."""
    return re.sub(r"CustomName:(\{[^}]*\})", r"CustomName:'\1'", line)


def without_mannequin(line: str) -> str | None:
    """Pre-1.21.9 has no mannequin, whose name is the only blue text."""
    return None if "mannequin" in line or "#5555FF" in line else line


RULES = (
    Rule(lambda target: target.legacy, legacy_click),
    Rule(lambda target: target.legacy and target.at_least("1.12"), wither_of_1_12),
    Rule(lambda target: target.legacy and target.at_least("1.12"), entity_ids_of_1_12),
    Rule(lambda target: target.legacy and target.at_least("1.12"), particle_arguments_of_1_12),
    Rule(lambda target: target.legacy and not target.at_least("1.9"), without_elytra),
    Rule(lambda target: not target.legacy and not target.at_least("1.20.3"), old_grass_name),
    Rule(lambda target: not target.legacy and not target.at_least("1.18"), move_scene_up),
    Rule(lambda target: not target.legacy and not target.at_least("1.18"), tp_from_player),
    Rule(lambda target: not target.legacy and not target.at_least("1.20.5"), old_particle_options),
    Rule(lambda target: not target.legacy and not target.at_least("1.17"), old_replaceitem),
    Rule(lambda target: not target.legacy and not target.at_least("1.20.2"), old_below_name_slot),
    Rule(lambda target: not target.legacy and not target.at_least("1.21.5"), old_custom_name),
    Rule(lambda target: not target.at_least("1.21.9"), without_mannequin),
)


def compose(lines: Iterable[str], target: Target) -> list[str]:
    """Rewrite suite lines for `target`, injecting `hooks` before each `quit` for verdict checking."""
    rules = [rule.rewrite for rule in RULES if rule.applies(target)]
    commands = []
    for line in lines:
        rewritten = for_build(line, target)
        for rewrite in rules:
            if rewritten is None:
                break
            rewritten = rewrite(rewritten)
        if rewritten is None:
            continue
        if rewritten.strip() == protocol.QUIT:
            commands.append(protocol.HOOKS)
        commands.append(rewritten)
    return commands


def read_suites(names: Iterable[str]) -> list[str]:
    return [line for name in names for line in suite_file(name).read_text(encoding="utf-8").splitlines()]


def wait_ticks(lines: Iterable[str]) -> int:
    return sum(int(word[1]) for word in (line.split() for line in lines) if len(word) == 2 and word[0] == "wait" and word[1].isdigit())
