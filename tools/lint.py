"""Repository checks beyond Checkstyle (see RULES.md).

Each entry in CHECKS takes a Tree of tracked files and yields Problem instances.
"""

import argparse
import hashlib
import json
import re
import subprocess
from collections.abc import Callable, Iterable, Iterator
from dataclasses import dataclass
from enum import Enum, auto
from pathlib import Path

from tools import project
from tools.report import Problem, report

INJECTORS = (
    "Inject",
    "Redirect",
    "ModifyArg",
    "ModifyArgs",
    "ModifyVariable",
    "ModifyConstant",
    "ModifyExpressionValue",
    "ModifyReturnValue",
    "WrapOperation",
    "WrapWithCondition",
)
STRING_LITERAL = re.compile(r'"[^"]*"')
# Inactive Stonecutter branches prefix lines with /* or *.
LINE_START = re.compile(r"^[ \t]*(/[*^])?[ \t]*")
# Annotations may be fully qualified when an import would be unused in another branch.
INJECTOR = re.compile(rf"@(?:[\w.]+\.)?({'|'.join(INJECTORS)})\(")
STONECUTTER_MARKER = re.compile(r"([*^]/)?//\?")
HANDLER_NAME = re.compile(r"albedo\$[A-Za-z0-9_]*[ \t]*\(")
CONDITION = re.compile(r"//\?.*(if|elif) ")
VERSION = re.compile(r"[0-9]+\.[0-9]+(\.[0-9]+)?")
BOUNDARY_TABLE = "tools/versions.md"
NODE_PROPERTIES = project.node_properties_file("*")
# 26.1+ is unobfuscated, so Loom does not remap Iris and keeps its nested jars.
FIRST_UNOBFUSCATED = "26.1"
# settings-ui is vendored and synced via its own repo.
LIBRARY_LOCK = "settings-ui.lock"
LIBRARY_COPY = re.compile(r"/(java|resources)/(dev/albedo/|assets/albedo_)settingsui/")


@dataclass(frozen=True)
class Tree:
    """Tracked files in a repository checkout."""

    root: Path
    files: tuple[str, ...]

    @classmethod
    def of_git(cls, root: Path) -> "Tree":
        listing = subprocess.run(["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True).stdout
        return cls(root, tuple(name for name in listing.decode("utf-8").split("\0") if (root / name).is_file()))

    def text(self, file: str) -> str:
        # Invalid UTF-8 is reported by text_hygiene; decode with replacement so other checks still run.
        return (self.root / file).read_text(encoding="utf-8", errors="replace")

    def lines(self, file: str) -> list[str]:
        return self.text(file).splitlines()

    def matching(self, pattern: str) -> Iterator[str]:
        return (file for file in self.files if Path(file).match(pattern))


def library_copy(tree: Tree) -> Iterator[Problem]:
    """Ensure the copy of settings-ui is the one that its sync tool made."""
    wanted = json.loads(tree.text(LIBRARY_LOCK))["files"]
    now = {file for file in tree.files if LIBRARY_COPY.search(file)}
    for file in sorted(now | wanted.keys()):
        if file not in now or hashlib.sha256((tree.root / file).read_bytes()).hexdigest() != wanted.get(file):
            yield Problem(file, f"out of sync with {LIBRARY_LOCK}; update settings-ui and re-run tools/sync.py")


def text_hygiene(tree: Tree) -> Iterator[Problem]:
    """Ensure text files are ASCII, space-indented, free of trailing spaces, and newline-terminated."""
    for file in tree.files:
        data = (tree.root / file).read_bytes()
        # Match git's binary file heuristic.
        if not data or b"\0" in data[:8000]:
            continue
        crlf = file.endswith(".bat")
        for number, line in enumerate(data.split(b"\n"), 1):
            if not line.isascii():
                yield Problem(file, "use only ASCII characters", number)
            if b"\t" in line:
                yield Problem(file, "use spaces, not tabs", number)
            if line.endswith((b" ", b"\t")) or (line.endswith(b"\r") and not crlf):
                yield Problem(file, "trailing whitespace", number)
        if not data.endswith(b"\n"):
            yield Problem(file, "missing trailing newline")


class Scan(Enum):
    """Parser state while scanning for mixin handler signatures."""

    IDLE = auto()  # Outside an injector annotation.
    ANNOTATION = auto()  # Inside annotation parentheses.
    HEADER = auto()  # Past annotations, awaiting the method header.


def unprefixed_handlers(lines: Iterable[str]) -> Iterator[int]:
    """Yield 1-based line numbers of mixin handlers missing the albedo$ prefix, including inactive Stonecutter branches.

    Skips multi-line annotations, additional annotations, blank lines, and Stonecutter markers after an injector
    annotation; the next code line must declare the handler name.
    """
    state = Scan.IDLE
    depth = 0
    for number, line in enumerate(lines, 1):
        code = STRING_LITERAL.sub("", line)
        text = LINE_START.sub("", code, count=1)
        after, depth = scan_step(state, depth, text, code)
        if state is Scan.HEADER and after is Scan.IDLE and not HANDLER_NAME.search(code):
            yield number
        state = after


def scan_step(state: Scan, depth: int, text: str, code: str) -> tuple[Scan, int]:
    """Advance the handler scanner state and open-parenthesis depth for one line."""
    opened = code.count("(") - code.count(")")
    if state is Scan.ANNOTATION:
        depth += opened
        return (Scan.ANNOTATION if depth > 0 else Scan.HEADER), depth
    if INJECTOR.match(text) or (state is Scan.HEADER and text.startswith("@")):
        return (Scan.ANNOTATION if opened > 0 else Scan.HEADER), opened
    if state is Scan.HEADER and text and not STONECUTTER_MARKER.match(text) and text != "*/":
        return Scan.IDLE, depth
    return state, depth


def mixin_handler_names(tree: Tree) -> Iterator[Problem]:
    for file in tree.files:
        if file.endswith("Mixin.java"):
            for number in unprefixed_handlers(tree.lines(file)):
                yield Problem(file, "mixin handler name must start with albedo$", number)


def stonecutter_active_version(tree: Tree) -> Iterator[Problem]:
    """Ensure stonecutter.active matches vcsVersion so committed branch comments stay consistent."""
    wanted = f"stonecutter.active '{project.vcs_version(tree.text(project.SETTINGS))}'"
    if wanted not in tree.lines(project.STONECUTTER):
        yield Problem(project.STONECUTTER, f"active version must match vcsVersion in {project.SETTINGS}: {wanted}")


def condition_versions(tree: Tree) -> Iterator[Problem]:
    """Ensure every version in a Stonecutter condition is listed in the boundary table."""
    table = tree.text(BOUNDARY_TABLE)
    reported = set()
    for file in tree.files:
        if not (file.startswith(f"{project.MODERN_DIR}/") and file.endswith(".java")):
            continue
        for number, line in enumerate(tree.lines(file), 1):
            if not CONDITION.search(line):
                continue
            for match in VERSION.finditer(line):
                version = match.group()
                if f"| `{version}` |" not in table and version not in reported:
                    reported.add(version)
                    yield Problem(file, f"Stonecutter version {version} is missing from {BOUNDARY_TABLE}", number)


def node_files(tree: Tree) -> Iterator[Problem]:
    """Ensure modern/versions folders and loader properties match modern/settings.gradle."""
    loader_lists = project.modern_node_lists(tree.text(project.SETTINGS))
    nodes = loader_lists.pop("fabric")
    folders = {Path(file).parent.name for file in tree.matching(NODE_PROPERTIES)}
    for node in sorted(folders.symmetric_difference(nodes), key=project.version_key):
        yield Problem(project.SETTINGS, f"node {node} must appear in nodes and have {project.node_properties_file(node)}")
    for loader, loader_nodes in loader_lists.items():
        for node in loader_nodes:
            file = project.loader_properties_file(loader, node)
            if node not in nodes:
                yield Problem(project.SETTINGS, f"{loader} node {node} is not in nodes")
            elif file not in tree.files or f"loom.platform={loader}" not in tree.lines(file):
                yield Problem(file, f"{loader} node requires loom.platform={loader}")


def modrinth_versions(tree: Tree) -> Iterator[Problem]:
    """Ensure Modrinth game versions stay within each node's Fabric and Forge/NeoForge bounds."""
    for file in tree.matching(NODE_PROPERTIES):
        properties = project.parse_properties(tree.text(file))
        lower, upper = (project.version_key(bound.strip("<>=-")) for bound in properties["minecraft_range_fabric"].split())
        for key in ("modrinth_versions", "modrinth_versions_fabric"):
            for version in properties.get(key, "").split():
                if not lower <= project.version_key(version) < upper:
                    yield Problem(file, f"{key} version {version} is outside minecraft_range_fabric")
        for loader in ("neoforge", "forge"):
            maven_range = properties.get(f"minecraft_range_{loader}")
            if not maven_range or not properties.get("modrinth_versions"):
                continue
            lo_str, hi_str = maven_range.strip("[]()").split(",")
            lo, hi = project.version_key(lo_str.strip()), project.version_key(hi_str.strip())
            for version in properties["modrinth_versions"].split():
                key = project.version_key(version)
                if not (lo <= key < hi if maven_range.endswith(")") else lo <= key <= hi):
                    yield Problem(file, f"modrinth_versions version {version} is outside minecraft_range_{loader}")


def iris_runtime_libs(tree: Tree) -> Iterator[Problem]:
    """Ensure remapped modern nodes (< 26.1) with iris_fabric also define iris_libs_fabric."""
    for file in tree.matching(NODE_PROPERTIES):
        node = Path(file).parent.name
        if project.version_key(node) >= project.version_key(FIRST_UNOBFUSCATED):
            continue
        properties = project.parse_properties(tree.text(file))
        if properties.get("iris_fabric") and not properties.get("iris_libs_fabric"):
            yield Problem(file, "remapped node with iris_fabric requires iris_libs_fabric")


CHECKS: tuple[Callable[[Tree], Iterable[Problem]], ...] = (
    text_hygiene,
    mixin_handler_names,
    stonecutter_active_version,
    condition_versions,
    node_files,
    modrinth_versions,
    iris_runtime_libs,
)


def main(arguments: list[str]) -> int:
    argparse.ArgumentParser(prog="python -m tools lint", description=__doc__.splitlines()[0]).parse_args(arguments)
    tree = Tree.of_git(project.ROOT)
    own = Tree(tree.root, tuple(file for file in tree.files if not LIBRARY_COPY.search(file)))
    return report([*library_copy(tree), *(problem for check in CHECKS for problem in check(own))])
